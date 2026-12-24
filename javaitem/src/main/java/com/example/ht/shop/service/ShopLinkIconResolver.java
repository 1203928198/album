package com.example.ht.shop.service;

import com.example.ht.doc.entity.SysDoc;
import com.example.ht.doc.service.SysDocService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 相册链接图标（linkIcon）取值解析器。
 *
 * <p>现状：小程序「相册网址」设置页上传图片走 {@code POST /local-file/upload}，
 * 拿到 {@code data.fileUrl} 后把<b>可直接访问的 URL</b>提交给 {@code POST /shop/update}，
 * 因此 {@code shop_link_history.link_icon} 存的通常是 URL（见 my-shop
 * {@code subpages/mine/shopLink/shopLink.vue} 的 uploadLinkIcon / saveShopLink）。</p>
 *
 * <p>但历史数据/其它端可能存的是 {@code sys_doc.docId}（纯数字），直接丢给 {@code <image src>} 渲染不出来，
 * 表现为"图标设置保存了但不显示"。这里做统一兜底解析：</p>
 * <ul>
 *   <li>null / 空白 → null（上层回退管理端默认值或前端占位图）；</li>
 *   <li>纯数字 → 当成 docId，用 {@link SysDocService#resolveAccessUrl(SysDoc)} 解析成可访问 URL；</li>
 *   <li>其它（http(s) URL / 相对路径）→ 原样返回。</li>
 * </ul>
 *
 * <p>解析失败（docId 不存在 / 记录已删除）时返回原值，避免把商家已保存的数据凭空抹掉。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopLinkIconResolver {

    private final SysDocService sysDocService;

    /**
     * 把 linkIcon 原值解析成前端可直接渲染的 URL。
     *
     * @param raw {@code shop_link_history.link_icon} 原值（URL 或 docId 字符串）
     * @return 可访问 URL；解析不了时返回 trim 后的原值；原值为空白时返回 null
     */
    public String resolve(String raw) {
        String value = ShopLinkDefaultConfigService.trimToNull(raw);
        if (value == null) {
            return null;
        }
        if (!isAllDigits(value)) {
            return value;
        }
        try {
            Long docId = Long.valueOf(value);
            String url = sysDocService.resolveAccessUrl(sysDocService.getById(docId));
            if (url != null && !url.trim().isEmpty()) {
                return url;
            }
            log.warn("相册链接图标 docId 未解析出可访问URL，返回原值: docId={}", docId);
        } catch (Exception e) {
            log.warn("相册链接图标 docId 解析失败，返回原值: value={}, error={}", value, e.toString());
        }
        return value;
    }

    /** 纯数字（且长度不超过 Long 范围）才可能是 docId，避免把普通内容误判。 */
    private static boolean isAllDigits(String value) {
        if (value.length() > 19) {
            return false;
        }
        for (int i = 0; i < value.length(); i++) {
            if (!Character.isDigit(value.charAt(i))) {
                return false;
            }
        }
        return true;
    }
}
