package com.example.ht.newdata.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.ht.newdata.entity.AdminArticle;
import com.example.ht.common.PageResult;

import java.util.List;

/**
 * 内容表（文章/公告等）Service接口
 */
public interface AdminArticleService extends IService<AdminArticle> {
    
    /**
     * 分页查询文章列表
     * 
     * @param page 页码
     * @param pageSize 每页数量
     * @param title 标题关键词（可选）
     * @param status 发布状态（可选）
     * @param isTop 置顶状态（可选）
     * @return 文章列表
     */
    PageResult<AdminArticle> getArticleList(Integer page, Integer pageSize, String title, Integer status, Integer isTop, Integer audience);
    
    /**
     * 根据状态查询文章列表
     * 
     * @param status 状态
     * @param audience 公告对象（可选，1=买家公告 2=卖家公告；null 表示不过滤）
     * @return 文章列表
     */
    List<AdminArticle> getByStatus(Integer status, Integer audience);
    
    /**
     * 获取置顶文章列表
     * 
     * @param audience 公告对象（可选，1=买家公告 2=卖家公告；null 表示不过滤）
     * @return 置顶文章列表
     */
    List<AdminArticle> getTopArticles(Integer audience);

    /**
     * 【新增 2026-10-21】查询指定受众的「已发布」公告（供 C 端公开接口 /public/announcements 使用）。
     *
     * <p><b>为什么加这个方法</b>：管理端「公告发布」写 {@code admin_article}，小程序「官方通知」原先只读
     * {@code inbox_item}，管理员发布的买家/卖家公告在小程序端不可见。甲方确认按身份过滤后，
     * 需要一个「只读可见公告」的查询入口；直接复用 {@link #getArticleList} 不安全（它允许
     * status 传任意值，C 端一旦误传就能看到草稿），因此单独开一个口径固定的方法。</p>
     *
     * <p><b>固定口径（调用方无法改变）</b>：
     * <ul>
     *   <li>只返回 {@code status = 0}（已发布）的记录，草稿 {@code status = 1} 一律不返回；</li>
     *   <li>只返回 {@code audience = 参数受众} 的记录（1=买家公告，2=卖家公告）；</li>
     *   <li>排序：置顶优先（is_top 1 在前），再按发布时间、更新时间倒序；与列表页排序口径一致。</li>
     * </ul>
     * </p>
     *
     * <p><b>边界与副作用</b>：只读查询，不修改任何数据；分页参数由实现类做下限/上限保护
     * （page≥1、size 1~50），这里不需要调用方额外校验。</p>
     *
     * @param audience 公告对象，必须为 1（买家）或 2（卖家）；其它值返回空分页（不放行全量）
     * @param page     页码，从 1 开始
     * @param pageSize 每页条数
     * @return 分页结果；items 为已发布公告，total 为符合条件的总数
     */
    PageResult<AdminArticle> getPublishedAnnouncements(Integer audience, Integer page, Integer pageSize);
    
    /**
     * 添加文章
     * 
     * @param article 文章
     * @return 是否成功
     */
    boolean addArticle(AdminArticle article);
    
    /**
     * 更新文章
     * 
     * @param article 文章
     * @return 是否成功
     */
    boolean updateArticle(AdminArticle article);
    
    /**
     * 删除文章
     * 
     * @param id 文章ID
     * @return 是否成功
     */
    boolean deleteArticle(Integer id);
    
    /**
     * 设置文章置顶状态
     * 
     * @param id 文章ID
     * @param isTop 是否置顶（1=置顶，0=不置顶）
     * @return 是否成功
     */
    boolean setArticleTop(Integer id, Integer isTop);
}