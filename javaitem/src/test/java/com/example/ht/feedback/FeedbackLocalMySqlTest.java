package com.example.ht.feedback;

import com.example.ht.feature.*;
import com.example.ht.textregex.*;
import com.example.ht.security.*;
import com.example.ht.newdata.entity.Administrator;
import com.example.ht.newdata.mapper.AdministratorMapper;
import com.example.ht.util.AdminPermissionUtil;
import com.example.ht.exception.GlobalExceptionHandler;
import com.example.ht.monitor.AdminServiceHealthService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.actuate.health.*;
import org.springframework.boot.actuate.jdbc.DataSourceHealthIndicator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Opt-in integration: only a disposable loopback database, never application/prod configuration. */
@EnabledIfEnvironmentVariable(named="CODEX_FEEDBACK_LOCAL_MYSQL", matches="33317")
class FeedbackLocalMySqlTest {
    private JdbcTemplate db;
    private DriverManagerDataSource source;
    private final ObjectMapper json=new ObjectMapper();
    @BeforeEach void setup() {
        source=new DriverManagerDataSource("jdbc:mysql://127.0.0.1:33317/codex_feedback_third_test?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai", "root", "");
        db=new JdbcTemplate(source);
        assertEquals("codex_feedback_third_test",db.queryForObject("SELECT DATABASE()",String.class));
        db.execute("DROP TABLE IF EXISTS system_config");
        db.execute("DROP TABLE IF EXISTS admin_online_session");
        db.execute("DROP TABLE IF EXISTS admin_user");
        db.execute("CREATE TABLE system_config(id BIGINT AUTO_INCREMENT PRIMARY KEY,group_data INT,name VARCHAR(100),config_key VARCHAR(100) NOT NULL UNIQUE,config_value LONGTEXT NOT NULL,config_desc VARCHAR(255),create_time DATETIME,update_time DATETIME)");
        db.execute("CREATE TABLE admin_user(id INT PRIMARY KEY,user_name VARCHAR(100),real_name VARCHAR(100))");
        db.update("INSERT INTO admin_user VALUES (7,'local-admin','本机测试管理员')");
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("7",null,
                Collections.singletonList(new SimpleGrantedAuthority(SecurityUserUtil.ROLE_BACKOFFICE_ADMIN))));
    }
    @AfterEach void clear() { SecurityContextHolder.clearContext(); }
    private MockMvc mvc(Object controller) {
        AdministratorMapper mapper=mock(AdministratorMapper.class);
        Administrator admin=new Administrator();admin.setStatus(0);admin.setOperationCode("encoded");when(mapper.selectById(7L)).thenReturn(admin);
        PasswordEncoder encoder=mock(PasswordEncoder.class);when(encoder.matches("test-operation-code","encoded")).thenReturn(true);
        return MockMvcBuilders.standaloneSetup(controller).setControllerAdvice(new GlobalExceptionHandler())
                .addInterceptors(new AdminOperationCodeInterceptor(mapper,encoder)).build();
    }
    @Test void featureHttpSaveReadRestartAndInvalidRequestLeaveDatabaseConsistent() throws Exception {
        FeatureEntryService service=new FeatureEntryService(db);
        MockMvc mvc=mvc(new FeatureEntryController(service,mock(AdminPermissionUtil.class)));
        mvc.perform(get("/public/feature-entries")).andExpect(jsonPath("$.data.oneClickTransfer").value(true));
        String data="{\"materialSync\":false,\"oneClickTransfer\":false,\"autoTransfer\":true}";
        mvc.perform(put("/admin/feature-entries").contentType("application/json").content(data)).andExpect(jsonPath("$.code").value(400));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM system_config",Integer.class));
        mvc.perform(put("/admin/feature-entries").header(AdminOperationCodeInterceptor.HEADER_NAME,"test-operation-code").contentType("application/json").content(data))
                .andExpect(jsonPath("$.code").value(200)).andExpect(jsonPath("$.data.materialSync").value(false));
        FeatureEntryService restarted=new FeatureEntryService(db);
        assertFalse(restarted.read().get("oneClickTransfer"));
        mvc.perform(put("/admin/feature-entries").header(AdminOperationCodeInterceptor.HEADER_NAME,"test-operation-code").contentType("application/json").content("{\"materialSync\":true}"))
                .andExpect(jsonPath("$.code").value(400));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM system_config",Integer.class));
        assertFalse(new FeatureEntryService(db).read().get("materialSync"));
        Map<String,Boolean> flags=new LinkedHashMap<>(service.read());flags.put("materialSync",true);service.save(flags);
        assertTrue(new FeatureEntryService(db).read().get("materialSync"));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM system_config",Integer.class));
    }
    @Test void regexHttpSaveOverridesWarmCachePersistsAcrossRestartAndRejectsInvalidRules() throws Exception {
        TextRegexConfigService config=new TextRegexConfigService(db);
        MockMvc mvc=mvc(new TextRegexConfigController(config,db,mock(AdminPermissionUtil.class)));
        CodeRecognitionService recognition=new CodeRecognitionService(config);
        assertEquals("AA-1",recognition.extract("productCode","货号:AA-1"));
        Map<String,List<String>> rules=new LinkedHashMap<>(TextRegexConfigService.defaultRules());
        rules.put("productCodeExtract",Collections.singletonList("款式=([A-Z0-9-]+)"));
        Map<String,Object> payload=Collections.singletonMap("rules",rules);
        mvc.perform(put("/admin/text-regex-config").header(AdminOperationCodeInterceptor.HEADER_NAME,"test-operation-code").contentType("application/json").content(json.writeValueAsString(payload)))
                .andExpect(jsonPath("$.code").value(200)).andExpect(jsonPath("$.data.rules.productCodeExtract[0]").value("款式=([A-Z0-9-]+)"));
        assertNull(recognition.extract("productCode","货号:AA-1"));
        assertEquals("BB-2",new CodeRecognitionService(new TextRegexConfigService(db)).extract("productCode","款式=BB-2"));
        rules.put("productCodeExtract",Collections.singletonList("["));
        mvc.perform(put("/admin/text-regex-config").header(AdminOperationCodeInterceptor.HEADER_NAME,"test-operation-code").contentType("application/json").content(json.writeValueAsString(payload)))
                .andExpect(jsonPath("$.code").value(400));
        assertEquals("CC-3",new CodeRecognitionService(new TextRegexConfigService(db)).extract("productCode","款式=CC-3"));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM system_config",Integer.class));
    }
    @Test void onlineAggregationKickAndRestartPersistRevocationWithoutKickingCurrentDevice() {
        AdminOnlineSessionService sessions=new AdminOnlineSessionService(db);sessions.run(null);
        MockHttpServletRequest request=new MockHttpServletRequest();request.addHeader("User-Agent","local-test");
        sessions.registerOrTouch("device-current",7L,request,Instant.now(),Instant.now().plusSeconds(3600));
        sessions.registerOrTouch("device-other",7L,request,Instant.now(),Instant.now().plusSeconds(3600));
        List<Map<String,Object>> list=sessions.listOnlineSessions();assertEquals(1,list.size());assertEquals(2,list.get(0).get("sessionCount"));
        List<Long> ids=db.queryForList("SELECT id FROM admin_online_session ORDER BY id",Long.class);
        assertThrows(com.example.ht.exception.BusinessException.class,()->sessions.kick(ids.get(0),7L,"device-current"));
        assertTrue(sessions.kick(ids.get(1),7L,"device-current"));
        assertFalse(sessions.isRevoked("device-current"));assertTrue(sessions.isRevoked("device-other"));
        AdminOnlineSessionService restarted=new AdminOnlineSessionService(db);restarted.run(null);
        assertTrue(restarted.isRevoked("device-other"));assertFalse(restarted.isRevoked("device-current"));
        assertEquals(1,restarted.listOnlineSessions().get(0).get("sessionCount"));
    }
    @Test void realDatabaseProbeReportsUpAndMissingServicesExplicitly() {
        Map<String,HealthContributor> contributors=new HashMap<>();contributors.put("db",new DataSourceHealthIndicator(source));
        AdminServiceHealthService health=new AdminServiceHealthService(new DefaultHealthContributorRegistry(contributors));
        try {
            String result=json.writeValueAsString(health.check());
            assertTrue(result.contains("UP"));assertTrue(result.contains("NOT_CONFIGURED"));
            assertFalse(result.contains("jdbc:mysql"));assertFalse(result.contains("root"));
        } catch (Exception e) {throw new AssertionError(e);} finally {health.close();}
    }
}
