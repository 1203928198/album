package com.example.ht.newdata.controller;

import com.example.ht.common.PageResult;
import com.example.ht.common.Result;
import com.example.ht.newdata.entity.AdminArticle;
import com.example.ht.newdata.service.AdminArticleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/admin/article")
@RequiredArgsConstructor
@Tag(name = "AdminArticle", description = "文章/公告管理接口")
@Validated
public class AdminArticleController {

    private final AdminArticleService articleService;

    @GetMapping("/list")
    @Operation(summary = "分页查询文章列表")
    public Result<PageResult<AdminArticle>> getArticleList(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String title,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer isTop,
            @RequestParam(required = false) Integer audience) {
        log.info("查询文章列表，页码：{}，每页数量：{}，标题：{}，状态：{}，置顶：{}，公告对象：{}", page, pageSize, title, status, isTop, audience);
        PageResult<AdminArticle> result = articleService.getArticleList(page, pageSize, title, status, isTop, audience);
        return Result.success(result);
    }

    @GetMapping("/detail/{id}")
    @Operation(summary = "根据ID查询文章详情")
    public Result<AdminArticle> getArticleDetail(@PathVariable @NotNull Integer id) {
        log.info("查询文章详情，ID：{}", id);
        AdminArticle article = articleService.getById(id);
        if (article == null) {
            return Result.error(404, "文章不存在");
        }
        return Result.success(article);
    }

    @GetMapping("/by-status/{status}")
    @Operation(summary = "根据状态查询文章列表")
    public Result<List<AdminArticle>> getByStatus(
            @PathVariable @NotNull Integer status,
            @RequestParam(required = false) Integer audience) {
        log.info("根据状态查询文章列表，状态：{}，公告对象：{}", status, audience);
        List<AdminArticle> list = articleService.getByStatus(status, audience);
        return Result.success(list);
    }

    @GetMapping("/top-articles")
    @Operation(summary = "获取置顶文章列表")
    public Result<List<AdminArticle>> getTopArticles(
            @RequestParam(required = false) Integer audience) {
        log.info("获取置顶文章列表，公告对象：{}", audience);
        List<AdminArticle> list = articleService.getTopArticles(audience);
        return Result.success(list);
    }

    @PostMapping
    @Operation(summary = "添加文章")
    public Result<Boolean> addArticle(@RequestBody AdminArticle article) {
        log.info("添加文章，标题：{}", article.getTitle());
        boolean success = articleService.addArticle(article);
        return success ? Result.success(true) : Result.error(500, "添加失败");
    }

    @PutMapping
    @Operation(summary = "更新文章")
    public Result<Boolean> updateArticle(@RequestBody AdminArticle article) {
        log.info("更新文章，ID：{}", article.getId());
        boolean success = articleService.updateArticle(article);
        return success ? Result.success(true) : Result.error(500, "更新失败");
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除文章")
    public Result<Boolean> deleteArticle(@PathVariable @NotNull Integer id) {
        log.info("删除文章，ID：{}", id);
        boolean success = articleService.deleteArticle(id);
        return success ? Result.success(true) : Result.error(500, "删除失败");
    }

    @PutMapping("/top/{id}")
    @Operation(summary = "设置文章置顶状态")
    public Result<Boolean> setArticleTop(@PathVariable @NotNull Integer id, @RequestParam @NotNull Integer isTop) {
        log.info("设置文章置顶状态，ID：{}，置顶状态：{}", id, isTop);
        boolean success = articleService.setArticleTop(id, isTop);
        return success ? Result.success(true) : Result.error(500, "设置失败");
    }
}