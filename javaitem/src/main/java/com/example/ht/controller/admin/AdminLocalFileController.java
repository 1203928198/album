package com.example.ht.controller.admin;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.dto.LocalFileItemDTO;
import com.example.ht.security.PermissionService;
import com.example.ht.service.LocalFileUploadService;
import com.example.ht.util.AdminPermissionUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理后台-文件管理Controller
 *
 * <p>背景：管理端「文件管理」页（admin-panel <code>src/views/file/index.vue</code>）原按
 * <code>GET /api/localStorage?page=&amp;size=</code> 读取分页数据（读取 <code>res.data.content/totalElements</code>），
 * 该端点在 <code>_backend_routes.txt</code> 中不存在；后端实际只有
 * <code>GET /local-file/list?directoryPath=</code>（LocalFileUploadController.java:501-510），
 * 它返回 <code>List&lt;String&gt;</code>（文件名数组）、必填目录、无分页也无 id/type/size/updateTime，
 * 无法承载表格列。因此新增本端点：<b>分页 + 元数据 + 稳定 id</b>。</p>
 *
 * <p>删除与上传沿用既有能力，不新增重复端点：
 * 删除 <code>DELETE /local-file/delete?filePath=</code>（返回项带 path 字段，可直接回传），
 * 上传（管理端 token）<code>POST /local-file/upload/dtot</code>。</p>
 *
 * @author ht
 * @since 2024-01-01
 */
@RestController
@RequestMapping("/admin/local-file")
@Tag(name = "管理后台-文件管理", description = "管理后台本地文件分页查询")
@Slf4j
public class AdminLocalFileController {

    @Autowired
    private LocalFileUploadService localFileUploadService;

    @Autowired
    private AdminPermissionUtil adminPermissionUtil;

    /**
     * 分页查询本地文件
     *
     * <p>契约（与 admin-panel <code>src/api/index.js</code> 的 getLocalStorage/searchFile 对齐）：
     * <pre>
     * GET /admin/local-file/page?page=1&amp;size=10&amp;directoryPath=&amp;keyword=
     * → Result&lt;PageResult&lt;LocalFileItemDTO&gt;&gt;，业务数据在 data.items / data.total
     *   item: {id, name, path, url, type, size, updateTime}
     * </pre>
     * </p>
     *
     * @param page          页码（默认1）
     * @param size          每页条数（默认10，服务内钳制到 1-200）
     * @param directoryPath 限定目录（可选，绝对路径或相对上传根目录；越界返回400）
     * @param keyword       关键字（可选，匹配文件名或完整路径）
     */
    @GetMapping("/page")
    @Operation(summary = "分页查询本地文件", description = "分页列出本地上传目录下的文件（含大小/类型/更新时间/可删除路径）")
    public Result<PageResult<LocalFileItemDTO>> pageFiles(
            @Parameter(description = "页码，默认1") @RequestParam(value = "page", defaultValue = "1") int page,
            @Parameter(description = "每页条数，默认10") @RequestParam(value = "size", defaultValue = "10") int size,
            @Parameter(description = "限定目录，可选") @RequestParam(value = "directoryPath", required = false) String directoryPath,
            @Parameter(description = "文件名/路径关键字，可选") @RequestParam(value = "keyword", required = false) String keyword) {
        adminPermissionUtil.checkAdminPermission("文件管理列表查询", PermissionService.PERM_SYSTEM_SETTINGS);
        log.info("管理后台分页查询文件: page={}, size={}, directoryPath={}, keyword={}",
                page, size, directoryPath, keyword);

        PageResult<LocalFileItemDTO> result =
                localFileUploadService.pageFiles(page, size, directoryPath, keyword);

        return Result.success(result);
    }
}
