package com.example.ht.controller;

import com.example.ht.common.Result;
import com.example.ht.entity.InterventionEvidence;
import com.example.ht.entity.InterventionReply;
import com.example.ht.entity.OrderIntervention;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.order.InterventionEvidenceService;
import com.example.ht.service.order.OrderInterventionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 订单平台介入API控制器
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
@RestController
@RequestMapping("/order/intervention")
@RequiredArgsConstructor
@Tag(name = "OrderIntervention", description = "订单平台介入接口")
public class OrderInterventionController {

    private final OrderInterventionService interventionService;
    private final InterventionEvidenceService evidenceService;

    /**
     * 买家/卖家申请平台介入
     */
    @PostMapping("/apply")
    @Operation(summary = "申请平台介入")
    public Result<Map<String, Object>> applyIntervention(@RequestBody Map<String, Object> request) {
        Long applicantId = SecurityUserUtil.currentUserIdOrNull();
        if (applicantId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String orderNo = (String) request.get("orderNo");
            Integer applicantType = Integer.valueOf(request.get("applicantType").toString()); // 1-买家, 2-卖家
            // 兼容新旧字段名: interventionType/reasonType, reason/reasonDesc
            String reasonType = request.get("interventionType") != null ?
                              (String) request.get("interventionType") : (String) request.get("reasonType");
            String reasonDesc = request.get("reason") != null ?
                              (String) request.get("reason") : (String) request.get("reasonDesc");
            String evidenceImages = request.get("evidenceImages") != null ?
                                  request.get("evidenceImages").toString() : null;
            String evidenceDesc = (String) request.get("evidenceDesc");

            String interventionNo = interventionService.applyIntervention(
                orderNo, applicantId, applicantType, reasonType, reasonDesc,
                evidenceImages, evidenceDesc
            );

            Map<String, Object> response = new java.util.HashMap<>();
            response.put("interventionNo", interventionNo);
            response.put("message", "平台介入申请已提交");
            response.put("estimatedHandleTime", "3个工作日内");

            return Result.success(response);

        } catch (Exception e) {
            log.error("申请平台介入失败 applicantId={}", applicantId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 查询介入详情
     */
    @GetMapping("/detail/{interventionNo}")
    @Operation(summary = "查询介入详情")
    public Result<OrderIntervention> getInterventionDetail(@PathVariable String interventionNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            OrderIntervention intervention = interventionService.getInterventionDetail(interventionNo);

            if (intervention == null) {
                return Result.error("介入记录不存在");
            }

            // 权限校验（申请人或对方当事人均可查看）
            // 需要通过订单信息判断用户是否为买家或卖家
            boolean hasPermission = interventionService.checkInterventionPermission(intervention, userId);
            if (!hasPermission) {
                return Result.error(403, "无权查看此介入记录");
            }

            return Result.success(intervention);

        } catch (Exception e) {
            log.error("查询介入详情失败 interventionNo={}", interventionNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 通过订单号查询最新介入记录
     */
    @GetMapping("/by-order/{orderNo}")
    @Operation(summary = "通过订单号查询最新介入记录")
    public Result<OrderIntervention> getInterventionByOrderNo(@PathVariable String orderNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            OrderIntervention intervention = interventionService.getLatestInterventionByOrderNo(orderNo);

            if (intervention == null) {
                return Result.success(null);
            }

            // 权限校验（申请人或对方当事人均可查看）
            boolean hasPermission = interventionService.checkInterventionPermission(intervention, userId);
            if (!hasPermission) {
                return Result.error(403, "无权查看此介入记录");
            }

            return Result.success(intervention);

        } catch (Exception e) {
            log.error("查询介入详情失败 orderNo={}", orderNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 提交补充证据
     */
    @PostMapping("/evidence/submit")
    @Operation(summary = "提交补充证据")
    public Result<Map<String, Object>> submitEvidence(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String interventionNo = (String) request.get("interventionNo");
            Integer submitterType = Integer.valueOf(request.get("submitterType").toString());
            String images = request.get("images") != null ? request.get("images").toString() : null;
            String description = (String) request.get("description");

            Long evidenceId = evidenceService.submitEvidence(
                interventionNo, userId, submitterType, images, description
            );

            Map<String, Object> response = new java.util.HashMap<>();
            response.put("evidenceId", evidenceId);
            response.put("message", "证据提交成功");

            return Result.success(response);

        } catch (Exception e) {
            log.error("提交补充证据失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取介入的所有补充证据
     */
    @GetMapping("/evidence/list/{interventionNo}")
    @Operation(summary = "获取介入的所有补充证据")
    public Result<List<InterventionEvidence>> getEvidenceList(@PathVariable String interventionNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            // 先检查权限
            OrderIntervention intervention = interventionService.getInterventionDetail(interventionNo);
            if (intervention == null) {
                return Result.error("介入记录不存在");
            }

            boolean hasPermission = interventionService.checkInterventionPermission(intervention, userId);
            if (!hasPermission) {
                return Result.error(403, "无权查看此介入记录");
            }

            List<InterventionEvidence> evidenceList = evidenceService.getEvidenceList(interventionNo);
            return Result.success(evidenceList);

        } catch (Exception e) {
            log.error("获取补充证据列表失败 interventionNo={}", interventionNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取介入的回复记录列表
     */
    @GetMapping("/reply/list/{interventionNo}")
    @Operation(summary = "获取介入的回复记录列表")
    public Result<List<InterventionReply>> getReplyList(@PathVariable String interventionNo) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            OrderIntervention intervention = interventionService.getInterventionDetail(interventionNo);
            if (intervention == null) {
                return Result.error("介入记录不存在");
            }

            boolean hasPermission = interventionService.checkInterventionPermission(intervention, userId);
            if (!hasPermission) {
                return Result.error(403, "无权查看此介入记录");
            }

            List<InterventionReply> replyList = interventionService.getReplyList(interventionNo);
            return Result.success(replyList);

        } catch (Exception e) {
            log.error("获取回复列表失败 interventionNo={}", interventionNo, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 删除证据
     */
    @DeleteMapping("/evidence/{evidenceId}")
    @Operation(summary = "删除证据")
    public Result<String> deleteEvidence(@PathVariable Long evidenceId) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            evidenceService.deleteEvidence(evidenceId, userId, false);
            return Result.success("删除成功");

        } catch (Exception e) {
            log.error("删除证据失败 evidenceId={}", evidenceId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 申请人撤销介入
     */
    @PostMapping("/cancel")
    @Operation(summary = "申请人撤销介入")
    public Result<String> cancelIntervention(@RequestBody Map<String, Object> request) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String interventionNo = (String) request.get("interventionNo");
            interventionService.cancelIntervention(interventionNo, userId);
            return Result.success("撤销成功");

        } catch (Exception e) {
            log.error("撤销介入失败 userId={}", userId, e);
            return Result.error(e.getMessage());
        }
    }
}
