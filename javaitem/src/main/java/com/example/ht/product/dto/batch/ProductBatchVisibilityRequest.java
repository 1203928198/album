package com.example.ht.product.dto.batch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 商品批量可见性请求（商家端 /product/batch/visibility）
 *
 * <p>商品级可见性字段为 sys_product.viewer：
 * 0-所有人可见（"谁可以看"，与 /product/batch/set-viewer 的"所有人可见"等价）、1-仅自己可见。
 * 本接口为既有 /product/batch/set-viewer 能力的数值化适配（复用 ProductService.batchSetViewer 执行体），
 * 并补充逐商品失败原因。规格/各档价格可见性(priceX.type 1公开/2私密/3部分可见/4不给谁看)不在本接口范围。</p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Data
@Schema(description = "商品批量可见性请求")
public class ProductBatchVisibilityRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID列表（最多500个，由服务端拦截） */
    @NotEmpty(message = "商品ID列表不能为空")
    @Schema(description = "商品ID列表（最多500个）")
    private List<Long> productIds;

    /** 可见性：0-所有人可见，1-仅自己可见 */
    @NotNull(message = "可见性visible不能为空")
    @Schema(description = "可见性：0-所有人可见，1-仅自己可见", example = "0")
    private Integer visible;
}
