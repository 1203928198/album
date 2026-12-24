package com.example.ht.newdata.controller;

import com.example.ht.common.Result;
import com.example.ht.common.PageResult;
import com.example.ht.newdata.entity.AdminDomainInfo;
import com.example.ht.newdata.service.AdminDomainInfoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.validation.annotation.Validated;

import java.util.List;

/**
 * 域名信息表Controller
 */
@Slf4j
@RestController
@RequestMapping("/admin/domain")
@RequiredArgsConstructor
@Tag(name = "域名管理")
@Validated
public class AdminDomainInfoController {

    private final AdminDomainInfoService adminDomainInfoService;

    /**
     * 分页查询域名列表
     */
    @GetMapping("/list")
    @Operation(summary = "分页查询域名列表")
    public Result<PageResult<AdminDomainInfo>> getDomainInfoList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status) {
        log.info("分页查询域名列表，页码：{}，每页数量：{}，域名：{}，类型：{}，状态：{}", page, pageSize, domain, type, status);
        PageResult<AdminDomainInfo> result = adminDomainInfoService.getDomainInfoList(page, pageSize, domain, type, status);
        return Result.success(result);
    }

    /**
     * 根据ID查询域名详情
     */
    @GetMapping("/{id}")
    @Operation(summary = "根据ID查询域名详情")
    public Result<AdminDomainInfo> getDomainInfoById(@PathVariable Integer id) {
        log.info("根据ID查询域名详情，ID：{}", id);
        if (id == null) {
            log.warn("ID为空");
            return Result.error("ID不能为空");
        }
        AdminDomainInfo domainInfo = adminDomainInfoService.getById(id);
        if (domainInfo == null) {
            log.warn("域名不存在，ID：{}", id);
            return Result.error("域名不存在");
        }
        return Result.success(domainInfo);
    }

    /**
     * 根据域名查询域名信息
     */
    @GetMapping("/by-domain")
    @Operation(summary = "根据域名查询域名信息")
    public Result<AdminDomainInfo> getByDomain(@RequestParam String domain) {
        log.info("根据域名查询域名信息，域名：{}", domain);
        if (domain == null || domain.isEmpty()) {
            log.warn("域名为空");
            return Result.error("域名为空");
        }
        AdminDomainInfo domainInfo = adminDomainInfoService.getByDomain(domain);
        if (domainInfo == null) {
            log.warn("域名不存在，域名：{}", domain);
            return Result.error("域名不存在");
        }
        return Result.success(domainInfo);
    }

    /**
     * 根据类型查询域名列表
     */
    @GetMapping("/by-type")
    @Operation(summary = "根据类型查询域名列表")
    public Result<List<AdminDomainInfo>> getByType(@RequestParam String type) {
        log.info("根据类型查询域名列表，类型：{}", type);
        if (type == null || type.isEmpty()) {
            log.warn("类型为空");
            return Result.error("类型为空");
        }
        List<AdminDomainInfo> domainList = adminDomainInfoService.getByType(type);
        return Result.success(domainList);
    }

    /**
     * 根据SSL状态查询域名列表
     */
    @GetMapping("/by-ssl-status")
    @Operation(summary = "根据SSL状态查询域名列表")
    public Result<List<AdminDomainInfo>> getBySslStatus(@RequestParam String sslStatus) {
        log.info("根据SSL状态查询域名列表，SSL状态：{}", sslStatus);
        if (sslStatus == null || sslStatus.isEmpty()) {
            log.warn("SSL状态为空");
            return Result.error("SSL状态为空");
        }
        List<AdminDomainInfo> domainList = adminDomainInfoService.getBySslStatus(sslStatus);
        return Result.success(domainList);
    }

    /**
     * 根据状态查询域名列表
     */
    @GetMapping("/by-status")
    @Operation(summary = "根据状态查询域名列表")
    public Result<List<AdminDomainInfo>> getByStatus(@RequestParam String status) {
        log.info("根据状态查询域名列表，状态：{}", status);
        if (status == null || status.isEmpty()) {
            log.warn("状态为空");
            return Result.error("状态为空");
        }
        List<AdminDomainInfo> domainList = adminDomainInfoService.getByStatus(status);
        return Result.success(domainList);
    }

    /**
     * 添加域名信息
     */
    @PostMapping
    @Operation(summary = "添加域名信息")
    public Result<Boolean> addDomainInfo(@RequestBody AdminDomainInfo domainInfo) {
        log.info("添加域名信息，域名：{}", domainInfo.getDomain());
        if (domainInfo.getDomain() == null || domainInfo.getDomain().isEmpty()) {
            log.warn("域名为空");
            return Result.error("域名为空");
        }
        // 重复域名给出可读提示，避免保存后静默失败
        AdminDomainInfo existed = adminDomainInfoService.getByDomain(domainInfo.getDomain());
        if (existed != null) {
            log.warn("域名已存在，无法重复添加：{}", domainInfo.getDomain());
            return Result.error("该域名已存在，请勿重复添加");
        }
        boolean result = adminDomainInfoService.addDomainInfo(domainInfo);
        if (result) {
            return Result.success(true);
        } else {
            return Result.error("添加失败");
        }
    }

    /**
     * 更新域名信息
     */
    @PutMapping
    @Operation(summary = "更新域名信息")
    public Result<Boolean> updateDomainInfo(@RequestBody AdminDomainInfo domainInfo) {
        log.info("更新域名信息，ID：{}", domainInfo.getId());
        if (domainInfo.getId() == null) {
            log.warn("ID为空");
            return Result.error("ID为空");
        }
        // 更换为其它记录已占用的域名时给出可读提示
        if (domainInfo.getDomain() != null && !domainInfo.getDomain().isEmpty()) {
            AdminDomainInfo current = adminDomainInfoService.getById(domainInfo.getId());
            if (current == null) {
                return Result.error("域名不存在");
            }
            if (!domainInfo.getDomain().equals(current.getDomain())) {
                AdminDomainInfo existed = adminDomainInfoService.getByDomain(domainInfo.getDomain());
                if (existed != null && !existed.getId().equals(domainInfo.getId())) {
                    log.warn("域名已被其他记录使用，无法更新：{}", domainInfo.getDomain());
                    return Result.error("该域名已被其他记录使用，请勿重复保存");
                }
            }
        }
        boolean result = adminDomainInfoService.updateDomainInfo(domainInfo);
        if (result) {
            return Result.success(true);
        } else {
            return Result.error("更新失败");
        }
    }

    /**
     * 删除域名信息
     */
    @DeleteMapping("/{id}")
    @Operation(summary = "删除域名信息")
    public Result<Boolean> deleteDomainInfo(@PathVariable Integer id) {
        log.info("删除域名信息，ID：{}", id);
        if (id == null) {
            log.warn("ID为空");
            return Result.error("ID为空");
        }
        boolean result = adminDomainInfoService.deleteDomainInfo(id);
        if (result) {
            return Result.success(true);
        } else {
            return Result.error("删除失败");
        }
    }

    /**
     * 批量删除域名信息
     */
    @DeleteMapping("/batch")
    @Operation(summary = "批量删除域名信息")
    public Result<Boolean> deleteDomainInfoBatch(@RequestBody List<Integer> ids) {
        log.info("批量删除域名信息，ID列表：{}", ids);
        if (ids == null || ids.isEmpty()) {
            log.warn("ID列表为空");
            return Result.error("ID列表为空");
        }
        boolean result = adminDomainInfoService.deleteDomainInfoBatch(ids);
        if (result) {
            return Result.success(true);
        } else {
            return Result.error("批量删除失败");
        }
    }
}