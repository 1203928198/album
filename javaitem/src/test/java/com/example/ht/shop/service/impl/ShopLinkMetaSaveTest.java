package com.example.ht.shop.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableFieldInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.ht.doc.service.SysDocService;
import com.example.ht.product.mapper.ProductMapper;
import com.example.ht.service.ImageThumbnailService;
import com.example.ht.shop.cache.ShopHomeSwrCacheService;
import com.example.ht.shop.entity.ShopInfo;
import com.example.ht.shop.entity.ShopLinkHistory;
import com.example.ht.shop.mapper.ShopDecorateMapper;
import com.example.ht.shop.mapper.ShopDomainOperationLogMapper;
import com.example.ht.shop.mapper.ShopInfoMapper;
import com.example.ht.shop.mapper.ShopLinkHistoryMapper;
import com.example.ht.shop.mapper.ShopRecommendProductMapper;
import com.example.ht.shop.service.CustomDomainAuditService;
import com.example.ht.shop.service.ShopDomainDeployTaskService;
import com.example.ht.shop.service.ShopLinkDefaultConfigService;
import com.example.ht.shop.service.ShopLinkDomainConfigService;
import com.example.ht.shop.service.ShopLinkIconResolver;
import com.example.ht.shop.service.ShopLinkValidationService;
import com.example.ht.shop.service.WxQrCodeService;
import com.example.ht.shopstat.service.ShopStatService;
import com.example.ht.user.mapper.UserMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 需求16：「链接店铺上传标题/描述/关键字/图标部分无生效」「为空保存无生效」的回归测试（代码级）。
 *
 * <p>覆盖的断点：</p>
 * <ol>
 *   <li>清空保存 → 走显式 {@code LambdaUpdateWrapper.set(..., null)}，4 列必须都出现在 SET 子句里
 *       且绑定值为 null（证明不被全局 {@code update-strategy: not_null} 跳过）；</li>
 *   <li>整行不存在且 4 字段全空 → 仍然 insert 一行（读取侧读到 null，而不是「查不到行」）；</li>
 *   <li>店铺链接后缀为空 → 明确抛 {@link IllegalArgumentException}，不再静默"保存成功"；</li>
 *   <li>后缀变更 → 把老后缀的相册链接信息迁移到新后缀（否则新后缀读不到 4 个字段）；</li>
 *   <li>超长 → 与前端 maxlength 一致的上限报错；纯空格 → 视为清空。</li>
 * </ol>
 *
 * <p>说明：数据库当前连不上（Access denied），本测试全部基于 mock mapper + MyBatis-Plus
 * 真实 SQL 片段生成，不连库；真实读写往返需要真库验证。</p>
 */
class ShopLinkMetaSaveTest {

    private ShopInfoMapper shopInfoMapper;
    private ShopLinkHistoryMapper shopLinkHistoryMapper;
    private ShopLinkValidationService linkValidationService;
    private ShopHomeSwrCacheService shopHomeSwrCacheService;
    private ShopServiceImpl shopService;

    private static final Long USER_ID = 100L;

    @BeforeEach
    void setUp() {
        // MyBatis-Plus lambda → 列名解析依赖 TableInfo 缓存，单测里需要手工初始化
        // （与 ProductDeliveryTemplateBindingRepositoryTest 同款做法）
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "shop-link-meta-test");
        assistant.setCurrentNamespace("com.example.ht.shop.mapper.ShopLinkHistoryMapper");
        TableInfo tableInfo = TableInfoHelper.initTableInfo(assistant, ShopLinkHistory.class);
        assertNotNull(tableInfo);
        // link_keywords / link_description 必须被实体声明为持久化列
        // （对应的 DB 建列脚本见 src/main/resources/db/migration/V20260913__add_link_keywords_description_to_shop_link_history.sql）
        java.util.List<String> columns = new java.util.ArrayList<>();
        for (TableFieldInfo fieldInfo : tableInfo.getFieldList()) {
            columns.add(fieldInfo.getColumn());
        }
        assertTrue(columns.contains("link_keywords"), "实体应声明 link_keywords 列: " + columns);
        assertTrue(columns.contains("link_description"), "实体应声明 link_description 列: " + columns);
        // 全局 insert-strategy=not_null（application.yml:56）只会把 null 字段包进 <if> 从 INSERT 列表里去掉，
        // 不会阻止整行插入 —— 这是"清空后行不存在也要落一行"的依据
        String insertColumns = tableInfo.getAllInsertSqlColumnMaybeIf("et.");
        assertTrue(insertColumns.contains("link_keywords"), insertColumns);
        assertTrue(insertColumns.contains("<if"), "null 字段应被 not_null 策略包成条件列: " + insertColumns);

        shopInfoMapper = mock(ShopInfoMapper.class);
        shopLinkHistoryMapper = mock(ShopLinkHistoryMapper.class);
        linkValidationService = mock(ShopLinkValidationService.class);
        shopHomeSwrCacheService = mock(ShopHomeSwrCacheService.class);
        // 老后缀已有 history 行（saveShopLinkHistory 的 count 判断），避免干扰断言
        when(shopLinkHistoryMapper.selectCount(any())).thenReturn(1L);

        // 构造参数顺序 = ShopServiceImpl 字段声明顺序（全部依赖都不可为 null 时才需要逐个补齐）
        shopService = new ShopServiceImpl(
                shopInfoMapper,
                mock(ShopDecorateMapper.class),
                shopLinkHistoryMapper,
                mock(ShopDomainOperationLogMapper.class),
                mock(ProductMapper.class),
                mock(ShopRecommendProductMapper.class),
                linkValidationService,
                mock(SysDocService.class),
                mock(WxQrCodeService.class),
                mock(UserMapper.class),
                mock(CustomDomainAuditService.class),
                mock(ShopLinkDomainConfigService.class),
                mock(ShopDomainDeployTaskService.class),
                mock(ImageThumbnailService.class),
                mock(ShopStatService.class),
                shopHomeSwrCacheService,
                mock(ShopLinkDefaultConfigService.class),
                mock(ShopLinkIconResolver.class));
    }

    private ShopInfo shop(String shopLink) {
        ShopInfo shop = new ShopInfo();
        shop.setId(9L);
        shop.setUserId(USER_ID);
        shop.setShopLink(shopLink);
        when(shopInfoMapper.selectOne(any())).thenReturn(shop);
        return shop;
    }

    private void update(String shopLink, String title, String icon, String keywords, String description) {
        shopService.updateWithValidation(USER_ID, null, null, null, null, null,
                shopLink, title, icon, keywords, description,
                null, null, null, null, false,
                null, null, null, null, null);
    }

    @SuppressWarnings("unchecked")
    private LambdaUpdateWrapper<ShopLinkHistory> captureUpdateWrapper() {
        ArgumentCaptor<Wrapper<ShopLinkHistory>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(shopLinkHistoryMapper).update(isNull(), captor.capture());
        return (LambdaUpdateWrapper<ShopLinkHistory>) captor.getValue();
    }

    @Test
    void 清空四个字段保存_更新语句包含四列并绑定null() {
        shop("abc123");
        ShopLinkHistory existing = new ShopLinkHistory();
        existing.setId(77L);
        existing.setShopLink("abc123");
        existing.setLinkTitle("旧标题");
        existing.setLinkIcon("https://old/icon.png");
        existing.setLinkKeywords("旧关键词");
        existing.setLinkDescription("旧描述");
        when(shopLinkHistoryMapper.selectByShopLink("abc123")).thenReturn(existing);

        // 前端清空后提交空串（shopLink.vue saveShopLink 用 String(this.linkTitle || '').trim()）
        update("abc123", "", "", "", "");

        LambdaUpdateWrapper<ShopLinkHistory> wrapper = captureUpdateWrapper();
        String sqlSet = wrapper.getSqlSet();
        assertNotNull(sqlSet);
        assertTrue(sqlSet.contains("link_title="), "SET 子句必须包含 link_title: " + sqlSet);
        assertTrue(sqlSet.contains("link_icon="), "SET 子句必须包含 link_icon: " + sqlSet);
        assertTrue(sqlSet.contains("link_keywords="), "SET 子句必须包含 link_keywords: " + sqlSet);
        assertTrue(sqlSet.contains("link_description="), "SET 子句必须包含 link_description: " + sqlSet);

        // 4 个字段都必须绑定 null（不是被跳过），SQL 里 null 会以占位符形式出现
        Map<String, Object> params = wrapper.getParamNameValuePairs();
        Collection<Object> values = params.values();
        assertEquals(4, values.size(), "应恰好绑定 4 个参数（4 个字段的 null）: " + sqlSet);
        for (Object value : values) {
            assertNull(value, "清空保存必须绑定 null，而不是跳过该列");
        }
        verify(shopLinkHistoryMapper, never()).insert(any(ShopLinkHistory.class));
    }

    @Test
    void 纯空格保存_视为清空_同样写入null() {
        shop("abc123");
        ShopLinkHistory existing = new ShopLinkHistory();
        existing.setId(77L);
        existing.setShopLink("abc123");
        when(shopLinkHistoryMapper.selectByShopLink("abc123")).thenReturn(existing);

        // 全角空格（中文输入法常见）也必须被当成空
        update("abc123", "\u3000\u3000", "   ", " \u3000 ", "  ");

        LambdaUpdateWrapper<ShopLinkHistory> wrapper = captureUpdateWrapper();
        for (Object value : wrapper.getParamNameValuePairs().values()) {
            assertNull(value);
        }
        assertEquals(4, wrapper.getParamNameValuePairs().size());
    }

    @Test
    void 行不存在且四字段全空_仍插入一行全null记录() {
        shop("abc123");
        when(shopLinkHistoryMapper.selectByShopLink("abc123")).thenReturn(null);

        update("abc123", "", "", "", "");

        ArgumentCaptor<ShopLinkHistory> captor = ArgumentCaptor.forClass(ShopLinkHistory.class);
        verify(shopLinkHistoryMapper).insert(captor.capture());
        ShopLinkHistory inserted = captor.getValue();
        assertEquals(9L, inserted.getShopId());
        assertEquals(USER_ID, inserted.getUserId());
        assertEquals("abc123", inserted.getShopLink());
        // MyBatis-Plus insert-strategy=not_null 会把 null 字段从 INSERT 列表剔除（列默认 NULL），
        // 因此这里实体字段为 null = 数据库该行也是 NULL
        assertNull(inserted.getLinkTitle());
        assertNull(inserted.getLinkIcon());
        assertNull(inserted.getLinkKeywords());
        assertNull(inserted.getLinkDescription());
        verify(shopLinkHistoryMapper, never()).update(any(), any());
    }

    @Test
    void 店铺后缀为空_明确报错而不是静默保存成功() {
        shop(null);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> update(null, "标题", null, null, null));
        assertTrue(ex.getMessage().contains("店铺链接后缀未设置"), ex.getMessage());
        verify(shopLinkHistoryMapper, never()).insert(any(ShopLinkHistory.class));
        verify(shopLinkHistoryMapper, never()).update(any(), any());
    }

    @Test
    void 后缀变更_把老后缀的相册链接信息迁移到新后缀() {
        shop("oldsuffix");
        when(linkValidationService.validateShopLink("newsuffix", USER_ID))
                .thenReturn(ShopLinkValidationService.ValidationResult.success());

        ShopLinkHistory oldMeta = new ShopLinkHistory();
        oldMeta.setId(5L);
        oldMeta.setShopLink("oldsuffix");
        oldMeta.setLinkTitle("老标题");
        oldMeta.setLinkIcon("https://cdn/old.png");
        oldMeta.setLinkKeywords("老关键词");
        oldMeta.setLinkDescription("老描述");
        when(shopLinkHistoryMapper.selectByShopLink("oldsuffix")).thenReturn(oldMeta);
        when(shopLinkHistoryMapper.selectByShopLink("newsuffix")).thenReturn(null);

        // 只改后缀、不提交 4 个字段（其它装修入口/直接调用 API 的场景）
        update("newsuffix", null, null, null, null);

        ArgumentCaptor<ShopLinkHistory> captor = ArgumentCaptor.forClass(ShopLinkHistory.class);
        verify(shopLinkHistoryMapper).insert(captor.capture());
        ShopLinkHistory migrated = captor.getValue();
        assertEquals("newsuffix", migrated.getShopLink());
        assertEquals("老标题", migrated.getLinkTitle());
        assertEquals("https://cdn/old.png", migrated.getLinkIcon());
        assertEquals("老关键词", migrated.getLinkKeywords());
        assertEquals("老描述", migrated.getLinkDescription());
        // 保存后店铺首页 SWR 缓存必须失效（老/新后缀都失效）
        verify(shopHomeSwrCacheService).evict("home:newsuffix:null", "public:newsuffix");
        verify(shopHomeSwrCacheService).evict("home:oldsuffix:null", "public:oldsuffix");
        verify(shopHomeSwrCacheService).evict("mine:" + USER_ID);
    }

    @Test
    void 后缀变更且同时提交清空_迁移后在更新里写null() {
        shop("oldsuffix");
        when(linkValidationService.validateShopLink("newsuffix", USER_ID))
                .thenReturn(ShopLinkValidationService.ValidationResult.success());

        ShopLinkHistory oldMeta = new ShopLinkHistory();
        oldMeta.setId(5L);
        oldMeta.setShopLink("oldsuffix");
        oldMeta.setLinkTitle("老标题");
        when(shopLinkHistoryMapper.selectByShopLink("oldsuffix")).thenReturn(oldMeta);
        // 迁移先插入（模拟已迁移成功），随后 upsert 命中已存在行 → 走 update
        when(shopLinkHistoryMapper.selectByShopLink("newsuffix")).thenReturn(null, migratedRow());

        update("newsuffix", "", "https://new/icon.png", null, null);

        LambdaUpdateWrapper<ShopLinkHistory> wrapper = captureUpdateWrapper();
        String sqlSet = wrapper.getSqlSet();
        assertTrue(sqlSet.contains("link_title="), sqlSet);
        assertTrue(sqlSet.contains("link_icon="), sqlSet);
        // 未提交的字段不得出现在 SET 子句里（关键词/描述保持迁移过来的值）
        assertTrue(!sqlSet.contains("link_keywords="), "未提交的字段不应更新: " + sqlSet);
        assertTrue(!sqlSet.contains("link_description="), "未提交的字段不应更新: " + sqlSet);
    }

    private static ShopLinkHistory migratedRow() {
        ShopLinkHistory migrated = new ShopLinkHistory();
        migrated.setId(88L);
        migrated.setShopLink("newsuffix");
        migrated.setLinkTitle("老标题");
        return migrated;
    }

    /**
     * 甲方 2026-09-23「H5 打开显示标题不是配的链接标题」：
     * 目标后缀已经有行、但那一行是全空的历史空行（saveShopLinkHistory 当年补的空行）时，
     * 原实现直接 return → 商家改回用过的后缀后，之前配好的链接标题静默消失，
     * H5 只能显示管理端默认值。线上实测 shop_id=521 当前后缀 uv4f782y 就是这种空行
     * （只有图标、link_title 为 NULL），它的历史后缀 rexkghy8 上还留着商家配的「你好」。
     */
    @Test
    void 后缀变更_目标后缀只有空行_把老后缀内容补齐到空字段() {
        shop("oldsuffix");
        when(linkValidationService.validateShopLink("newsuffix", USER_ID))
                .thenReturn(ShopLinkValidationService.ValidationResult.success());

        ShopLinkHistory oldMeta = new ShopLinkHistory();
        oldMeta.setId(5L);
        oldMeta.setShopLink("oldsuffix");
        oldMeta.setLinkTitle("老标题");
        oldMeta.setLinkIcon("https://cdn/old.png");
        oldMeta.setLinkKeywords("老关键词");
        oldMeta.setLinkDescription("老描述");
        when(shopLinkHistoryMapper.selectByShopLink("oldsuffix")).thenReturn(oldMeta);

        // 目标后缀已有行，但只有图标、其余全空（历史空行 + 后来单独存过图标）
        ShopLinkHistory emptyTarget = new ShopLinkHistory();
        emptyTarget.setId(77L);
        emptyTarget.setShopLink("newsuffix");
        emptyTarget.setLinkIcon("https://cdn/kept.png");
        when(shopLinkHistoryMapper.selectByShopLink("newsuffix")).thenReturn(emptyTarget, emptyTarget);

        update("newsuffix", null, null, null, null);

        // 不新插行，改为按字段补齐空字段
        verify(shopLinkHistoryMapper, never()).insert(any(ShopLinkHistory.class));
        LambdaUpdateWrapper<ShopLinkHistory> wrapper = captureUpdateWrapper();
        String sqlSet = wrapper.getSqlSet();
        assertNotNull(sqlSet, "空行必须被补齐");
        assertTrue(sqlSet.contains("link_title="), sqlSet);
        assertTrue(sqlSet.contains("link_keywords="), sqlSet);
        assertTrue(sqlSet.contains("link_description="), sqlSet);
        // 目标行已有的图标不能被老后缀的图标覆盖
        assertTrue(!sqlSet.contains("link_icon="), "目标行已有的值不许被覆盖: " + sqlSet);
        Collection<Object> values = wrapper.getParamNameValuePairs().values();
        assertTrue(values.contains("老标题"), "标题必须补成老后缀配置的值: " + values);
    }

    /** 目标后缀有自己的内容时，仍然保留它自己的配置（不覆盖正在使用的数据） */
    @Test
    void 后缀变更_目标后缀已有内容_不覆盖() {
        shop("oldsuffix");
        when(linkValidationService.validateShopLink("newsuffix", USER_ID))
                .thenReturn(ShopLinkValidationService.ValidationResult.success());

        ShopLinkHistory oldMeta = new ShopLinkHistory();
        oldMeta.setId(5L);
        oldMeta.setShopLink("oldsuffix");
        oldMeta.setLinkTitle("老标题");
        when(shopLinkHistoryMapper.selectByShopLink("oldsuffix")).thenReturn(oldMeta);

        ShopLinkHistory targetWithOwnMeta = new ShopLinkHistory();
        targetWithOwnMeta.setId(78L);
        targetWithOwnMeta.setShopLink("newsuffix");
        targetWithOwnMeta.setLinkTitle("新后缀自己的标题");
        when(shopLinkHistoryMapper.selectByShopLink("newsuffix")).thenReturn(targetWithOwnMeta);

        update("newsuffix", null, null, null, null);

        verify(shopLinkHistoryMapper, never()).insert(any(ShopLinkHistory.class));
        // 迁移阶段不许动它；update 因为没提交 4 个字段也不会发生
        verify(shopLinkHistoryMapper, never()).update(any(), any());
    }

    @Test
    void 超长与非法值_按商家侧上限报错() {
        shop("abc123");

        assertEquals("链接标题最多60个字符",
                assertThrows(IllegalArgumentException.class, () -> update("abc123", repeat('a', 61), null, null, null))
                        .getMessage());
        assertEquals("链接图标地址过长",
                assertThrows(IllegalArgumentException.class, () -> update("abc123", null, repeat('b', 501), null, null))
                        .getMessage());
        assertEquals("链接关键词最多100个字符",
                assertThrows(IllegalArgumentException.class, () -> update("abc123", null, null, repeat('c', 101), null))
                        .getMessage());
        assertEquals("链接描述最多200个字符",
                assertThrows(IllegalArgumentException.class, () -> update("abc123", null, null, null, repeat('d', 201)))
                        .getMessage());

        verify(shopLinkHistoryMapper, never()).insert(any(ShopLinkHistory.class));
        verify(shopLinkHistoryMapper, never()).update(any(), any());
    }

    @Test
    void 未提交四个字段_完全不碰shop_link_history() {
        shop("abc123");

        update("abc123", null, null, null, null);

        verify(shopLinkHistoryMapper, never()).insert(any(ShopLinkHistory.class));
        verify(shopLinkHistoryMapper, never()).update(any(), any());
        verify(shopLinkHistoryMapper, never()).selectByShopLink(any());
    }

    @Test
    void 首尾空白会被trim_超出部分不计入长度() {
        shop("abc123");
        ShopLinkHistory existing = new ShopLinkHistory();
        existing.setId(77L);
        existing.setShopLink("abc123");
        when(shopLinkHistoryMapper.selectByShopLink("abc123")).thenReturn(existing);

        String title = "  " + repeat('x', 60) + "  ";
        update("abc123", title, null, null, null);

        LambdaUpdateWrapper<ShopLinkHistory> wrapper = captureUpdateWrapper();
        assertTrue(wrapper.getSqlSet().contains("link_title="), wrapper.getSqlSet());
        // 恰好 60 字符（trim 后）→ 通过校验，且入库的是 trim 后的值
        Object boundTitle = wrapper.getParamNameValuePairs().values().iterator().next();
        assertEquals(repeat('x', 60), boundTitle);
    }

    private static String repeat(char ch, int count) {
        char[] chars = new char[count];
        Arrays.fill(chars, ch);
        return new String(chars);
    }
}
