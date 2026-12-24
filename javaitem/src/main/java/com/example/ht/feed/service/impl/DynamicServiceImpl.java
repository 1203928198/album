package com.example.ht.feed.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.ht.common.ErrorCode;
import com.example.ht.common.PageResult;
import com.example.ht.exception.BusinessException;
import com.example.ht.feed.dto.DynamicCommentDTO;
import com.example.ht.feed.dto.DynamicPublishDTO;
import com.example.ht.feed.dto.DynamicQueryDTO;
import com.example.ht.feed.dto.UserDynamicDTO;
import com.example.ht.feed.entity.DynamicLike;
import com.example.ht.feed.entity.UserDynamic;
import com.example.ht.feed.mapper.DynamicLikeMapper;
import com.example.ht.feed.mapper.DynamicCommentMapper;
import com.example.ht.feed.mapper.UserDynamicMapper;
import com.example.ht.feed.search.DynamicElasticsearchService;
import com.example.ht.feed.search.DynamicElasticsearchSyncService;
import com.example.ht.feed.service.DynamicService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 动态服务实现
 * 
 * @author ht
 * @since 2025-08-29
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicServiceImpl implements DynamicService {

    private final UserDynamicMapper userDynamicMapper;
    private final DynamicLikeMapper dynamicLikeMapper;
    private final DynamicCommentMapper dynamicCommentMapper;
    private final DynamicElasticsearchService dynamicElasticsearchService;
    private final DynamicElasticsearchSyncService dynamicElasticsearchSyncService;
    private final ObjectMapper objectMapper;
    @org.springframework.beans.factory.annotation.Autowired
    private com.example.ht.product.mapper.ProductMapper productMapper;
    private final com.example.ht.user.service.UserService userService;
    private final com.example.ht.user.util.UserAvatarResolver userAvatarResolver;
    private final com.example.ht.newdata.service.AdminPackageService adminPackageService;
    private final com.example.ht.doc.service.SysDocService sysDocService;
    private final com.example.ht.newdata.mapper.AdminMemberAgentCardMapper adminMemberAgentCardMapper;
    private final com.example.ht.newdata.service.AdminPackageCardService adminPackageCardService;
    private final com.example.ht.util.BadgeUrlResolver badgeUrlResolver;

    private void filterReadableProducts(List<UserDynamicDTO> records, Long viewerId) {
        if (records == null || records.isEmpty()) return;
        List<com.example.ht.product.entity.Product> products = records.stream().filter(row -> row.getProductId() != null)
                .map(row -> { com.example.ht.product.entity.Product product = new com.example.ht.product.entity.Product(); product.setId(row.getProductId()); return product; })
                .collect(java.util.stream.Collectors.toList());
        if (products.isEmpty()) return;
        new com.example.ht.product.service.ProductVisibilityAccess(productMapper).retainReadable(products, viewerId);
        java.util.Set<Long> readable = products.stream().map(com.example.ht.product.entity.Product::getId).collect(java.util.stream.Collectors.toSet());
        records.removeIf(row -> row.getProductId() != null && !readable.contains(row.getProductId()));
    }

    private void requireProductAccess(Long productId, Long userId) {
        if (productId != null && !new com.example.ht.product.service.ProductVisibilityAccess(productMapper).canRead(productMapper.selectById(productId), userId))
            throw new BusinessException(404, "动态不存在或无权查看");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value="userDynamicStats", key="#userId")
    public Long publishDynamic(Long userId, DynamicPublishDTO publishDTO) {
        // 检查发布限制
        if (checkDailyLimit(userId, publishDTO.getDynamicType())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "今日发布数量已达上限");
        }

        // 创建动态实体
        UserDynamic dynamic = new UserDynamic();
        dynamic.setUserId(userId);
        dynamic.setDynamicType(publishDTO.getDynamicType());
        dynamic.setContent(publishDTO.getContent());
        dynamic.setProductId(publishDTO.getProductId());
        dynamic.setLikeCount(0);
        dynamic.setCommentCount(0);
        dynamic.setShareCount(0);

        // 处理图片
        if (!CollectionUtils.isEmpty(publishDTO.getImages())) {
            try {
                dynamic.setImages(objectMapper.writeValueAsString(publishDTO.getImages()));
            } catch (JsonProcessingException e) {
                log.error("图片序列化失败", e);
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "图片处理失败");
            }
        }

        // 保存动态
        userDynamicMapper.insert(dynamic);
        dynamicElasticsearchSyncService.queueUpsert(dynamic.getId());

        log.info("用户{}发布动态成功，动态ID：{}", userId, dynamic.getId());
        return dynamic.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value="userDynamicStats", key="#userId")
    public void deleteDynamic(Long userId, Long dynamicId) {
        UserDynamic dynamic = userDynamicMapper.selectById(dynamicId);
        if (dynamic == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在");
        }

        if (!Objects.equals(dynamic.getUserId(), userId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权限删除此动态");
        }

        userDynamicMapper.deleteById(dynamicId);
        dynamicElasticsearchSyncService.queueDelete(dynamicId);
        log.info("用户{}删除动态成功，动态ID：{}", userId, dynamicId);
    }

    @Override
    public PageResult<UserDynamicDTO> getTimelineDynamic(Long userId, DynamicQueryDTO queryDTO) {
        if (queryDTO != null && Integer.valueOf(0).equals(queryDTO.getTimelineType())
                && dynamicElasticsearchService.isReadEnabled()) {
            int size = queryDTO.getPageSize() == null ? 10 : queryDTO.getPageSize();
            DynamicElasticsearchService.SearchPage searchPage = dynamicElasticsearchService.search(
                    queryDTO.getSortBy(), queryDTO.getSortOrder(), size, queryDTO.getCursor());
            List<UserDynamicDTO> records = new java.util.ArrayList<>(searchPage.getRecords());
            filterReadableProducts(records, userId);
            enrichUserProfiles(records);
            enrichInteractionStates(records, userId);
            enrichVipIconUrls(records);
            enrichAgentIconUrls(records);
            PageResult<UserDynamicDTO> pageResult = PageResult.of(records, searchPage.getNextCursor());
            pageResult.setNextPageToken(searchPage.getNextPageToken());
            pageResult.setPage(1);
            pageResult.setSize(Math.max(1, Math.min(size, dynamicElasticsearchService.maxPageSize())));
            return pageResult;
        }
        Page<UserDynamicDTO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        IPage<UserDynamicDTO> result = userDynamicMapper.selectTimelineDynamicList(
                page, userId, queryDTO.getTimelineType(), queryDTO.getSortBy(), queryDTO.getSortOrder());
        filterReadableProducts(result.getRecords(), userId);
        enrichVipIconUrls(result.getRecords());
        enrichAgentIconUrls(result.getRecords());
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public PageResult<UserDynamicDTO> getFollowingDynamic(Long userId, DynamicQueryDTO queryDTO) {
        Page<UserDynamicDTO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        IPage<UserDynamicDTO> result = userDynamicMapper.selectFollowingDynamicList(page, userId);
        filterReadableProducts(result.getRecords(), userId);
        enrichVipIconUrls(result.getRecords());
        enrichAgentIconUrls(result.getRecords());
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public PageResult<UserDynamicDTO> getHotDynamic(Long userId, DynamicQueryDTO queryDTO) {
        Page<UserDynamicDTO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        IPage<UserDynamicDTO> result = userDynamicMapper.selectHotDynamicList(page, userId);
        filterReadableProducts(result.getRecords(), userId);
        enrichVipIconUrls(result.getRecords());
        enrichAgentIconUrls(result.getRecords());
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public PageResult<UserDynamicDTO> getUserDynamic(Long userId, Long viewerUserId, DynamicQueryDTO queryDTO) {
        Page<UserDynamicDTO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        IPage<UserDynamicDTO> result = userDynamicMapper.selectUserDynamicList(page, userId, viewerUserId);
        filterReadableProducts(result.getRecords(), viewerUserId);
        enrichVipIconUrls(result.getRecords());
        enrichAgentIconUrls(result.getRecords());
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public UserDynamicDTO getDynamicDetail(Long dynamicId, Long userId) {
        UserDynamicDTO dto = userDynamicMapper.selectDynamicDetail(dynamicId, userId);
        if (dto != null) {
            requireProductAccess(dto.getProductId(), userId);
            enrichVipIconUrls(java.util.Collections.singletonList(dto));
            enrichAgentIconUrls(java.util.Collections.singletonList(dto));
        }
        return dto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean likeDynamic(Long userId, Long dynamicId) {
        // 检查动态是否存在
        UserDynamic dynamic = userDynamicMapper.selectById(dynamicId);
        if (dynamic == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在");
        }

        requireProductAccess(dynamic.getProductId(), userId);
        // 检查是否已经点赞
        int likeCount = dynamicLikeMapper.checkUserLiked(dynamicId, userId);
        if (likeCount > 0) {
            log.warn("用户{}已经点赞过动态{}", userId, dynamicId);
            return true; // 已点赞，直接返回成功
        }

        // 插入点赞记录
        DynamicLike like = new DynamicLike();
        like.setDynamicId(dynamicId);
        like.setUserId(userId);
        try {
            dynamicLikeMapper.insert(like);
        } catch (DuplicateKeyException e) {
            // 并发请求可能在检查后已插入唯一记录，按幂等成功处理。
            log.debug("用户{}并发重复点赞动态{}", userId, dynamicId);
            return true;
        }

        // 原子更新，避免高并发点赞出现计数丢失。
        userDynamicMapper.incrementLikeCount(dynamicId);
        dynamicElasticsearchSyncService.queueUpsert(dynamicId);

        log.info("用户{}点赞动态{}成功", userId, dynamicId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean unlikeDynamic(Long userId, Long dynamicId) {
        // 检查动态是否存在
        UserDynamic dynamic = userDynamicMapper.selectById(dynamicId);
        if (dynamic == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "动态不存在");
        }

        // 删除点赞记录
        int deleted = dynamicLikeMapper.deleteByDynamicIdAndUserId(dynamicId, userId);
        if (deleted == 0) {
            log.warn("用户{}未点赞过动态{}", userId, dynamicId);
            return true; // 未点赞，直接返回成功
        }

        // 原子更新，避免高并发取消点赞覆盖其他请求的结果。
        userDynamicMapper.decrementLikeCount(dynamicId);
        dynamicElasticsearchSyncService.queueUpsert(dynamicId);

        log.info("用户{}取消点赞动态{}成功", userId, dynamicId);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long commentDynamic(Long userId, DynamicCommentDTO commentDTO) {
        getDynamicDetail(commentDTO.getDynamicId(), userId);
        // TODO: 实现评论逻辑，需要创建dynamic_comment表的相关操作
        log.info("用户{}评论动态{}", userId, commentDTO.getDynamicId());
        return 1L;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long userId, Long commentId) {
        // TODO: 实现删除评论逻辑
        log.info("用户{}删除评论{}", userId, commentId);
    }

    @Override
    public PageResult<DynamicCommentDTO> getDynamicComments(Long dynamicId, DynamicQueryDTO queryDTO) {
        // TODO: 实现获取评论列表逻辑
        return new PageResult<>(java.util.Collections.emptyList(), 0L, 1L, 10L); // Java 8兼容：使用Collections.emptyList()替代List.of()
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean shareDynamic(Long userId, Long dynamicId, Integer shareType) {
        getDynamicDetail(dynamicId, userId);
        // TODO: 实现分享逻辑
        log.info("用户{}分享动态{}，分享类型：{}", userId, dynamicId, shareType);
        return true;
    }

    @Override
    public Integer countUserDynamic(Long userId, Integer dynamicType) {
        return userDynamicMapper.countTotalDynamicByType(userId, dynamicType);
    }

    @Override
    public boolean checkDailyLimit(Long userId, Integer dynamicType) {
        Integer todayCount = userDynamicMapper.countTodayDynamicByType(userId, dynamicType);
        // 普通用户每日最多发布10条动态
        return todayCount >= 10;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value="userDynamicStats", key="#userId")
    public Long autoPublishDynamic(Long userId, Integer dynamicType, Long contentId, String content) {
        // 创建动态实体
        UserDynamic dynamic = new UserDynamic();
        dynamic.setUserId(userId);
        dynamic.setDynamicType(dynamicType);
        dynamic.setContent(content);
        dynamic.setProductId(contentId);
        dynamic.setLikeCount(0);
        dynamic.setCommentCount(0);
        dynamic.setShareCount(0);

        // 保存动态
        userDynamicMapper.insert(dynamic);
        dynamicElasticsearchSyncService.queueUpsert(dynamic.getId());

        log.info("系统自动发布动态成功，用户：{}，动态ID：{}", userId, dynamic.getId());
        return dynamic.getId();
    }

    @Override
    public PageResult<UserDynamicDTO> getTodayDynamic(Long userId, DynamicQueryDTO queryDTO) {
        Page<UserDynamicDTO> page = new Page<>(queryDTO.getPageNum(), queryDTO.getPageSize());
        IPage<UserDynamicDTO> result = userDynamicMapper.selectTodayDynamicList(page, userId);
        enrichVipIconUrls(result.getRecords());
        enrichAgentIconUrls(result.getRecords());
        return new PageResult<>(result.getRecords(), result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    @Cacheable(value="userDynamicStats", key="#targetUserId")
    public Map<String, Object> getUserStats(Long targetUserId, Long currentUserId) {
        Map<String, Object> stats = new HashMap<>();
        
        // 获取全部动态数量
        Integer totalDynamicCount = userDynamicMapper.countTotalDynamicByType(targetUserId, null);
        stats.put("totalDynamicCount", totalDynamicCount);
        
        // 获取今日动态数量
        Integer todayDynamicCount = userDynamicMapper.countTodayDynamicByType(targetUserId, null);
        stats.put("todayDynamicCount", todayDynamicCount);
        
        // 获取全部商品数量（需要调用商品服务）
        Integer totalProductCount = userDynamicMapper.countTotalProductByUser(targetUserId);
        stats.put("totalProductCount", totalProductCount);
        
        // 获取今日上架商品数量
        Integer todayProductCount = userDynamicMapper.countTodayProductByUser(targetUserId);
        stats.put("todayProductCount", todayProductCount);
        
        return stats;
    }

    /** ES 结果不再 JOIN 用户表；每页只做一次批量用户查询，避免逐条回源。 */
    private void enrichUserProfiles(List<UserDynamicDTO> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        java.util.Set<Long> userIds = records.stream()
                .map(UserDynamicDTO::getUserId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toSet());
        if (userIds.isEmpty()) {
            return;
        }
        try {
            List<com.example.ht.user.entity.User> users = userService.listByIds(userIds);
            Map<Long, com.example.ht.user.entity.User> userMap = new HashMap<>();
            for (com.example.ht.user.entity.User user : users) {
                if (user != null && user.getId() != null) {
                    userMap.put(user.getId(), user);
                }
            }
            Map<Long, String> avatarMap = userAvatarResolver.resolveByUserId(users);
            for (UserDynamicDTO record : records) {
                com.example.ht.user.entity.User user = userMap.get(record.getUserId());
                if (user == null) {
                    continue;
                }
                record.setUserNickname(user.getNickname());
                record.setUserAvatar(avatarMap.get(user.getId()));
                record.setUserIsVip(Integer.valueOf(1).equals(user.getIsVip()));
                record.setUserIsAgent(Integer.valueOf(1).equals(user.getIsAgent()));
            }
        } catch (Exception e) {
            log.warn("批量填充动态用户信息失败", e);
        }
    }

    /** 点赞/评论状态按本页 ID 批量查询，替代每条动态两个相关子查询。 */
    private void enrichInteractionStates(List<UserDynamicDTO> records, Long userId) {
        if (records == null || records.isEmpty() || userId == null) {
            return;
        }
        List<Long> dynamicIds = records.stream()
                .map(UserDynamicDTO::getId)
                .filter(Objects::nonNull)
                .collect(java.util.stream.Collectors.toList());
        if (dynamicIds.isEmpty()) {
            return;
        }
        try {
            java.util.Set<Long> likedIds = new java.util.HashSet<>(
                    dynamicLikeMapper.selectLikedDynamicIds(userId, dynamicIds));
            java.util.Set<Long> commentedIds = new java.util.HashSet<>(
                    dynamicCommentMapper.selectCommentedDynamicIds(userId, dynamicIds));
            for (UserDynamicDTO record : records) {
                record.setIsLiked(likedIds.contains(record.getId()));
                // 当前动态模块没有独立收藏表，历史字段实际表示“评论过”；保持兼容语义。
                record.setIsCollected(commentedIds.contains(record.getId()));
            }
        } catch (Exception e) {
            log.warn("批量填充动态互动状态失败", e);
        }
    }

    /**
     * 批量填充动态列表中VIP用户的套餐图标URL
     */
    private void enrichVipIconUrls(List<UserDynamicDTO> records) {
        if (records == null || records.isEmpty()) return;

        // 收集VIP用户的userId
        java.util.Set<Long> vipUserIds = records.stream()
                .filter(r -> Boolean.TRUE.equals(r.getUserIsVip()) && r.getUserId() != null)
                .map(UserDynamicDTO::getUserId)
                .collect(java.util.stream.Collectors.toSet());
        if (vipUserIds.isEmpty()) return;

        try {
            // 批量查询用户 packageId
            List<com.example.ht.user.entity.User> users = userService.listByIds(vipUserIds);
            // userId -> packageId
            Map<Long, Long> userPackageMap = new HashMap<>();
            java.util.Set<Long> packageIds = new java.util.HashSet<>();
            for (com.example.ht.user.entity.User u : users) {
                if (u.getPackageId() != null) {
                    userPackageMap.put(u.getId(), u.getPackageId());
                    packageIds.add(u.getPackageId());
                }
            }
            if (packageIds.isEmpty()) return;

            // 批量查询套餐 iconDocId
            List<com.example.ht.newdata.entity.AdminPackage> packages = adminPackageService.listByIds(packageIds);
            Map<Long, Long> packageDocMap = new HashMap<>();
            java.util.Set<Long> docIds = new java.util.HashSet<>();
            for (com.example.ht.newdata.entity.AdminPackage ap : packages) {
                if (ap.getIconDocId() != null) {
                    packageDocMap.put(ap.getId().longValue(), ap.getIconDocId());
                    docIds.add(ap.getIconDocId());
                }
            }
            if (docIds.isEmpty()) return;

            // 批量解析文档URL
            Map<Long, String> docUrlMap = sysDocService.resolveAccessUrlByIds(docIds);

            // 设置到每条记录
            for (UserDynamicDTO r : records) {
                if (!Boolean.TRUE.equals(r.getUserIsVip()) || r.getUserId() == null) continue;
                Long pkgId = userPackageMap.get(r.getUserId());
                if (pkgId == null) continue;
                Long docId = packageDocMap.get(pkgId);
                if (docId == null) continue;
                r.setVipIconUrl(docUrlMap.get(docId));
            }
        } catch (Exception e) {
            log.warn("批量解析VIP套餐图标失败", e);
        }
    }

    /**
     * 批量填充动态列表中代理商用户的套餐图标URL
     */
    private void enrichAgentIconUrls(List<UserDynamicDTO> records) {
        if (records == null || records.isEmpty()) return;

        // 收集代理商用户的userId
        java.util.Set<Long> agentUserIds = records.stream()
                .filter(r -> Boolean.TRUE.equals(r.getUserIsAgent()) && r.getUserId() != null)
                .map(UserDynamicDTO::getUserId)
                .collect(java.util.stream.Collectors.toSet());
        if (agentUserIds.isEmpty()) return;

        try {
            // 逐个用户查询代理商套餐图标（代理商用户通常较少）
            Map<Long, String> userAgentIconMap = new HashMap<>();
            for (Long uid : agentUserIds) {
                List<com.example.ht.newdata.entity.AdminMemberAgentCard> agentCards =
                    adminMemberAgentCardMapper.findByMemberId(uid.intValue());
                if (agentCards != null && !agentCards.isEmpty()) {
                    Long agentId = agentCards.get(0).getAgentId();
                    com.example.ht.newdata.entity.AdminPackageCard packageCard =
                        adminPackageCardService.getById(agentId);
                    if (packageCard != null && packageCard.getPackageImage() != null) {
                        userAgentIconMap.put(uid, badgeUrlResolver.resolve(packageCard.getPackageImage()));
                    }
                }
            }

            // 设置到每条记录
            for (UserDynamicDTO r : records) {
                if (!Boolean.TRUE.equals(r.getUserIsAgent()) || r.getUserId() == null) continue;
                String iconUrl = userAgentIconMap.get(r.getUserId());
                if (iconUrl != null) {
                    r.setAgentIconUrl(iconUrl);
                }
            }
        } catch (Exception e) {
            log.warn("批量解析代理商套餐图标失败", e);
        }
    }
}
