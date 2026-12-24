package com.example.ht.publicapi.controller;

import com.example.ht.common.Result;
import com.example.ht.product.dto.ProductPageResult;
import com.example.ht.product.service.ProductService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.mapper.ShopLinkHistoryMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 公开店铺置顶商品接口（{@code GET /public/shop/{shopLink}/pinned}）单元测试。
 *
 * <p>需求背景（三-9「置顶商品 web 展示异常」）：外链 Web 店铺访客没有 token，
 * 原先置顶区调用的是需登录的 {@code /product/user/{userId}/pinned}，匿名请求被拦，
 * 置顶区与置顶列表页恒为空。本次新增公开置顶接口，本测试锁定三条关键约束：</p>
 * <ol>
 *   <li>店铺不存在 → 404，且不触发任何商品查询；</li>
 *   <li>私密店铺（相册设密）→ 403，同样不触发商品查询（不泄漏商品数据）；</li>
 *   <li>正常店铺 → 以 shopLink 解析出的 userId 查询，且 currentUserId 必须为 null（匿名视角），
 *       分页参数做越界夹取。</li>
 * </ol>
 */
class PublicShopPinnedControllerTest {

    /** 与被测控制器构造器参数顺序一致的 mock 组装（其余依赖本用例不涉及，传 null）。 */
    private static PublicShopController controller(ShopInfoMapper shopInfoMapper,
                                                   ProductService productService,
                                                   UserMapper userMapper) {
        return new PublicShopController(
                null,
                shopInfoMapper,
                productService,
                null,
                userMapper,
                mock(ShopLinkHistoryMapper.class),
                null,
                null,
                null,
                null,
                null,
                null
        );
    }

    /**
     * 构造一个"店铺 demo 存在"的最小环境。
     *
     * <p>albumVisibility 只影响后续 {@link #ownerWithVisibility(Integer)} 的店主资料，
     * 本方法只负责 shopLink → userId 的解析；shopLinkHistoryMapper 保持 null
     * （主表命中后不会走历史表兜底）。</p>
     */
    private static ShopInfoMapper shopLinkOf(long shopUserId) {
        ShopInfoMapper shopInfoMapper = mock(ShopInfoMapper.class);
        ShopInfo shopInfo = new ShopInfo();
        shopInfo.setUserId(shopUserId);
        when(shopInfoMapper.selectByLink("demo")).thenReturn(shopInfo);
        return shopInfoMapper;
    }

    private static UserMapper ownerWithVisibility(Integer albumVisibility) {
        UserMapper userMapper = mock(UserMapper.class);
        User owner = new User();
        owner.setAlbumVisibility(albumVisibility);
        if (Integer.valueOf(1).equals(albumVisibility)) {
            owner.setAlbumPassword("test-private-album-password");
        }
        when(userMapper.selectById(9L)).thenReturn(owner);
        return userMapper;
    }

    @Test
    void unknownShopLinkReturns404WithoutQueryingProducts() {
        ShopInfoMapper shopInfoMapper = mock(ShopInfoMapper.class);
        // selectByLink 未打桩 → 返回 null（店铺不存在）
        ProductService productService = mock(ProductService.class);
        PublicShopController controller = controller(shopInfoMapper, productService, mock(UserMapper.class));

        Result<ProductPageResult> result = controller.pinned("not-exists", 1, 10);

        assertEquals(404, result.getCode());
        verify(productService, never()).getPinnedProductsByUserIdWithEs(any(), any(), any(), any());
    }

    @Test
    void privateShopReturns403WithoutQueryingProducts() {
        ProductService productService = mock(ProductService.class);
        PublicShopController controller = controller(
                shopLinkOf(9L),
                productService,
                ownerWithVisibility(1)
        );

        Result<ProductPageResult> result = controller.pinned("demo", 1, 10);

        assertEquals(403, result.getCode());
        verify(productService, never()).getPinnedProductsByUserIdWithEs(any(), any(), any(), any());
    }

    @Test
    void publicShopQueriesPinnedProductsAsAnonymousViewer() {
        ProductService productService = mock(ProductService.class);
        ProductPageResult expected = new ProductPageResult(1, 10, 0L, new ArrayList<>());
        when(productService.getPinnedProductsByUserIdWithEs(eq(9L), isNull(), anyInt(), anyInt()))
                .thenReturn(expected);
        PublicShopController controller = controller(
                shopLinkOf(9L),
                productService,
                ownerWithVisibility(0)
        );

        Result<ProductPageResult> result = controller.pinned("demo", 1, 10);

        // 店铺范围只能由 shopLink 解析结果决定；匿名视角 currentUserId 必须为 null
        ArgumentCaptor<Long> currentUserCaptor = ArgumentCaptor.forClass(Long.class);
        verify(productService).getPinnedProductsByUserIdWithEs(
                eq(9L), currentUserCaptor.capture(), eq(1), eq(10));
        assertNull(currentUserCaptor.getValue());
        // Result.success 的 success 字段是 Boolean：用 assertEquals 显式比较，
        // 避免 assertTrue(Boolean) 命中 assertTrue(boolean) / assertTrue(BooleanSupplier) 重载歧义。
        assertEquals(Boolean.TRUE, result.getSuccess(), "正常店铺应返回成功");
        assertEquals(200, result.getCode());
        assertEquals(expected, result.getData());
    }

    @Test
    void pageAndSizeAreClampedToSafeRange() {
        ProductService productService = mock(ProductService.class);
        when(productService.getPinnedProductsByUserIdWithEs(eq(9L), isNull(), anyInt(), anyInt()))
                .thenReturn(new ProductPageResult(1, 500, 0L, new ArrayList<>()));
        PublicShopController controller = controller(
                shopLinkOf(9L),
                productService,
                ownerWithVisibility(0)
        );

        // page<=0 → 1；size<=0 → 10
        controller.pinned("demo", 0, 0);
        verify(productService).getPinnedProductsByUserIdWithEs(eq(9L), isNull(), eq(1), eq(10));

        // size 超上限 → 夹到 500（与店主侧 /product/user/{userId}/pinned 同口径）
        controller.pinned("demo", 2, 9999);
        verify(productService).getPinnedProductsByUserIdWithEs(eq(9L), isNull(), eq(2), eq(500));
    }
}
