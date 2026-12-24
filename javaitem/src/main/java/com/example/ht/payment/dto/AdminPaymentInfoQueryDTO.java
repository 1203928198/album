package com.example.ht.payment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;

/**
 * 管理端支付信息查询条件（需求6：支付信息查看-只读）
 *
 * <p>筛选口径说明（与 {@code AdminPaymentInfoServiceImpl} 保持一致）：
 * <ul>
 *   <li>keyword：订单号/交易号/用户关键字 —— 匹配 payment_order.pay_order_no、biz_order_no、
 *       third_pay_no、channel_trade_no 的模糊包含，或 sys_user（逻辑未删除）昵称/登录账号的模糊包含；</li>
 *   <li>payStatus：payment_order.pay_status（1-待支付 2-支付中 3-支付成功 4-支付失败 5-已关闭 6-已退款，
 *       另枚举预留 7-退款失败），精确匹配；</li>
 *   <li>payMethod：payment_order.pay_method（如 DOUGONG-汇付 / PLATFORM_WECHAT / WECHAT_MP /
 *       WECHAT_VIRTUAL_PAY / BALANCE），精确匹配；</li>
 *   <li>时间：dateType=today|yesterday|last7days|last30days|custom，custom（或直接传 startDate/endDate）时
 *       取 startDate/endDate；统一按 payment_order.create_time（支付单创建时间）筛选，含首尾整天；
 *       （不按 pay_time 筛选，pay_time 仅作展示；如后续需要可扩展列参数）</li>
 *   <li>sort：create_time(默认，desc)|pay_time|payment_amount；order：asc|desc（默认 desc）。
 *       排序只做白名单映射，防止注入。</li>
 * </ul>
 */
@Data
@Schema(description = "管理端支付信息分页/汇总查询条件（需求6）")
public class AdminPaymentInfoQueryDTO {

    @Schema(description = "页码，从1开始", example = "1")
    @Min(value = 1, message = "page 必须大于0")
    private Integer page = 1;

    @Schema(description = "每页大小，最大100", example = "20")
    @Min(value = 1, message = "size 必须大于0")
    @Max(value = 100, message = "size 不能超过100")
    private Integer size = 20;

    @Schema(description = "关键字：支付订单号/业务订单号/渠道交易号/第三方流水号/用户昵称(登录账号)模糊匹配", example = "O1759")
    private String keyword;

    @Schema(description = "付款用户ID（payment_order.user_id，关联sys_user.id）", example = "82")
    private Long userId;

    @Schema(description = "支付状态：1-待支付 2-支付中 3-支付成功 4-支付失败 5-已关闭 6-已退款", example = "3")
    private Integer payStatus;

    @Schema(description = "支付渠道：DOUGONG/PLATFORM_WECHAT/WECHAT_MP/WECHAT_VIRTUAL_PAY/BALANCE等", example = "WECHAT_MP")
    private String payMethod;

    @Schema(description = "时间快捷类型：today/yesterday/last7days/last30days/custom；custom时取startDate/endDate", example = "last7days")
    private String dateType;

    @Schema(description = "自定义开始日期(含)，格式 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss；按create_time筛选", example = "2026-09-01")
    private String startDate;

    @Schema(description = "自定义结束日期(含当天23:59:59)，格式 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss", example = "2026-09-03")
    private String endDate;

    @Schema(description = "排序字段：create_time(默认)/pay_time/payment_amount", example = "create_time")
    private String sort = "create_time";

    @Schema(description = "排序方向：asc/desc，默认desc", example = "desc")
    private String order = "desc";
}
