package com.example.ht.product;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSchedule;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductScheduleMapper;
import com.example.ht.product.service.ProductUnpublishScheduler;
import com.example.ht.product.service.ProductVisibilityAccess;
import com.example.ht.sms.config.SmsProperties;
import com.example.ht.sms.mapper.VerificationCodeMapper;
import com.example.ht.sms.service.SmsService;
import com.example.ht.user.dto.PasswordResetRequest;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.PasswordResetService;
import com.example.ht.user.service.UserRegistrationService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Opt-in integration tests; deliberately restricted to this disposable localhost database. */
@EnabledIfSystemProperty(named="feedback.test.jdbc",matches="jdbc:mysql://127\\.0\\.0\\.1:33079/codex_feedback_batch1.*")
class FeedbackBatchOneMysqlTest {
    static JdbcTemplate jdbc; static TransactionTemplate tx; static UserMapper users; static ProductMapper products; static ProductScheduleMapper schedules; static VerificationCodeMapper codes;
    @BeforeAll static void setup() throws Exception {
        DriverManagerDataSource ds=new DriverManagerDataSource(System.getProperty("feedback.test.jdbc"),"root","");
        ds.setDriverClassName("com.mysql.cj.jdbc.Driver");jdbc=new JdbcTemplate(ds);
        tx=new TransactionTemplate(new DataSourceTransactionManager(ds));tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        MybatisConfiguration config=new MybatisConfiguration();config.setMapUnderscoreToCamelCase(true);
        config.addMapper(UserMapper.class);config.addMapper(ProductMapper.class);config.addMapper(ProductScheduleMapper.class);config.addMapper(VerificationCodeMapper.class);
        MybatisSqlSessionFactoryBean bean=new MybatisSqlSessionFactoryBean();bean.setDataSource(ds);bean.setConfiguration(config);
        SqlSessionTemplate session=new SqlSessionTemplate(Objects.requireNonNull(bean.getObject()));
        users=session.getMapper(UserMapper.class);products=session.getMapper(ProductMapper.class);schedules=session.getMapper(ProductScheduleMapper.class);codes=session.getMapper(VerificationCodeMapper.class);
    }
    @BeforeEach void clearDisposableFixtures() {
        for(String table:Arrays.asList("sys_product_viewer","sys_product_schedule","sys_product","sys_user_registration_lock","verification_code","sys_user")) jdbc.update("DELETE FROM "+table);
    }
    private User proposed(String phone,String username) {User user=new User();user.setPhone(phone);user.setUsername(username);user.setNickname("同名昵称");user.setStatus(1);return user;}
    private void user(long id,String phone,String name) {jdbc.update("INSERT INTO sys_user(id,phone,username,status,deleted) VALUES(?,?,?,1,0)",id,phone,name);}
    private Product product(long id,String viewer) {Product p=new Product();p.setId(id);p.setCreateUserId(7L);p.setViewer(viewer);p.setStatus(1);return p;}

    @Test void concurrentSamePhoneRegistrationCreatesOneAccount() throws Exception {
        ExecutorService pool=Executors.newFixedThreadPool(2);CountDownLatch start=new CountDownLatch(1);UserRegistrationService service=new UserRegistrationService(users);
        try {
            Callable<User> create=()->{start.await();return tx.execute(status->service.createOrFind(proposed("13800000001","same_name")));};
            Future<User> first=pool.submit(create),second=pool.submit(create);start.countDown();
            assertEquals(first.get(15,TimeUnit.SECONDS).getId(),second.get(15,TimeUnit.SECONDS).getId());
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE phone='13800000001'",Integer.class));
        } finally {pool.shutdownNow();}
    }
    @Test void databaseUsernameConflictIsRetriedForAnotherVerifiedIdentity() {
        user(7,"13800000001","collision");UserRegistrationService service=new UserRegistrationService(users);
        User created=tx.execute(status->service.createOrFind(proposed("13800000002","collision")));
        assertNotEquals("collision",created.getUsername());assertEquals("同名昵称",created.getNickname());
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM sys_user",Integer.class));
    }
    @Test void selectedVisibilityFiltersRealSqlBeforePaginationAndRevocationTakesEffect() {
        user(7,"13800000007","owner");user(8,"13800000008","viewer");user(9,"13800000009","other");
        jdbc.update("INSERT INTO sys_product(id,create_user_id,viewer,status,deleted) VALUES(1,7,'2',1,0),(2,7,'0',1,0),(3,7,'1',1,0),(4,7,'0',2,0)");
        ProductVisibilityAccess access=new ProductVisibilityAccess(products);
        tx.execute(status->{access.saveViewers(product(1,"2"),Collections.singletonList(8L));return null;});
        LambdaQueryWrapper<Product> query=new LambdaQueryWrapper<Product>().select(Product::getId,Product::getCreateUserId,Product::getViewer,Product::getStatus,Product::getDeleted).orderByAsc(Product::getId);
        ProductVisibilityAccess.restrictQuery(query,8L);List<Product> rows=products.selectList(query);assertEquals(Arrays.asList(1L,2L),Arrays.asList(rows.get(0).getId(),rows.get(1).getId()));
        tx.execute(status->{access.saveViewers(product(1,"2"),Collections.singletonList(9L));return null;});
        access.retainReadable(rows,8L);assertEquals(1,rows.size());assertEquals(2L,rows.get(0).getId());assertTrue(access.canRead(product(1,"2"),9L));assertFalse(access.canRead(product(1,"2"),null));
    }
    @Test void publicScheduleReplacementCancelsOnlyPublicActionAndPreservesDownAction() {
        jdbc.update("INSERT INTO sys_product_schedule(product_id,user_id,action,execute_time,status) VALUES(1,7,2,DATE_ADD(NOW(),INTERVAL 3 DAY),0),(1,7,3,DATE_ADD(NOW(),INTERVAL 1 DAY),0)");
        ProductUnpublishScheduler scheduler=new ProductUnpublishScheduler(schedules);String time=LocalDateTime.now().plusDays(2).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        tx.execute(status->{scheduler.savePublic(1L,7L,true,time,"1");return null;});
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM sys_product_schedule WHERE action=2 AND status=0",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM sys_product_schedule WHERE action=3 AND status=3",Integer.class));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM sys_product_schedule WHERE action=3 AND status=0",Integer.class));
        tx.execute(status->{scheduler.savePublic(1L,7L,true,null,"1");return null;});assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM sys_product_schedule WHERE action=3 AND status=0",Integer.class));
    }
    @SuppressWarnings("unchecked") private PasswordResetService recovery(BCryptPasswordEncoder encoder) {
        StringRedisTemplate redis=mock(StringRedisTemplate.class);ValueOperations<String,String> values=mock(ValueOperations.class);when(redis.opsForValue()).thenReturn(values);when(values.increment(anyString())).thenReturn(1L);
        return new PasswordResetService(users,codes,mock(SmsService.class),mock(SmsProperties.class),encoder,redis);
    }
    private PasswordResetRequest resetRequest() {PasswordResetRequest r=new PasswordResetRequest();r.setPhone("13800000007");r.setCode("123456");r.setNewPassword("new-password");return r;}
    private void recoveryFixtures() {user(7,"13800000007","owner");jdbc.update("INSERT INTO verification_code(phone,code,code_type,status,expire_time) VALUES('13800000007','123456','RESET_PWD',0,DATE_ADD(NOW(),INTERVAL 5 MINUTE))");}
    @Test void passwordResetCommitsConsumedCodeAndSessionVersionAndRejectsReplay() {
        recoveryFixtures();BCryptPasswordEncoder encoder=new BCryptPasswordEncoder(4);PasswordResetService service=recovery(encoder);
        Long recoveredId=tx.execute(status->service.reset(resetRequest()));assertEquals(Long.valueOf(7),recoveredId);assertEquals(1L,users.selectAuthVersion(7L));
        assertTrue(encoder.matches("new-password",jdbc.queryForObject("SELECT password FROM sys_user WHERE id=7",String.class)));
        assertThrows(BusinessException.class,()->tx.execute(status->service.reset(resetRequest())));assertEquals(1L,users.selectAuthVersion(7L));
    }
    @Test void passwordWriteFailureRollsBackCodeConsumptionAndSessionVersion() {
        recoveryFixtures();BCryptPasswordEncoder encoder=mock(BCryptPasswordEncoder.class);when(encoder.encode(anyString())).thenThrow(new IllegalStateException("encoding unavailable"));PasswordResetService service=recovery(encoder);
        assertThrows(IllegalStateException.class,()->tx.execute(status->service.reset(resetRequest())));
        assertEquals(0,jdbc.queryForObject("SELECT status FROM verification_code",Integer.class));assertEquals(0L,users.selectAuthVersion(7L));
    }
}
