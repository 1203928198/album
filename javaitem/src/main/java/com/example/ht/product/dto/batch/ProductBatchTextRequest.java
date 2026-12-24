package com.example.ht.product.dto.batch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 商品批量文案调整请求（商家端 /product/batch/text）
 *
 * <p><b>模型口径（以实体为准）</b>：支持字段 name(名称)/description(描述)/productCode(货号)/barcode(条形码)。
 * 需求中提到的"好友文案"(friendCopy) 经调研 <b>不是商品字段</b>（仅转存/同步阶段对来源文案的处理概念），
 * 传入该字段时服务端返回可读拦截原因（字段缺口，待产品确认）。</p>
 *
 * <p>示例 body：
 * <pre>
 * {
 *   "productIds": [1,2],
 *   "field": "name",              // name|description|productCode|barcode
 *   "action": "prepend",          // replaceAll-替换 | prepend-前缀 | append-后缀
 *   "oldValue": "旧词",            // 仅 action=replaceAll 且做"部分替换"时必填
 *   "value": "新内容"
 * }
 * </pre>
 * action=replaceAll 时：传入 oldValue 则把字段中所有 oldValue 替换为 value；
 * 未传 oldValue 则整字段替换为 value（可传空串清空字段）。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Data
@Schema(description = "商品批量文案调整请求")
public class ProductBatchTextRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID列表（最多500个，由服务端拦截） */
    @NotEmpty(message = "商品ID列表不能为空")
    @Schema(description = "商品ID列表（最多500个）")
    private List<Long> productIds;

    /**
     * 目标文案字段：name|description|productCode|barcode
     * 不存在的字段（如 friendCopy）返回字段缺口拦截原因。
     */
    @NotNull(message = "文案字段field不能为空")
    @Schema(description = "文案字段：name|description|productCode|barcode", example = "name")
    private String field;

    /**
     * 操作：replaceAll-替换 | prepend-前缀追加 | append-后缀追加
     */
    @NotNull(message = "操作类型action不能为空")
    @Schema(description = "操作：replaceAll|prepend|append", example = "prepend")
    private String action;

    /**
     * 替换/追加内容：replaceAll(未传oldValue)=整字段新值（可为空串）；replaceAll(传oldValue)=替换文案；
     * prepend/append=前后缀文案（不允许为空）
     */
    @Schema(description = "替换/追加内容")
    private String value;

    /**
     * 仅 action=replaceAll 且需"部分替换"时使用：把字段中所有 oldValue 出现替换为 value
     */
    @Schema(description = "被替换的原文（仅replaceAll部分替换时必填）")
    private String oldValue;
}
