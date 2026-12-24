package com.example.ht.admin.controller;

import com.example.ht.common.Result;
import com.example.ht.dto.LocalFileUploadResultDTO;
import com.example.ht.entity.InterventionReply;
import com.example.ht.entity.OrderIntervention;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.service.order.OrderInterventionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 平台管理员介入管理API控制器
 * 用于平台客服/管理员处理订单纠纷介入
 *
 * @author ysg
 * @date 2025-11-30
 */
@Slf4j
@RestController
@RequestMapping("/admin/intervention")
@RequiredArgsConstructor
@Tag(name = "AdminIntervention", description = "管理员介入管理接口")
public class AdminInterventionController {

    private final OrderInterventionService interventionService;
    private final LocalFileUploadService localFileUploadService;

    /**
     * 查询待处理介入列表
     * 支持按状态筛选
     */
    @GetMapping("/pending")
    @Operation(summary = "查询待处理介入列表")
    public Result<Map<String, Object>> getPendingList(
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "0") Integer offset,
            @RequestParam(defaultValue = "20") Integer limit) {

        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            // 查询介入列表
            List<OrderIntervention> interventions = interventionService.getPendingList(status, offset, limit);

            // 构建返回数据
            Map<String, Object> response = new java.util.HashMap<>();
            response.put("list", interventions);
            response.put("total", interventions.size());
            response.put("offset", offset);
            response.put("limit", limit);

            return Result.success(response);

        } catch (Exception e) {
            log.error("查询待处理介入列表失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 查询介入详情（管理员视角）
     * 包含完整的订单信息、申请人信息、证据等
     */
    @GetMapping("/{interventionNo}")
    @Operation(summary = "查询介入详情（管理员）")
    public Result<Map<String, Object>> getInterventionDetail(@PathVariable String interventionNo) {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> intervention = interventionService.getInterventionDetailFull(interventionNo);

            if (intervention == null) {
                return Result.error("介入记录不存在");
            }

            return Result.success(intervention);

        } catch (Exception e) {
            log.error("查询介入详情失败 interventionNo={}, adminId={}", interventionNo, adminId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 受理介入申请
     * 管理员确认受理某个介入申请，开始处理
     */
    @PostMapping("/accept")
    @Operation(summary = "受理介入申请")
    public Result<Boolean> acceptIntervention(@RequestBody Map<String, String> request) {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String interventionNo = request.get("interventionNo");

            if (interventionNo == null || interventionNo.trim().isEmpty()) {
                return Result.error("介入编号不能为空");
            }

            boolean success = interventionService.acceptIntervention(interventionNo, adminId);

            return Result.success(success);

        } catch (Exception e) {
            log.error("受理介入申请失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 开始判决
     * 管理员开始进行判决处理
     */
    @PostMapping("/start-judgment")
    @Operation(summary = "开始判决")
    public Result<Boolean> startJudgment(@RequestBody Map<String, String> request) {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String interventionNo = request.get("interventionNo");

            if (interventionNo == null || interventionNo.trim().isEmpty()) {
                return Result.error("介入编号不能为空");
            }

            boolean success = interventionService.startJudgment(interventionNo, adminId);

            return Result.success(success);

        } catch (Exception e) {
            log.error("开始判决失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 做出判决
     * 管理员最终判决结果，系统自动执行
     */
    @PostMapping("/judge")
    @Operation(summary = "做出判决")
    public Result<Boolean> judgeIntervention(@RequestBody Map<String, Object> request) {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String interventionNo = (String) request.get("interventionNo");
            Integer judgmentResult = Integer.valueOf(request.get("judgmentResult").toString());
            String judgmentDesc = (String) request.get("judgmentDesc");

            // 补偿金额（可选）
            BigDecimal compensationAmount = null;
            if (request.get("compensationAmount") != null) {
                compensationAmount = new BigDecimal(request.get("compensationAmount").toString());
            }

            // 校验参数
            if (interventionNo == null || interventionNo.trim().isEmpty()) {
                return Result.error("介入编号不能为空");
            }

            if (judgmentResult == null || (judgmentResult < 1 || judgmentResult > 4)) {
                return Result.error("判决结果无效：1-支持买家(仅退款), 2-支持卖家, 3-各退一步, 4-支持买家(退货退款)");
            }

            if (judgmentDesc == null || judgmentDesc.trim().isEmpty()) {
                return Result.error("判决说明不能为空");
            }

            // 执行判决
            boolean success = interventionService.judgeIntervention(
                interventionNo,
                adminId,
                judgmentResult,
                judgmentDesc,
                compensationAmount
            );

            return Result.success(success);

        } catch (Exception e) {
            log.error("做出判决失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 获取介入统计数据
     * 用于管理后台首页展示
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取介入统计数据")
    public Result<Map<String, Object>> getStatistics() {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            // 查询各状态介入数量
            Map<String, Object> stats = new java.util.HashMap<>();

            // 待受理
            List<OrderIntervention> pending = interventionService.getPendingList(0, 0, Integer.MAX_VALUE);
            stats.put("pendingCount", pending.size());

            // 受理中
            List<OrderIntervention> accepting = interventionService.getPendingList(1, 0, Integer.MAX_VALUE);
            stats.put("acceptingCount", accepting.size());

            // 判决中
            List<OrderIntervention> judging = interventionService.getPendingList(2, 0, Integer.MAX_VALUE);
            stats.put("judgingCount", judging.size());

            // 已判决
            List<OrderIntervention> judged = interventionService.getPendingList(3, 0, Integer.MAX_VALUE);
            stats.put("judgedCount", judged.size());

            // 总计
            stats.put("totalCount", pending.size() + accepting.size() + judging.size() + judged.size());

            return Result.success(stats);

        } catch (Exception e) {
            log.error("获取介入统计数据失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }

    // /**
    //  * 添加备注/留言
    //  * 管理员在处理过程中添加备注
    //  * @deprecated 已被 /reply 接口取代，保留代码供参考
    //  */
    // @PostMapping("/remark")
    // @Operation(summary = "添加备注")
    // public Result<Boolean> addRemark(@RequestBody Map<String, String> request) {
    //     Long adminId = SecurityUserUtil.currentUserIdOrNull();
    //     if (adminId == null) {
    //         return Result.error(401, "未登录");
    //     }
    //
    //     try {
    //         String interventionNo = request.get("interventionNo");
    //         String remark = request.get("remark");
    //
    //         if (interventionNo == null || interventionNo.trim().isEmpty()) {
    //             return Result.error("介入编号不能为空");
    //         }
    //
    //         if (remark == null || remark.trim().isEmpty()) {
    //             return Result.error("备注内容不能为空");
    //         }
    //
    //         // TODO: 实现添加备注功能
    //         // interventionService.addRemark(interventionNo, adminId, remark);
    //
    //         log.info("管理员添加备注 interventionNo={}, adminId={}, remark={}",
    //                 interventionNo, adminId, remark);
    //
    //         return Result.success(true);
    //
    //     } catch (Exception e) {
    //         log.error("添加备注失败 adminId={}", adminId, e);
    //         return Result.error(e.getMessage());
    //     }
    // }

    /**
     * 关闭介入申请
     * 管理员关闭某个介入申请，不做判决
     */
    @PostMapping("/close")
    @Operation(summary = "关闭介入申请")
    public Result<Boolean> closeIntervention(@RequestBody Map<String, String> request) {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            String interventionNo = request.get("interventionNo");
            String reason = request.get("reason");

            if (interventionNo == null || interventionNo.trim().isEmpty()) {
                return Result.error("介入编号不能为空");
            }

            if (reason == null || reason.trim().isEmpty()) {
                return Result.error("关闭原因不能为空");
            }

            boolean success = interventionService.closeIntervention(interventionNo, adminId, reason);

            return Result.success(success);

        } catch (Exception e) {
            log.error("关闭介入申请失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 分页查询介入列表
     * 支持按状态、日期等条件筛选
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询介入列表")
    public Result<Map<String, Object>> getList(
            @RequestParam(required = false) String interventionNo,
            @RequestParam(required = false) String refundNo,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String startDate,
            @RequestParam(required = false) String endDate,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize) {

        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            Map<String, Object> result = interventionService.getInterventionList(
                interventionNo, refundNo, status, startDate, endDate, page, pageSize);
            return Result.success(result);

        } catch (Exception e) {
            log.error("查询介入列表失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }

    /**
     * 管理员回复介入
     * 支持普通回复、要求买家补充、要求卖家补充
     * 接收 multipart/form-data 格式（支持图片文件上传）
     */
    @PostMapping("/reply")
    @Operation(summary = "回复介入")
    public Result<Boolean> replyIntervention(
            @RequestParam String interventionNo,
            @RequestParam(defaultValue = "1") Integer replyType,
            @RequestParam String content,
            @RequestParam(required = false) MultipartFile[] images) {
        Long adminId = SecurityUserUtil.currentUserIdOrNull();
        if (adminId == null) {
            return Result.error(401, "未登录");
        }

        try {
            if (interventionNo == null || interventionNo.trim().isEmpty()) {
                return Result.error("介入编号不能为空");
            }

            if (content == null || content.trim().isEmpty()) {
                return Result.error("回复内容不能为空");
            }

            // 上传图片文件并收集URL
            String imagesJson = null;
            if (images != null && images.length > 0) {
                List<String> imageUrls = new ArrayList<>();
                for (MultipartFile image : images) {
                    if (image != null && !image.isEmpty()) {
                        LocalFileUploadResultDTO uploadResult = localFileUploadService.uploadFile(image, "images/intervention");
                        if (uploadResult != null && uploadResult.getSuccess()) {
                            imageUrls.add(uploadResult.getFileUrl());
                        }
                    }
                }
                if (!imageUrls.isEmpty()) {
                    imagesJson = com.alibaba.fastjson2.JSON.toJSONString(imageUrls);
                }
            }

            boolean success = interventionService.addReply(interventionNo, adminId, replyType, content, imagesJson);
            return Result.success(success);

        } catch (Exception e) {
            log.error("回复介入失败 adminId={}", adminId, e);
            return Result.error(e.getMessage());
        }
    }
}
