package com.example.ht.membership.controller;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.write.style.column.LongestMatchColumnWidthStyleStrategy;
import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.membership.dto.CardSecretExportDTO;
import com.example.ht.membership.dto.CardSecretQueryDTO;
import com.example.ht.membership.dto.CardSecretVO;
import com.example.ht.membership.service.CardSecretService;
import com.example.ht.security.PermissionService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 管理端卡密管理控制器
 * 提供卡密查看和导出功能
 *
 * @author BlackJack
 * @date 2026-01-12
 */
@Slf4j
@RestController
@RequestMapping("/admin/cards")
@RequiredArgsConstructor
@Tag(name = "AdminCard", description = "管理端卡密管理")
@Validated
public class AdminCardController {

    private final CardSecretService cardSecretService;

    private final AdminPermissionUtil adminPermissionUtil;

    /**
     * 获取卡密列表（分页）
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param packageId 套餐ID
     * @param agentId 代理商ID
     * @param isActivated 激活状态
     * @param startTime 创建时间开始
     * @param endTime 创建时间结束
     * @param cardAccount 卡号（模糊搜索）
     * @return 卡密分页列表
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping
    @Operation(summary = "获取卡密列表", description = "分页查询卡密列表，支持多条件筛选")
    public Result<PageResult<CardSecretVO>> listCards(
            @Parameter(description = "页码") @RequestParam(defaultValue = "1") Integer page,
            @Parameter(description = "每页数量") @RequestParam(defaultValue = "10") Integer pageSize,
            @Parameter(description = "套餐ID") @RequestParam(required = false) Long packageId,
            @Parameter(description = "代理商ID") @RequestParam(required = false) Long agentId,
            @Parameter(description = "激活状态：0-未激活，1-已激活") @RequestParam(required = false) Integer isActivated,
            @Parameter(description = "创建时间开始") @RequestParam(required = false) 
                @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @Parameter(description = "创建时间结束") @RequestParam(required = false) 
                @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
            @Parameter(description = "卡号（模糊搜索）") @RequestParam(required = false) String cardAccount,
            @Parameter(description = "卡密类型：1-会员卡密，2-代理商卡密") @RequestParam(required = false) Integer cardType
    ) {
        log.info("获取卡密列表，page={}, pageSize={}, packageId={}, agentId={}, isActivated={}, cardType={}",
                page, pageSize, packageId, agentId, isActivated, cardType);

        CardSecretQueryDTO queryDTO = new CardSecretQueryDTO();
        queryDTO.setPage(page);
        queryDTO.setPageSize(pageSize);
        queryDTO.setPackageId(packageId);
        queryDTO.setAgentId(agentId);
        queryDTO.setIsActivated(isActivated);
        queryDTO.setStartTime(startTime);
        queryDTO.setEndTime(endTime);
        queryDTO.setCardAccount(cardAccount);
        queryDTO.setCardType(cardType);
        
        PageResult<CardSecretVO> result = cardSecretService.queryCardSecrets(queryDTO);
        return Result.success(result);
    }

    /**
     * 获取卡密详情
     *
     * @param id 卡密ID
     * @return 卡密详情（包含完整卡号和密码）
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/{id}")
    @Operation(summary = "获取卡密详情", description = "根据ID获取卡密详情，包含完整卡号和密码")
    public Result<CardSecretVO> getCardDetail(
            @Parameter(description = "卡密ID") @PathVariable Long id) {
        log.info("获取卡密详情，id={}", id);
        
        CardSecretVO cardDetail = cardSecretService.getCardSecretDetail(id);
        if (cardDetail == null) {
            return Result.error(404, "卡密不存在");
        }
        
        return Result.success(cardDetail);
    }

    /**
     * 导出卡密Excel
     *
     * @param response HTTP响应
     * @param packageId 套餐ID
     * @param agentId 代理商ID
     * @param isActivated 激活状态
     * @param startTime 创建时间开始
     * @param endTime 创建时间结束
     * @author BlackJack
     * @date 2026-01-12
     */
    @GetMapping("/export")
    @Operation(summary = "导出卡密Excel", description = "按当前筛选条件导出卡密数据")
    public void exportCards(
            HttpServletResponse response,
            @Parameter(description = "套餐ID") @RequestParam(required = false) Long packageId,
            @Parameter(description = "代理商ID") @RequestParam(required = false) Long agentId,
            @Parameter(description = "激活状态：0-未激活，1-已激活") @RequestParam(required = false) Integer isActivated,
            @Parameter(description = "创建时间开始") @RequestParam(required = false) 
                @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
            @Parameter(description = "创建时间结束") @RequestParam(required = false) 
                @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime
    ) throws IOException {
        adminPermissionUtil.checkAdminPermission("卡密导出", PermissionService.PERM_DATA_EXPORT);
        log.info("导出卡密Excel，packageId={}, agentId={}, isActivated={}", packageId, agentId, isActivated);
        
        CardSecretQueryDTO queryDTO = new CardSecretQueryDTO();
        queryDTO.setPackageId(packageId);
        queryDTO.setAgentId(agentId);
        queryDTO.setIsActivated(isActivated);
        queryDTO.setStartTime(startTime);
        queryDTO.setEndTime(endTime);
        
        List<CardSecretExportDTO> exportData = cardSecretService.getExportData(queryDTO);
        
        // 设置响应头
        String fileName = "卡密列表_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")) + ".xlsx";
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + URLEncoder.encode(fileName, "UTF-8"));
        
        // 使用EasyExcel导出
        EasyExcel.write(response.getOutputStream(), CardSecretExportVO.class)
                .registerWriteHandler(new LongestMatchColumnWidthStyleStrategy())
                .sheet("卡密列表")
                .doWrite(convertToExportVO(exportData));
    }

    /**
     * 转换为导出VO
     *
     * @param exportData 导出数据
     * @return 导出VO列表
     * @author BlackJack
     * @date 2026-01-12
     */
    private List<CardSecretExportVO> convertToExportVO(List<CardSecretExportDTO> exportData) {
        return exportData.stream().map(dto -> {
            CardSecretExportVO vo = new CardSecretExportVO();
            vo.setCardAccount(dto.getCardAccount());
            vo.setCardPassword(dto.getCardPassword());
            vo.setPackageName(dto.getPackageName());
            vo.setAgentName(dto.getAgentName());
            vo.setActivatedText(dto.getActivatedText());
            vo.setUserName(dto.getUserName());
            vo.setUsedTime(dto.getUsedTime() != null ? 
                    dto.getUsedTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "");
            vo.setCreateTime(dto.getCreateTime() != null ? 
                    dto.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "");
            return vo;
        }).collect(java.util.stream.Collectors.toList());
    }

    /**
     * 卡密导出VO（用于EasyExcel导出）
     */
    @lombok.Data
    public static class CardSecretExportVO {
        @com.alibaba.excel.annotation.ExcelProperty("卡号")
        private String cardAccount;
        
        @com.alibaba.excel.annotation.ExcelProperty("密码")
        private String cardPassword;
        
        @com.alibaba.excel.annotation.ExcelProperty("套餐名称")
        private String packageName;
        
        @com.alibaba.excel.annotation.ExcelProperty("代理商")
        private String agentName;
        
        @com.alibaba.excel.annotation.ExcelProperty("激活状态")
        private String activatedText;
        
        @com.alibaba.excel.annotation.ExcelProperty("使用者")
        private String userName;
        
        @com.alibaba.excel.annotation.ExcelProperty("使用时间")
        private String usedTime;
        
        @com.alibaba.excel.annotation.ExcelProperty("创建时间")
        private String createTime;
    }
}
