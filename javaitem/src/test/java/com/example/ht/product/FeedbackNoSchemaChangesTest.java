package com.example.ht.product;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.ht.exception.BusinessException;
import com.example.ht.product.dto.batch.*;
import com.example.ht.product.entity.*;
import com.example.ht.product.mapper.*;
import com.example.ht.product.service.*;
import com.example.ht.product.service.impl.*;
import com.example.ht.product.util.*;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.*;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import java.time.LocalDateTime;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Pure unit tests: no Spring context, connection, scheduler or live business writes. */
class FeedbackNoSchemaChangesTest {
    @BeforeAll static void mapping() {
        for (Class<?> entity : Arrays.asList(Product.class,ProductSchedule.class,ProductCategory.class,User.class))
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(),"feedback-test"),entity);
    }

    @Test void visibilityAliasesNormalizeAndRejectUnknown() {
        for (String value : Arrays.asList(null,"","0","所有人可见","public","公开")) assertEquals("0",ProductVisibility.normalize(value));
        for (String value : Arrays.asList("1","仅自己可见","私密","PRIVATE")) assertEquals("1",ProductVisibility.normalize(value));
        assertThrows(BusinessException.class,()->ProductVisibility.normalize("unsupported"));
    }

    @Test void transferCodeOptionsPreserveClearAndGenerate() {
        Product source=new Product();source.setProductCode("FRIEND-01");Product target=new Product();target.setId(123L);
        TransferPostOptions.applyCode(source,target,Collections.singletonMap("codeStrategy","copy"));assertEquals("FRIEND-01",target.getProductCode());
        TransferPostOptions.applyCode(source,target,Collections.singletonMap("codeStrategy","none"));assertEquals("",target.getProductCode());
        TransferPostOptions.applyCode(source,target,Collections.singletonMap("codeStrategy","generate"));assertEquals(ProductCodeUtils.generate(123L),target.getProductCode());
        assertNotEquals(ProductCodeUtils.generate(123L),ProductCodeUtils.generate(124L));
        assertThrows(BusinessException.class,()->TransferPostOptions.codeStrategy(Collections.singletonMap("codeStrategy","bad")));
    }

    @Test void privateProductsAreVisibleOnlyToOwnerAndStaleEsCannotOverrideMysql() {
        assertFalse(ProductVisibility.canRead("仅自己可见",7L,null));
        assertFalse(ProductVisibility.canRead("1",7L,8L));assertTrue(ProductVisibility.canRead("1",7L,7L));
        assertFalse(ProductVisibility.canRead("unknown",7L,8L));
        ProductMapper mapper=mock(ProductMapper.class);
        Product privateRow=product(1L,7L,0);privateRow.setViewer("1");privateRow.setStatus(1);Product publicRow=product(2L,7L,0);publicRow.setViewer("0");publicRow.setStatus(1);
        when(mapper.selectList(any())).thenReturn(Arrays.asList(privateRow,publicRow));
        List<Product> staleEs=new ArrayList<>(Arrays.asList(product(1L,7L,0),product(2L,7L,0),product(3L,7L,0)));
        new ProductVisibilityAccess(mapper).retainReadable(staleEs,8L);
        assertEquals(1,staleEs.size());assertEquals(2L,staleEs.get(0).getId());
        List<Product> own=new ArrayList<>(Arrays.asList(product(1L,7L,0),product(2L,7L,0)));
        new ProductVisibilityAccess(mapper).retainReadable(own,7L);assertEquals(2,own.size());assertEquals("1",own.get(0).getViewer());
    }

    @Test void scheduleRejectsRolloverPastAndDistantTime() {
        LocalDateTime now=LocalDateTime.of(2026,10,29,12,0);
        assertNull(TransferPostOptions.unpublishAt(Collections.emptyMap(),now));
        assertEquals(now.plusDays(3),TransferPostOptions.unpublishAt(Collections.singletonMap("unpublishAt","2026-11-01 12:00:00"),now));
        for(String time:Arrays.asList("2027-02-30 12:00:00","2026-10-29 11:59:00","2030-01-01 00:00:00","tomorrow"))
            assertThrows(BusinessException.class,()->TransferPostOptions.unpublishAt(Collections.singletonMap("unpublishAt",time),now));
    }

    @Test void scheduleUntouchedDoesNotReadOrWrite() {
        ProductScheduleMapper mapper=mock(ProductScheduleMapper.class);
        new ProductUnpublishScheduler(mapper).save(1L,7L,false,null);verifyNoInteractions(mapper);
    }

    @Test void scheduleReplacesOnlyOwnPendingDownTasks() {
        ProductScheduleMapper mapper=mock(ProductScheduleMapper.class);
        ProductSchedule old=new ProductSchedule();old.setId(9L);old.setStatus(ProductSchedule.STATUS_PENDING);
        when(mapper.selectList(any())).thenReturn(Collections.singletonList(old));when(mapper.update(isNull(),any())).thenReturn(1);
        new ProductUnpublishScheduler(mapper).save(1L,7L,true,LocalDateTime.now().plusDays(3).format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        ArgumentCaptor<ProductSchedule> task=ArgumentCaptor.forClass(ProductSchedule.class);verify(mapper).insert(task.capture());
        assertEquals(1L,task.getValue().getProductId());assertEquals(7L,task.getValue().getUserId());
        assertEquals(ProductSchedule.ACTION_UNPUBLISH,task.getValue().getAction());assertEquals(ProductSchedule.STATUS_PENDING,task.getValue().getStatus());
        verify(mapper).update(isNull(),any());
    }

    @Test void scheduleCancellationAndConcurrentClaimFailClosed() {
        ProductScheduleMapper mapper=mock(ProductScheduleMapper.class);ProductSchedule old=new ProductSchedule();old.setId(9L);old.setStatus(0);
        when(mapper.selectList(any())).thenReturn(Collections.singletonList(old));when(mapper.update(isNull(),any())).thenReturn(1);
        new ProductUnpublishScheduler(mapper).save(1L,7L,true,null);verify(mapper,never()).insert(any());
        when(mapper.update(isNull(),any())).thenReturn(0);
        assertThrows(BusinessException.class,()->new ProductUnpublishScheduler(mapper).save(1L,7L,true,null));
        old.setStatus(ProductSchedule.STATUS_RUNNING);
        assertThrows(BusinessException.class,()->new ProductUnpublishScheduler(mapper).save(1L,7L,true,null));
    }

    @Test void exactPhoneSearchRejectsFragmentsSelfAndMissingUsers() {
        UserMapper mapper=mock(UserMapper.class);UserFollowService follows=mock(UserFollowService.class);
        PhoneFriendSearchService service=new PhoneFriendSearchService(mapper,follows,new PhoneSearchPrivacyService(mock(UserSettingsService.class)));
        assertThrows(BusinessException.class,()->service.search(null,"13800000000"));
        assertThrows(BusinessException.class,()->service.search(7L,"138000"));verifyNoInteractions(mapper);
        assertTrue(service.search(7L,"13800000000").isEmpty());
        User self=new User();self.setId(7L);when(mapper.selectOne(any())).thenReturn(self);
        assertTrue(service.search(7L,"13800000000").isEmpty());verifyNoInteractions(follows);
    }

    @Test void batchTransferRollsBackFailedItemAndCommitsNextInSeparateTransaction() throws Exception {
        java.lang.reflect.Constructor<?> constructor=com.example.ht.product.processor.ProductTransferProcessor.class.getDeclaredConstructors()[0];
        Object[] arguments=Arrays.stream(constructor.getParameterTypes()).map(org.mockito.Mockito::mock).toArray();
        com.example.ht.product.processor.ProductTransferProcessor processor=spy((com.example.ht.product.processor.ProductTransferProcessor)constructor.newInstance(arguments));
        org.springframework.transaction.PlatformTransactionManager manager=mock(org.springframework.transaction.PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(call->new org.springframework.transaction.support.SimpleTransactionStatus());
        org.springframework.test.util.ReflectionTestUtils.setField(processor,"transactionManager",manager);
        com.example.ht.product.context.TransferContext context=new com.example.ht.product.context.TransferContext();
        doThrow(new IllegalStateException("schedule failed")).when(processor).processSingleTransfer(7L,1L,context);
        com.example.ht.product.dto.transfer.TransferResultDTO.TransferDetailDTO success=new com.example.ht.product.dto.transfer.TransferResultDTO.TransferDetailDTO();success.setSourceProductId(2L);success.setStatus("success");
        doReturn(success).when(processor).processSingleTransfer(7L,2L,context);
        List<com.example.ht.product.dto.transfer.TransferResultDTO.TransferDetailDTO> details=processor.processBatchTransfer(7L,Arrays.asList(1L,2L),context);
        assertEquals("failed",details.get(0).getStatus());assertEquals("success",details.get(1).getStatus());
        verify(manager).rollback(any());verify(manager).commit(any());
        ArgumentCaptor<org.springframework.transaction.TransactionDefinition> definition=ArgumentCaptor.forClass(org.springframework.transaction.TransactionDefinition.class);
        verify(manager,times(2)).getTransaction(definition.capture());
        for(org.springframework.transaction.TransactionDefinition item:definition.getAllValues()) assertEquals(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW,item.getPropagationBehavior());
    }

    @Test void bothDetailRoutesRejectPrivateProductBeforePriceEnrichment() throws Exception {
        ProductService service=mock(ProductService.class);ProductPriceService prices=mock(ProductPriceService.class);
        Product product=product(1L,7L,0);product.setViewer("1");when(service.getProductById(1L)).thenReturn(product);
        com.example.ht.product.dto.ProductDetailDTO detail=new com.example.ht.product.dto.ProductDetailDTO();detail.setId(1L);detail.setCreateUserId(7L);detail.setViewer("仅自己可见");when(service.getProductDetailById(1L)).thenReturn(detail);
        java.lang.reflect.Constructor<?> constructor=com.example.ht.product.controller.ProductController.class.getDeclaredConstructors()[0];
        Object[] args=Arrays.stream(constructor.getParameterTypes()).map(type-> type==ProductService.class ? service : type==ProductPriceService.class ? prices : mock(type)).toArray();
        com.example.ht.product.controller.ProductController controller=(com.example.ht.product.controller.ProductController)constructor.newInstance(args);
        org.springframework.mock.web.MockHttpServletRequest request=new org.springframework.mock.web.MockHttpServletRequest();
        assertEquals(403,controller.getProductById(1L,request).getCode());assertEquals(403,controller.getProductDetailById(1L,request).getCode());
        verifyNoInteractions(prices);
    }

    @Test void exactPhoneSearchReturnsOnlyPublicProfileAndRelation() {
        UserMapper mapper=mock(UserMapper.class);UserFollowService follows=mock(UserFollowService.class);
        User user=new User();user.setId(8L);user.setNickname("好友");user.setPhone("13800000000");user.setPassword("never-return");
        when(mapper.selectOne(any())).thenReturn(user);when(follows.isFollowing(7L,8L)).thenReturn(true);
        com.example.ht.user.dto.FollowUserDTO dto=new PhoneFriendSearchService(mapper,follows,new PhoneSearchPrivacyService(mock(UserSettingsService.class))).search(7L,"13800000000").get(0);
        assertEquals(8L,dto.getId());assertTrue(dto.getIsFollowing());assertNull(dto.getUsername());
        ArgumentCaptor<Wrapper<User>> query=ArgumentCaptor.forClass(Wrapper.class);verify(mapper).selectOne(query.capture());
        assertTrue(query.getValue().getSqlSegment().contains("phone ="));assertFalse(query.getValue().getSqlSegment().toLowerCase().contains("like"));
    }

    @Test void categorySortRejectsForeignMissingAndDuplicateIdsBeforeWrite() {
        ProductCategoryMapper mapper=mock(ProductCategoryMapper.class);
        ProductCategoryServiceImpl service=new ProductCategoryServiceImpl(mapper,mock(ProductMapper.class),mock(ApplicationEventPublisher.class),mock(com.example.ht.config.ElasticsearchConfig.class));
        ProductCategory category=new ProductCategory();category.setId(1L);when(mapper.selectList(any())).thenReturn(Collections.singletonList(category));
        assertThrows(BusinessException.class,()->service.reorderCategories(7L,2,Arrays.asList(1L,2L)));
        assertThrows(BusinessException.class,()->service.reorderCategories(7L,2,Arrays.asList(1L,1L)));
        verify(mapper,never()).update(any(),any());
    }

    @Test void categorySortPersistsAllPositionsWithOwnerPredicate() {
        ProductCategoryMapper mapper=mock(ProductCategoryMapper.class);
        ProductCategoryServiceImpl service=new ProductCategoryServiceImpl(mapper,mock(ProductMapper.class),mock(ApplicationEventPublisher.class),mock(com.example.ht.config.ElasticsearchConfig.class));
        ProductCategory a=new ProductCategory();a.setId(1L);ProductCategory b=new ProductCategory();b.setId(2L);
        when(mapper.selectList(any())).thenReturn(Arrays.asList(a,b));when(mapper.update(isNull(),any())).thenReturn(1);
        assertTrue(service.reorderCategories(7L,2,Arrays.asList(2L,1L)));
        ArgumentCaptor<Wrapper<ProductCategory>> updates=ArgumentCaptor.forClass(Wrapper.class);verify(mapper,times(2)).update(isNull(),updates.capture());
        for(Wrapper<ProductCategory> update:updates.getAllValues()) assertTrue(update.getSqlSegment().contains("user_id ="));
    }

    @Test void batchCodeDoesNotModifyForeignDeletedOrMissingProducts() {
        ProductMapper mapper=mock(ProductMapper.class);
        ProductBatchManageServiceImpl service=new ProductBatchManageServiceImpl(mapper,mock(ProductSpecMapper.class),mock(ProductScheduleMapper.class),mock(ProductService.class),mock(ProductEsService.class));
        Product own=product(1L,7L,0);Product foreign=product(2L,8L,0);Product deleted=product(3L,7L,1);
        when(mapper.selectBatchIds(anyCollection())).thenReturn(Arrays.asList(own,foreign,deleted));when(mapper.update(isNull(),any())).thenReturn(1);
        ProductBatchCodeRequest request=new ProductBatchCodeRequest();request.setProductIds(Arrays.asList(1L,2L,3L,4L));
        ProductBatchResultVO result=service.batchGenerateCodes(7L,request);
        assertEquals(Collections.singletonList(1L),result.getSuccessIds());assertEquals(3,result.getFailedCount());verify(mapper,times(1)).update(isNull(),any());
    }

    @Test void batchTextReusesExistingFieldsWithoutSchemaChange() {
        ProductMapper mapper=mock(ProductMapper.class);
        ProductBatchManageServiceImpl service=new ProductBatchManageServiceImpl(mapper,mock(ProductSpecMapper.class),mock(ProductScheduleMapper.class),mock(ProductService.class),mock(ProductEsService.class));
        Product own=product(1L,7L,0);own.setDescription("旧词 旧词");when(mapper.selectBatchIds(anyCollection())).thenReturn(Collections.singletonList(own));when(mapper.update(isNull(),any())).thenReturn(1);
        ProductBatchTextRequest request=new ProductBatchTextRequest();request.setProductIds(Collections.singletonList(1L));request.setField("description");request.setAction("replaceAll");request.setOldValue("旧词");request.setValue("新词");
        ProductBatchResultVO result=service.batchUpdateText(7L,request);assertEquals(1,result.getSuccessCount());
        request.setField("nonexistent");assertThrows(BusinessException.class,()->service.batchUpdateText(7L,request));
    }
    private static Product product(long id,long owner,int deleted) {Product p=new Product();p.setId(id);p.setCreateUserId(owner);p.setDeleted(deleted);p.setStatus(2);return p;}
}
