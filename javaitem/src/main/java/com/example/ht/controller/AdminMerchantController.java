package com.example.ht.controller;

import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.AdminMerchantDTO;
import com.example.ht.dto.AdminMerchantProfileUpdateDTO;
import com.example.ht.dto.AdminMerchantQueryDTO;
import com.example.ht.dto.AdminMerchantUpdateDTO;
import com.example.ht.dto.LocalFileUploadResultDTO;
import com.example.ht.exception.BusinessException;
import com.example.ht.service.AdminMerchantService;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 管理后台商家管理Controller
 * 
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/merchant")
@Tag(name = "管理后台-商家管理", description = "管理后台商家管理相关接口")
@Slf4j
public class AdminMerchantController {

    @Autowired
    private AdminMerchantService adminMerchantService;

    @Autowired
    private AdminPermissionUtil adminPermissionUtil;

    @Autowired
    private LocalFileUploadService localFileUploadService;

    /** 商家/店铺头像默认存储子目录（相对 file.upload.path） */
    private static final String DEFAULT_AVATAR_PATH = "merchant/avatar";

    private static final SimpleDateFormat TIME_FORMATTER = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");

    /**
     * 分页查询商家列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询商家列表", description = "管理员查询商家列表，支持关键词搜索和多条件筛选")
    public Result<PageResult<AdminMerchantDTO>> getMerchantList(AdminMerchantQueryDTO queryDTO) {
        adminPermissionUtil.checkAdminPermission("商家列表查询", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台查询商家列表: {}", queryDTO);
        
        PageResult<AdminMerchantDTO> result = adminMerchantService.getMerchantList(queryDTO);
        
        return Result.success(result);
    }

    /**
     * 查询商家详情
     */
    @GetMapping("/{merchantId}")
    @Operation(summary = "查询商家详情", description = "根据商家ID查询商家详细信息")
    public Result<AdminMerchantDTO> getMerchantDetail(
            @Parameter(description = "商家ID") @PathVariable Long merchantId) {
        adminPermissionUtil.checkAdminPermission("商家详情查询", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台查询商家详情: merchantId={}", merchantId);
        
        AdminMerchantDTO result = adminMerchantService.getMerchantDetail(merchantId);
        
        return Result.success(result);
    }

    /**
     * 审核商家进件
     */
    @PutMapping("/review")
    @Operation(summary = "审核商家进件", description = "管理员审核商家进件申请（通过/拒绝）")
    public Result<Boolean> reviewMerchant(@Validated @RequestBody AdminMerchantUpdateDTO updateDTO) {
        adminPermissionUtil.checkAdminPermission("商家审核管理", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台审核商家进件: {}", updateDTO);
        
        boolean success = adminMerchantService.reviewMerchant(updateDTO);
        
        return Result.success(success);
    }

    /**
     * 获取商家统计信息
     */
    @GetMapping("/statistics")
    @Operation(summary = "获取商家统计信息", description = "获取商家总数、各状态商家数、审核通过率等统计信息")
    public Result<Map<String, Object>> getMerchantStatistics() {
        adminPermissionUtil.checkAdminPermission("商家统计查询", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台查询商家统计信息");
        
        Map<String, Object> result = adminMerchantService.getMerchantStatistics();
        
        return Result.success(result);
    }

    /**
     * 获取商家状态统计
     */
    @GetMapping("/status-statistics")
    @Operation(summary = "获取商家状态统计", description = "获取各状态商家数量统计")
    public Result<Map<String, Object>> getMerchantStatusStatistics() {
        adminPermissionUtil.checkAdminPermission("商家状态统计", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台查询商家状态统计");
        
        Map<String, Object> result = adminMerchantService.getMerchantStatusStatistics();
        
        return Result.success(result);
    }

    /**
     * 获取商家进件趋势
     */
    @GetMapping("/trend")
    @Operation(summary = "获取商家进件趋势", description = "获取指定天数内的商家进件趋势数据")
    public Result<Map<String, Object>> getMerchantOnboardTrend(
            @Parameter(description = "天数，默认7天") @RequestParam(defaultValue = "7") int days) {
        adminPermissionUtil.checkAdminPermission("商家趋势分析", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台查询商家进件趋势: days={}", days);
        
        if (days < 1 || days > 90) {
            return Result.error("天数范围应在1-90之间");
        }
        
        Map<String, Object> result = adminMerchantService.getMerchantOnboardTrend(days);
        
        return Result.success(result);
    }

    /**
     * 编辑商家资料（管理后台「编辑」与「启用/禁用」两个对话框的统一落库口）
     *
     * <p>管理端调用：<code>PUT /admin/merchant/{id}</code>，见 admin-panel
     * <code>src/api/index.js</code> 的 updateCommonUser；调用点 views/user/merchant/index.vue:474（状态变更）
     * 与 :513（编辑资料）。路径变量 merchantId 与 GET /admin/merchant/list 返回的 id 同源
     * （merchant_onboard.id，见 AdminMerchantDTO.java:14-17）。</p>
     */
    @PutMapping("/{merchantId}")
    @Operation(summary = "编辑商家资料", description = "更新商家资料：手机号/邮箱/头像/昵称/状态（sys_user）、店铺名称/头像（shop_info）、地址（merchant_onboard）")
    public Result<Boolean> updateMerchantProfile(
            @Parameter(description = "商家ID（merchant_onboard.id）") @PathVariable Long merchantId,
            @RequestBody(required = false) AdminMerchantProfileUpdateDTO updateDTO) {
        adminPermissionUtil.checkAdminPermission("商家资料编辑", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台编辑商家资料: merchantId={}, dto={}", merchantId, updateDTO);

        boolean success = adminMerchantService.updateMerchantProfile(merchantId, updateDTO);

        return Result.success(success);
    }

    /**
     * 删除商家（逻辑删除）
     *
     * <p>管理端调用：<code>DELETE /admin/merchant/{id}</code>（views/user/merchant/index.vue:438
     * 通过 deleteCommonUser([row.id]) 传入）。不物理删表：绑定用户按
     * AdminUserServiceImpl#deleteUser 同口径逻辑删除（sys_user.deleted=1 并清空
     * openid/unionid/phone/email），进件记录标记 status=deleted。</p>
     */
    @DeleteMapping("/{merchantId}")
    @Operation(summary = "删除商家", description = "逻辑删除商家：用户置 deleted=1 并清空唯一标识，进件记录标记 status=deleted")
    public Result<Boolean> deleteMerchant(
            @Parameter(description = "商家ID（merchant_onboard.id）") @PathVariable Long merchantId) {
        adminPermissionUtil.checkAdminPermission("商家删除管理", PermissionService.PERM_MERCHANT_MANAGE);
        log.info("管理后台删除商家: merchantId={}", merchantId);

        boolean success = adminMerchantService.deleteMerchant(merchantId);

        return Result.success(success);
    }

    /**
     * 上传商家头像 / 店铺头像（管理端 multipart 上传）
     *
     * <p>为什么不能直接用 C 端 <code>POST /local-file/upload</code>：该端点用 token 反查 C 端 User
     * （LocalFileUploadController.java:93-102，查不到即 USER_NOT_FOUND），管理端 token 不保证命中，
     * 且其响应字段是 fileUrl/filePath，与管理端读取的 avatar/url 不一致（见修复报告）。</p>
     *
     * <p>multipart 部件名兼容两种调用：商家头像用 <code>avatar</code>
     * （views/user/merchant/index.vue:354）、店铺头像用 <code>file</code>（:375）。</p>
     *
     * <p>可选参数 merchantId：传入时立即把头像落库到 sys_user.avatar_url；不传时仅落盘并返回 URL，
     * 由随后的 PUT /admin/merchant/{merchantId}（body.avatar）完成落库。</p>
     */
    @PostMapping("/avatar")
    @Operation(summary = "上传商家头像", description = "上传商家/店铺头像文件，返回 url/avatar 等字段；可选 merchantId 立即落库")
    public Result<Map<String, Object>> uploadMerchantAvatar(
            @Parameter(description = "头像文件（部件名 file）")
            @RequestParam(value = "file", required = false) MultipartFile file,
            @Parameter(description = "头像文件（部件名 avatar，兼容商家头像调用）")
            @RequestParam(value = "avatar", required = false) MultipartFile avatar,
            @Parameter(description = "商家ID（可选，传入则立即写 sys_user.avatar_url）")
            @RequestParam(value = "merchantId", required = false) Long merchantId,
            @Parameter(description = "存储子目录（可选，默认 merchant/avatar）")
            @RequestParam(value = "path", required = false) String path,
            @Parameter(description = "来源类型（可选，透传给文件服务）")
            @RequestParam(value = "sourceType", required = false) Integer sourceType) {
        adminPermissionUtil.checkAdminPermission("商家头像上传", PermissionService.PERM_MERCHANT_MANAGE);

        MultipartFile target = (file != null && !file.isEmpty()) ? file : avatar;
        if (target == null || target.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_NOT_PROVIDED.code(), "请选择要上传的头像文件");
        }

        LocalFileUploadResultDTO uploadResult;
        try {
            uploadResult = localFileUploadService.uploadFile(target,
                    StringUtils.hasText(path) ? path : DEFAULT_AVATAR_PATH);
        } catch (Exception e) {
            log.error("商家头像上传失败: merchantId={}", merchantId, e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED.code(), "头像上传失败：" + e.getMessage());
        }

        if (uploadResult == null || uploadResult.getSuccess() == null || !uploadResult.getSuccess()) {
            String msg = uploadResult == null ? null : uploadResult.getErrorMessage();
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED.code(),
                    StringUtils.hasText(msg) ? msg : "头像上传失败");
        }

        String fileUrl = uploadResult.getFileUrl();

        // 可选：直接把头像写库（sys_user.avatar_url），复用商家资料编辑链路
        boolean persisted = false;
        if (merchantId != null) {
            AdminMerchantProfileUpdateDTO updateDTO = new AdminMerchantProfileUpdateDTO();
            updateDTO.setAvatar(fileUrl);
            persisted = adminMerchantService.updateMerchantProfile(merchantId, updateDTO);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        // url 为主口径（views/user/merchant/index.vue:383 读 res.data.data.url）
        data.put("url", fileUrl);
        // avatar 为兼容口径（views/user/merchant/index.vue:357 读 res.data.avatar，由 src/api/index.js 归一化补齐）
        data.put("avatar", fileUrl);
        data.put("fileUrl", fileUrl);
        data.put("path", uploadResult.getFilePath());
        data.put("name", uploadResult.getStoredFileName() != null
                ? uploadResult.getStoredFileName() : uploadResult.getOriginalFileName());
        data.put("size", uploadResult.getFileSize());
        data.put("type", uploadResult.getFileType());
        data.put("updateTime", TIME_FORMATTER.format(new Date()));
        if (merchantId != null) {
            data.put("merchantId", merchantId);
            data.put("avatarPersisted", persisted);
        }

        log.info("商家头像上传成功: merchantId={}, url={}, 立即落库={}", merchantId, fileUrl, persisted);
        return Result.success(data);
    }
}
