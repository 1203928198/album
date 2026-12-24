package com.example.ht.newdata.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.newdata.entity.AdminArticle;
import com.example.ht.newdata.mapper.AdminArticleMapper;
import com.example.ht.newdata.service.AdminArticleService;
import com.example.ht.common.PageResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 内容表（文章/公告等）Service实现类
 */
@Slf4j
@Service
public class AdminArticleServiceImpl extends ServiceImpl<AdminArticleMapper, AdminArticle> implements AdminArticleService {

    /**
     * 【新增 2026-10-21】公告发布状态常量：0=已发布，1=未发布（与管理端「公告发布」页、
     * admin_article 历史数据口径一致；详见 {@link #getPublishedAnnouncements}）。
     */
    private static final int STATUS_PUBLISHED = 0;

    /** 【新增 2026-10-21】C 端公开公告分页默认条数（前端不传或有误时使用） */
    private static final int DEFAULT_PUBLIC_PAGE_SIZE = 10;

    /** 【新增 2026-10-21】C 端公开公告每页上限，防止匿名请求一次拉全表 */
    private static final int MAX_PUBLIC_PAGE_SIZE = 50;

    @Override
    public PageResult<AdminArticle> getArticleList(Integer page, Integer pageSize, String title, Integer status, Integer isTop, Integer audience) {
        log.info("查询文章列表，页码：{}，每页数量：{}，标题：{}，状态：{}，置顶：{}，公告对象：{}", page, pageSize, title, status, isTop, audience);
        
        LambdaQueryWrapper<AdminArticle> queryWrapper = new LambdaQueryWrapper<>();
        
        // 标题模糊查询（支持标题或内容）
        if (title != null && !title.trim().isEmpty()) {
            queryWrapper.and(wrapper -> wrapper
                .like(AdminArticle::getTitle, title)
                .or()
                .like(AdminArticle::getContent, title)
            );
        }
        
        // 状态筛选
        if (status != null) {
            queryWrapper.eq(AdminArticle::getStatus, status);
        }
        
        // 置顶状态筛选
        if (isTop != null) {
            queryWrapper.eq(AdminArticle::getIsTop, isTop);
        }

        // 公告对象筛选（1=买家公告，2=卖家公告）
        if (audience != null) {
            queryWrapper.eq(AdminArticle::getAudience, audience);
        }
        
        // 排序：置顶的优先（is_top：1=置顶，0=不置顶，故按降序），然后按发布时间/更新时间倒序
        queryWrapper.orderByDesc(AdminArticle::getIsTop)
                    .orderByDesc(AdminArticle::getPublishTime)
                    .orderByDesc(AdminArticle::getUpdateTime);
        
        IPage<AdminArticle> pageResult = this.page(new Page<>(page, pageSize), queryWrapper);
        
        // PageResult 构造器签名为 (items, total, page, size)，此处必须按 page → size 顺序传，
        // 否则返回给前端的 page/size 会互换（历史 bug：page=每页条数、size=当前页码）。
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    public List<AdminArticle> getByStatus(Integer status, Integer audience) {
        log.info("根据状态查询文章列表，状态：{}，公告对象：{}", status, audience);
        return baseMapper.findByStatus(status, audience);
    }

    @Override
    public List<AdminArticle> getTopArticles(Integer audience) {
        log.info("获取置顶文章列表，公告对象：{}", audience);
        return baseMapper.findByIsTop(1, audience);
    }

    /**
     * 【新增 2026-10-21】C 端公开接口专用：查询指定受众的已发布公告。
     *
     * <p><b>原有逻辑</b>：本类此前只有管理端用途的查询（{@link #getArticleList} 允许自由传 status/isTop），
     * 没有任何「只读可见公告」的入口。</p>
     *
     * <p><b>为什么这样改</b>：小程序「信箱 → 官方通知」需要读管理端公告（{@code admin_article}），
     * 但 C 端绝不能看到草稿。这里把可见性条件写死在方法内部（status=0 + audience 匹配），
     * 而不是交给调用方传参，避免以后有人复用时顺手传 status=1 泄漏未发布内容。</p>
     *
     * <p><b>预期行为</b>：
     * <ul>
     *   <li>audience 不是 1/2（null、0、3…）→ 直接返回空分页，不放行全量；</li>
     *   <li>page 小于 1 按 1 处理；pageSize 小于等于 0 按 10 处理，最大 50（防止 C 端拉全表）；</li>
     *   <li>排序与「公告发布」管理端列表一致：置顶优先（is_top 降序），再按发布时间、更新时间倒序。</li>
     * </ul>
     * </p>
     *
     * <p><b>副作用</b>：纯只读，不加锁、不写库；查询走 admin_article 主键/全表小表扫描
     * （该表为公告级数据，量级很小），不需要额外索引。</p>
     *
     * @param audience 公告对象：1=买家公告，2=卖家公告
     * @param page     页码，从 1 开始
     * @param pageSize 每页条数
     * @return 分页结果；参数非法时返回 items 为空、total=0 的分页对象（而不是 null）
     */
    @Override
    public PageResult<AdminArticle> getPublishedAnnouncements(Integer audience, Integer page, Integer pageSize) {
        // 1) 受众白名单：只允许 1/2，其它值视为"没有可看的公告"，绝不退化成"看全部"
        if (audience == null || (audience != 1 && audience != 2)) {
            log.warn("[公开公告] 受众参数非法，返回空分页。audience={}", audience);
            int safePage = (page == null || page < 1) ? 1 : page;
            int safeSize = (pageSize == null || pageSize <= 0) ? DEFAULT_PUBLIC_PAGE_SIZE : Math.min(pageSize, MAX_PUBLIC_PAGE_SIZE);
            return new PageResult<>(java.util.Collections.emptyList(), 0L, safePage, safeSize);
        }

        // 2) 分页参数保护：页码下限 1，每页条数下限 1、上限 50
        int safePage = (page == null || page < 1) ? 1 : page;
        int safeSize = (pageSize == null || pageSize <= 0)
                ? DEFAULT_PUBLIC_PAGE_SIZE
                : Math.min(pageSize, MAX_PUBLIC_PAGE_SIZE);

        // 3) 固定可见性口径：status=0（已发布） + audience 匹配 + 置顶优先
        LambdaQueryWrapper<AdminArticle> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminArticle::getStatus, STATUS_PUBLISHED)
                .eq(AdminArticle::getAudience, audience)
                .orderByDesc(AdminArticle::getIsTop)
                .orderByDesc(AdminArticle::getPublishTime)
                .orderByDesc(AdminArticle::getUpdateTime);

        IPage<AdminArticle> pageResult = this.page(new Page<>(safePage, safeSize), queryWrapper);
        log.info("[公开公告] 查询已发布公告，audience={}, page={}, size={}, total={}",
                audience, safePage, safeSize, pageResult.getTotal());

        // PageResult 构造器签名为 (items, total, page, size)，必须按 page → size 顺序传
        return new PageResult<>(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean addArticle(AdminArticle article) {
        log.info("添加文章，标题：{}", article.getTitle());
        // 公告对象缺省按买家公告处理（1=买家公告，2=卖家公告）
        if (article.getAudience() == null) {
            article.setAudience(1);
        }
        // 状态口径：0=已发布，1=未发布；is_top：1=置顶，0=不置顶（与管理端页面一致）。
        // 发布且置顶时，把同一公告对象下的其它置顶取消，保证每个受众只有一条置顶。
        if (article.getStatus() != null && article.getStatus() == 0 && article.getIsTop() != null && article.getIsTop() == 1) {
            // 语义变更：置顶池按「公告对象」隔离。此处的 audience 已在上面缺省为 1，
            // 因此只会取消同受众（买家/卖家各自）池内的其它置顶，不再跨受众互相顶掉。
            updateTopArticlesToNotTop(null, article.getAudience());
        }
        return this.save(article);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateArticle(AdminArticle article) {
        log.info("更新文章，ID：{}", article.getId());
        // 状态口径：0=已发布，1=未发布；is_top：1=置顶，0=不置顶（与管理端页面一致）。
        // 发布且置顶时，把同一公告对象下的其它置顶取消，保证每个受众只有一条置顶。
        if (article.getStatus() != null && article.getStatus() == 0 && article.getIsTop() != null && article.getIsTop() == 1) {
            // 先按 id 查一次该文章已持久化的 audience（置顶池键）；
            // 若本次入参显式携带了 audience（管理端编辑表单总是携带），以入参为准 ——
            // 那才是本次写入后该文章的归属池，避免「同时改公告对象 + 置顶」时两个池各留一条置顶。
            Integer persistedAudience = null;
            if (article.getId() != null) {
                AdminArticle persisted = this.getById(article.getId());
                if (persisted != null) {
                    persistedAudience = persisted.getAudience();
                }
            }
            Integer audience = article.getAudience() != null ? article.getAudience() : persistedAudience;
            updateTopArticlesToNotTop(article.getId(), audience);
        }
        return this.updateById(article);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteArticle(Integer id) {
        log.info("删除文章，ID：{}", id);
        return this.removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean setArticleTop(Integer id, Integer isTop) {
        log.info("设置文章置顶状态，ID：{}，是否置顶：{}", id, isTop);
        if (isTop == 1) {
            // 如果设置为置顶，需要先取消其他文章的置顶状态
            // 先按 id 查一次该文章的 audience，只取消「同一受众」池内的其它置顶；
            // 查不到该文章时 audience 为 null，退回改动前的全局行为（向后兼容）。
            Integer audience = null;
            AdminArticle persisted = this.getById(id);
            if (persisted != null) {
                audience = persisted.getAudience();
            }
            updateTopArticlesToNotTop(id, audience);
        }
        AdminArticle article = new AdminArticle();
        article.setId(id);
        article.setIsTop(isTop);
        article.setUpdateTime(LocalDateTime.now());
        return this.updateById(article);
    }
    
    /**
     * 将（指定受众的）置顶文章更新为非置顶状态
     *
     * <p><b>语义变更（写路径）</b>：改动前「置顶」是全站唯一的 —— 只要有一条置顶，
     * 其余所有置顶都会被取消；改动后改为「每个公告对象（audience）各一份置顶」，
     * 即买家的置顶池与卖家的置顶池互不影响（admin_article.audience：1=买家公告，2=卖家公告）。</p>
     *
     * <p><b>向后兼容</b>：audience 为 null 时不追加该过滤条件，SQL 与改动前逐字一致
     * （即仍然取消全部置顶），老调用方不会被改变行为。</p>
     *
     * @param excludeId 需要排除的文章ID，为 null 时不排除任何记录
     * @param audience  公告对象（1=买家公告，2=卖家公告）；为 null 表示不按受众过滤
     */
    private void updateTopArticlesToNotTop(Integer excludeId, Integer audience) {
        LambdaQueryWrapper<AdminArticle> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AdminArticle::getIsTop, 1);
        // 仅在传入 excludeId 时才追加排除条件：
        // 直接 ne(id, null) 会生成 “id <> NULL”，在 SQL 里恒为 NULL，会一条都更新不到。
        if (excludeId != null) {
            queryWrapper.ne(AdminArticle::getId, excludeId);
        }
        // 置顶池按受众隔离；audience 为 null 时保持与改动前一致的全局行为
        if (audience != null) {
            queryWrapper.eq(AdminArticle::getAudience, audience);
        }
        
        AdminArticle updateArticle = new AdminArticle();
        updateArticle.setIsTop(0);
        updateArticle.setUpdateTime(LocalDateTime.now());
        
        this.update(updateArticle, queryWrapper);
    }
}