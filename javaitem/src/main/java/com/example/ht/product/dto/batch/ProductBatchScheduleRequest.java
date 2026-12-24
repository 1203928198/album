package com.example.ht.product.dto.batch;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotNull;
import java.io.Serializable;
import java.util.List;

/**
 * 商品批量定时上下架请求（商家端 /product/batch/schedule）
 *
 * <p>为每件商品写入一条"待执行"的定时任务记录（sys_product_schedule），
 * 由后台 @Scheduled 扫描任务到点执行（复用既有批量上/下架逻辑）。</p>
 *
 * <p>示例 body：
 * <pre>
 * {
 *   "productIds": [1,2],
 *   "action": "unpublish",     // publish-定时上架 | unpublish-定时下架
 *   "executeTime": "2026-09-05 23:00:00"
 * }
 * </pre>
 * </p>
 *
 * @author ht
 * @since 2026-09-04
 */
@Data
@Schema(description = "商品批量定时上下架请求")
public class ProductBatchScheduleRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 商品ID列表（最多500个，由服务端拦截） */
    @NotEmpty(message = "商品ID列表不能为空")
    @Schema(description = "商品ID列表（最多500个）")
    private List<Long> productIds;

    /** 定时动作：publish-上架 | unpublish-下架（兼容 1/2） */
    @NotNull(message = "定时动作action不能为空")
    @Schema(description = "定时动作：publish-上架 | unpublish-下架", example = "unpublish")
    private String action;

    /** 计划执行时间，格式 yyyy-MM-dd HH:mm:ss，必须晚于当前时间 */
    @NotNull(message = "计划执行时间executeTime不能为空")
    @Schema(description = "计划执行时间 yyyy-MM-dd HH:mm:ss", example = "2026-09-05 23:00:00")
    private String executeTime;
}
