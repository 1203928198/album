package com.example.ht.product;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.entity.Product;
import com.example.ht.product.entity.ProductSchedule;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.product.mapper.ProductScheduleMapper;
import com.example.ht.product.service.*;
import com.example.ht.product.service.impl.ProductScheduleServiceImpl;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.UserRegistrationService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class FeedbackBatchOneTest {
    @BeforeAll static void mappings() {
        for (Class<?> type : Arrays.asList(Product.class, ProductSchedule.class, User.class))
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "feedback-batch1"), type);
    }
    private Product product(long id, long owner, String viewer) {
        Product p = new Product(); p.setId(id); p.setCreateUserId(owner); p.setViewer(viewer); p.setStatus(1); p.setDeleted(0); return p;
    }
    private User user(long id) { User u = new User(); u.setId(id); u.setStatus(1); return u; }

    @Test void registrationRetriesDatabaseUsernameCollisionWithoutChangingVerifiedIdentityOrNickname() {
        UserMapper mapper = mock(UserMapper.class);
        User proposed = user(0); proposed.setPhone("13800000001"); proposed.setUsername("collision"); proposed.setNickname("同名昵称");
        List<String> attempts = new ArrayList<>();
        doAnswer(call -> { User u = call.getArgument(0); attempts.add(u.getUsername()); if (attempts.size() == 1) throw new DuplicateKeyException("uk_username"); u.setId(91L); return 1; }).when(mapper).insert(any(User.class));
        User result = new UserRegistrationService(mapper).createOrFind(proposed);
        assertEquals(91L, result.getId()); assertEquals(2, attempts.size()); assertNotEquals(attempts.get(0), attempts.get(1));
        assertEquals("13800000001", result.getPhone()); assertEquals("同名昵称", result.getNickname());
        verify(mapper).ensureRegistrationLock(anyString()); verify(mapper).lockRegistrationIdentity(anyString());
    }
    @Test void existingPhoneIdentityReturnsItsAccountRatherThanCreatingAnotherForANewNickname() {
        UserMapper mapper = mock(UserMapper.class); User existing = user(17);
        when(mapper.selectByPhone("13800000001")).thenReturn(existing);
        User proposed = user(0); proposed.setPhone("13800000001"); proposed.setNickname("其他昵称");
        assertSame(existing, new UserRegistrationService(mapper).createOrFind(proposed)); verify(mapper, never()).insert(any(User.class));
    }
    @Test void conflictingVerifiedIdentitiesCannotBeMergedThroughAUsernameCollision() {
        UserMapper mapper = mock(UserMapper.class); when(mapper.selectByPhone(anyString())).thenReturn(user(1)); when(mapper.selectByOpenid(anyString())).thenReturn(user(2));
        User proposed = user(0); proposed.setPhone("13800000001"); proposed.setOpenid("wx-test");
        assertThrows(BusinessException.class, () -> new UserRegistrationService(mapper).createOrFind(proposed)); verify(mapper, never()).insert(any(User.class));
    }
    @Test void grantAllowsOnlySelectedAccountsAndOwnerAndNeverUnpublishesOrPublishesTheProduct() {
        ProductMapper mapper = mock(ProductMapper.class); Product item = product(1, 7, "2"); when(mapper.hasProductViewer(1L, 8L)).thenReturn(1);
        ProductVisibilityAccess access = new ProductVisibilityAccess(mapper);
        assertTrue(access.canRead(item, 7L)); assertTrue(access.canRead(item, 8L)); assertFalse(access.canRead(item, 9L)); assertFalse(access.canRead(item, null));
        item.setStatus(2); assertFalse(access.canRead(item, 8L)); assertTrue(access.canRead(item, 7L));
    }
    @Test void staleSearchRowsCannotBypassGrantRevocationOrAnUnpublishedStatus() {
        ProductMapper mapper = mock(ProductMapper.class);
        Product restricted = product(1, 7, "2"), normal = product(2, 7, "0"), down = product(3, 7, "0"); down.setStatus(2);
        when(mapper.selectList(any())).thenReturn(Arrays.asList(restricted, normal, down));
        when(mapper.selectAuthorizedProductIds(anyList(), eq(8L))).thenReturn(Collections.singletonList(1L));
        List<Product> rows = new ArrayList<>(Arrays.asList(product(1,7,"0"),product(2,7,"0"),product(3,7,"0")));
        new ProductVisibilityAccess(mapper).retainReadable(rows,8L); assertEquals(Arrays.asList(1L,2L), Arrays.asList(rows.get(0).getId(),rows.get(1).getId()));
        when(mapper.selectAuthorizedProductIds(anyList(), eq(8L))).thenReturn(Collections.emptyList());
        new ProductVisibilityAccess(mapper).retainReadable(rows,8L); assertEquals(1,rows.size()); assertEquals(2L,rows.get(0).getId());
    }
    @Test void selectedVisibilityRejectsEmptyUnknownAndOversizedRecipientsBeforeWriting() {
        ProductMapper mapper = mock(ProductMapper.class); ProductVisibilityAccess access = new ProductVisibilityAccess(mapper); Product item = product(1,7,"2");
        assertThrows(BusinessException.class, () -> access.saveViewers(item, Collections.emptyList()));
        assertThrows(BusinessException.class, () -> access.saveViewers(item, Arrays.asList(8L,9L)));
        assertThrows(BusinessException.class, () -> access.saveViewers(item, Collections.nCopies(501,8L)));
        verify(mapper,never()).deleteProductViewers(anyLong()); verify(mapper,never()).insertProductViewers(anyLong(),anyList());
    }
    @Test void savingRecipientsDeduplicatesAndSwitchingPublicRemovesOldGrants() {
        ProductMapper mapper = mock(ProductMapper.class); ProductVisibilityAccess access = new ProductVisibilityAccess(mapper); Product item = product(1,7,"2");
        when(mapper.countActiveViewerUsers(Collections.singletonList(8L))).thenReturn(1);
        access.saveViewers(item, Arrays.asList(7L,8L,8L)); verify(mapper).insertProductViewers(1L,Collections.singletonList(8L));
        item.setViewer("0"); access.saveViewers(item,null); verify(mapper,times(2)).deleteProductViewers(1L);
    }
    @Test void unchangedSelectedRecipientsArePreservedWhenAnOlderEditClientOmitsThem() {
        ProductMapper mapper = mock(ProductMapper.class); when(mapper.selectProductViewerIds(1L)).thenReturn(Collections.singletonList(8L)); when(mapper.countActiveViewerUsers(anyList())).thenReturn(1);
        new ProductVisibilityAccess(mapper).saveViewers(product(1,7,"2"),null);
        verify(mapper,never()).deleteProductViewers(anyLong());
    }
    @Test void schedulingPublicRegistersActionThreeAndDoesNotReplaceDownTasks() {
        ProductScheduleMapper mapper = mock(ProductScheduleMapper.class); when(mapper.selectList(any())).thenReturn(Collections.emptyList());
        String when = LocalDateTime.now().plusDays(1).withNano(0).toString().replace('T',' '); if (when.length()==16) when += ":00";
        new ProductUnpublishScheduler(mapper).savePublic(1L,7L,true,when,"1");
        ArgumentCaptor<ProductSchedule> task = ArgumentCaptor.forClass(ProductSchedule.class); verify(mapper).insert(task.capture());
        assertEquals(3,task.getValue().getAction()); assertEquals(0,task.getValue().getStatus()); assertEquals(7L,task.getValue().getUserId());
    }
    @Test void publicScheduleSupportsPreserveCancelAndRejectsRacingRunningTasks() {
        ProductScheduleMapper mapper = mock(ProductScheduleMapper.class); ProductUnpublishScheduler scheduler = new ProductUnpublishScheduler(mapper);
        scheduler.savePublic(1L,7L,false,null,"1"); verifyNoInteractions(mapper);
        ProductSchedule old = new ProductSchedule(); old.setId(4L); old.setStatus(0); when(mapper.selectList(any())).thenReturn(Collections.singletonList(old)); when(mapper.update(isNull(),any())).thenReturn(1);
        scheduler.savePublic(1L,7L,true,null,"1"); verify(mapper).update(isNull(),any()); verify(mapper,never()).insert(any(ProductSchedule.class));
        old.setStatus(1); assertThrows(BusinessException.class, () -> scheduler.savePublic(1L,7L,true,null,"1"));
    }
    @Test void invalidPublicTimeFailsBeforeAnyScheduleIsChanged() {
        ProductScheduleMapper mapper = mock(ProductScheduleMapper.class); ProductUnpublishScheduler scheduler = new ProductUnpublishScheduler(mapper);
        assertThrows(BusinessException.class, () -> scheduler.savePublic(1L,7L,true,"2027-02-30 10:00:00","1"));
        assertThrows(BusinessException.class, () -> scheduler.savePublic(1L,7L,true,"2020-01-01 10:00:00","1"));
        assertThrows(BusinessException.class, () -> scheduler.savePublic(1L,7L,true,"2028-01-01 10:00:00","0")); verifyNoInteractions(mapper);
    }
    @Test void executingPublicTaskChangesVisibilityAndNeverCallsShelfPublish() {
        ProductScheduleMapper mapper = mock(ProductScheduleMapper.class); ProductService products = mock(ProductService.class); ProductSchedule task = new ProductSchedule(); task.setId(1L); task.setProductId(2L); task.setUserId(7L); task.setAction(3);
        when(mapper.update(isNull(),any())).thenReturn(1); when(mapper.selectById(1L)).thenReturn(task); when(products.batchSetViewer(Collections.singletonList(2L),"0",7L)).thenReturn(Collections.singletonMap("successCount",1));
        new ProductScheduleServiceImpl(mapper,products).executeOne(1L);
        verify(products).batchSetViewer(Collections.singletonList(2L),"0",7L); verify(products,never()).batchPublishProducts(anyList(),anyLong()); verify(products,never()).batchUnpublishProducts(anyList(),anyLong());
    }
    @Test void alreadyClaimedPublicTaskCannotRunTwice() {
        ProductScheduleMapper mapper = mock(ProductScheduleMapper.class); ProductService products = mock(ProductService.class);
        when(mapper.update(isNull(),any())).thenReturn(0); new ProductScheduleServiceImpl(mapper,products).executeOne(1L); verifyNoInteractions(products);
    }
}
