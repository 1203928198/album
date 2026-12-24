package com.example.ht.product.search;

import com.example.ht.dto.ProductImageSearchDTO;
import com.example.ht.dto.ProductImageSearchResultDTO;
import com.example.ht.product.controller.ProductController;
import com.example.ht.product.service.ProductService;
import com.example.ht.publicapi.controller.PublicShopController;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.SysUserPrefService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;

import javax.servlet.http.HttpServletRequest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImageSearchCandidateControllerTest {

    @BeforeEach
    @AfterEach
    void clearViewerIdentity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatedControllerCopiesCandidateIdIntoSearchDto() {
        ProductService productService = mock(ProductService.class);
        ProductController controller = new ProductController(
                null,
                productService,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                mock(SysUserPrefService.class)
        );
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Authorization")).thenReturn(null);
        when(productService.searchProductsByImage(any(ProductImageSearchDTO.class)))
                .thenReturn(new ProductImageSearchResultDTO());

        controller.searchProductsByImage(
                image(),                 // image
                null,                    // keyword
                null,                    // keywordFallback（2026-10-29 新增；null=回退纯图搜的旧口径）
                null,                    // category
                null,                    // minPrice
                null,                    // maxPrice
                1,                       // page
                50,                      // size
                "dynamic",               // searchScope
                null,                    // targetUserId
                "screenshot_top_media",  // candidateId
                null,                    // queryVariant
                0.7D,                    // similarityThreshold
                false,                   // onlyInStock
                // 图六：主站签名新增的排序/筛选参数
                "comprehensive",         // sortType
                true,                    // priceAscending
                "",                      // startTime
                "",                      // endTime
                "",                      // sourceList
                "",                      // categoryList
                request                  // HttpServletRequest
        );

        ArgumentCaptor<ProductImageSearchDTO> captor = ArgumentCaptor.forClass(ProductImageSearchDTO.class);
        verify(productService).searchProductsByImage(captor.capture());
        assertEquals("screenshot_top_media", captor.getValue().getCandidateId());
    }

    @Test
    void publicShopControllerCopiesCandidateIdIntoShopScopedSearchDto() {
        ProductService productService = mock(ProductService.class);
        ShopInfoMapper shopInfoMapper = mock(ShopInfoMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        ShopInfo shopInfo = new ShopInfo();
        shopInfo.setUserId(9L);
        User owner = new User();
        owner.setAlbumVisibility(0);
        when(shopInfoMapper.selectByLink("demo")).thenReturn(shopInfo);
        when(userMapper.selectById(9L)).thenReturn(owner);
        when(productService.searchProductsByImage(any(ProductImageSearchDTO.class)))
                .thenReturn(new ProductImageSearchResultDTO());
        PublicShopController controller = new PublicShopController(
                null,
                shopInfoMapper,
                productService,
                null,
                userMapper,
                null,
                null,
                null,
                null,
                null,
                // 需求11.1-28：新增品牌筛选列表配置服务（本用例不涉及品牌）
                null,
                null
        );

        controller.searchByImage(
                "demo",                  // shopLink
                image(),                 // image
                null,                    // keyword
                null,                    // category（本次补齐：历史用例漏了这个形参，导致参数错位）
                1,                       // page
                50,                      // size
                "screenshot_top_square", // candidateId
                null,                    // queryVariant
                0.7D,                    // similarityThreshold
                false,                   // onlyInStock
                // 图六：排序/筛选参数（与主站 /product/searchByImage 同名同义）
                "comprehensive",         // sortType
                true,                    // priceAscending
                "",                      // startTime
                "",                      // endTime
                "",                      // sourceList
                ""                       // categoryList
        );

        ArgumentCaptor<ProductImageSearchDTO> captor = ArgumentCaptor.forClass(ProductImageSearchDTO.class);
        verify(productService).searchProductsByImage(captor.capture());
        assertEquals("screenshot_top_square", captor.getValue().getCandidateId());
        assertEquals("shop", captor.getValue().getSearchScope());
        assertEquals(9L, captor.getValue().getTargetUserId());
    }

    /**
     * 图六回归：公开店铺图搜必须真正接收排序/筛选参数（此前被 Spring 静默丢弃），
     * 并且这些参数不得影响范围边界 —— searchScope/targetUserId/currentUserId 仍然
     * 只能来自 shopLink 解析结果，调用方无法借此查到别家店铺的商品。
     */
    @Test
    void publicShopControllerAppliesSortAndFilterParamsWithoutWideningShopScope() {
        ProductService productService = mock(ProductService.class);
        ShopInfoMapper shopInfoMapper = mock(ShopInfoMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        ShopInfo shopInfo = new ShopInfo();
        shopInfo.setUserId(9L);
        User owner = new User();
        owner.setAlbumVisibility(0);
        when(shopInfoMapper.selectByLink("demo")).thenReturn(shopInfo);
        when(userMapper.selectById(9L)).thenReturn(owner);
        when(productService.searchProductsByImage(any(ProductImageSearchDTO.class)))
                .thenReturn(new ProductImageSearchResultDTO());
        PublicShopController controller = new PublicShopController(
                null,
                shopInfoMapper,
                productService,
                null,
                userMapper,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        controller.searchByImage(
                "demo",                  // shopLink
                image(),                 // image
                "12",                    // keyword
                null,                    // category（同上补齐，保持后续参数不错位）
                2,                       // page
                20,                      // size
                null,                    // candidateId
                null,                    // queryVariant
                0.7D,                    // similarityThreshold
                true,                    // onlyInStock
                // 图六：排序/筛选参数
                "price",                 // sortType
                false,                   // priceAscending
                "2024-01-01",            // startTime
                "2024-12-31",            // endTime
                "5,7",                   // sourceList
                null                     // categoryList
        );

        ArgumentCaptor<ProductImageSearchDTO> captor = ArgumentCaptor.forClass(ProductImageSearchDTO.class);
        verify(productService).searchProductsByImage(captor.capture());
        ProductImageSearchDTO dto = captor.getValue();
        assertEquals("price", dto.getSortType());
        assertEquals(false, dto.getPriceAscending());
        assertEquals("2024-01-01", dto.getStartTime());
        assertEquals("2024-12-31", dto.getEndTime());
        assertEquals("5,7", dto.getSourceList());
        // categoryList 缺省时规范化为空串（而非 null），避免下游解析分支出现意外行为
        assertEquals("", dto.getCategoryList());
        // 范围边界：始终锁死在 shopLink 解析出的店主，且与传入的筛选参数无关
        assertEquals("shop", dto.getSearchScope());
        assertEquals(9L, dto.getTargetUserId());
        // 店铺范围是店主，访问身份仍是匿名访客，不能借店主身份扩大可见商品范围。
        assertNull(dto.getCurrentUserId());
    }

    @Test
    void authenticatedControllerCopiesFullQueryVariantIntoSearchDto() {
        ProductService productService = mock(ProductService.class);
        ProductController controller = new ProductController(
                null,
                productService,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                mock(SysUserPrefService.class)
        );
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("Authorization")).thenReturn(null);
        when(productService.searchProductsByImage(any(ProductImageSearchDTO.class)))
                .thenReturn(new ProductImageSearchResultDTO());

        controller.searchProductsByImage(
                image(),                 // image
                null,                    // keyword
                null,                    // keywordFallback（2026-10-29 新增；null=回退纯图搜的旧口径）
                null,                    // category
                null,                    // minPrice
                null,                    // maxPrice
                1,                       // page
                50,                      // size
                "dynamic",               // searchScope
                null,                    // targetUserId
                null,                    // candidateId
                "full",                  // queryVariant
                0.7D,                    // similarityThreshold
                false,                   // onlyInStock
                // 图六：主站签名新增的排序/筛选参数
                "comprehensive",         // sortType
                true,                    // priceAscending
                "",                      // startTime
                "",                      // endTime
                "",                      // sourceList
                "",                      // categoryList
                request                  // HttpServletRequest
        );

        ArgumentCaptor<ProductImageSearchDTO> captor = ArgumentCaptor.forClass(ProductImageSearchDTO.class);
        verify(productService).searchProductsByImage(captor.capture());
        assertEquals("full", captor.getValue().getQueryVariant());
    }

    private static MockMultipartFile image() {
        return new MockMultipartFile("image", "query.jpg", "image/jpeg", new byte[]{1, 2, 3});
    }
}
