package com.example.ht.product.dto.batch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 商品批量价格调整请求（商家端 /product/batch/price）
 *
 * <p><b>模型口径（以实体为准）</b>：商品共 5 档价格列 price/price1/price2/price3/price4
 * （售价/拿货价/批发价/打包价/代发价），另有 *_num 排序数值列；
 * 规格明细存 product_spec 表（同时冗余 sys_product.spec_detail_list JSON），每个 SKU 行同样含 price/price1~price4。
 * price 列支持区间文本（如 "10~20"）。<b>系统无独立"原价"列</b>，
 * 因此 direction=setOriginal 不支持（服务端返回可读拦截原因，字段缺口待产品确认）。</p>
 *
 * <p>示例 body：
 * <pre>
 * {
 *   "productIds": [1,2,3],
 *   "scope": "main",               // main-商品五档主列 | spec-规格SKU各档 | all-两者都调
 *   "priceField": "price",         // price|price1|price2|price3|price4|all
 *   "mode": "amount",              // amount-按金额(fixed别名) | ratio-按比例 | set-直接设定(uniform别名)
 *   "direction": "increase",       // increase-加 | decrease-减 | set(仅mode=set)
 *   "value": 10,                   // mode=amount:元；mode=ratio:百分比(10=+10%)；mode=set:目标价
 *   "roundToTwo": true             // true-保留两位小数(默认)；false-去小数取整
 * }
 * </pre>
 * </p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Data
@Schema(description = "商品批量价格调整请求")
public class ProductBatchPriceRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID列表（最多500个，由服务端拦截） */
    @NotEmpty(message = "商品ID列表不能为空")
    @Schema(description = "商品ID列表（最多500个）")
    private List<Long> productIds;

    /**
     * 调整范围：main-商品主档价格列 | spec-规格SKU价格 | all-主档+规格都调整
     * 默认 main
     */
    @Schema(description = "调整范围：main-主档 | spec-规格SKU | all-都调整", example = "main")
    private String scope = "main";

    /**
     * 目标价格档：price(售价)|price1(拿货)|price2(批发)|price3(打包)|price4(代发)|all(全部五档)
     * 默认 price
     */
    @Schema(description = "价格档：price|price1|price2|price3|price4|all", example = "price")
    private String priceField = "price";

    /**
     * 调整方式：amount-按金额（兼容别名 fixed）| ratio-按比例（兼容别名 percent）| set-直接设定（兼容别名 uniform）
     */
    @NotNull(message = "调整方式mode不能为空")
    @Schema(description = "调整方式：amount-金额 | ratio-比例 | set-直接设定", example = "amount")
    private String mode;

    /**
     * 调整方向：increase-加价（兼容 add）| decrease-减价（兼容 subtract）| set-直接设定（仅 mode=set）
     * direction=setOriginal 因系统无"原价"列而不支持，请求整体拦截。
     */
    @NotNull(message = "调整方向direction不能为空")
    @Schema(description = "调整方向：increase-加价 | decrease-减价 | set-直接设定", example = "increase")
    private String direction;

    /**
     * 调整值：mode=amount 时为金额（元）；mode=ratio 时为百分比（10 表示 10%）；mode=set 时为目标价格。
     * 金额/比例必须大于0；目标价允许为 0~9999999.99。
     */
    @NotNull(message = "调整值value不能为空")
    @Schema(description = "调整值", example = "10")
    private BigDecimal value;

    /**
     * 是否保留两位小数：true-保留两位（默认）；false-去掉小数取整
     */
    @Schema(description = "是否保留两位小数（默认true）", example = "true")
    private Boolean roundToTwo = true;
}
