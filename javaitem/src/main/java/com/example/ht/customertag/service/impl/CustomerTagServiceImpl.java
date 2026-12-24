package com.example.ht.customertag.service.impl;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.ht.common.Result;
import com.example.ht.customertag.dto.CustomerTagDTO;
import com.example.ht.customertag.dto.CustomerTagVO;
import com.example.ht.customertag.entity.CustomerTag;
import com.example.ht.customertag.entity.CustomerTagMember;
import com.example.ht.customertag.mapper.CustomerTagMapper;
import com.example.ht.customertag.mapper.CustomerTagMemberMapper;
import com.example.ht.customertag.service.CustomerTagService;
import com.example.ht.product.mapper.ProductSourceUserMapper;
import com.example.ht.product.service.ProductEsService;
import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.UserFollowService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 客户标签Service实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CustomerTagServiceImpl extends ServiceImpl<CustomerTagMapper, CustomerTag> implements CustomerTagService {

    private final CustomerTagMapper customerTagMapper;
    private final CustomerTagMemberMapper customerTagMemberMapper;
    private final UserMapper userMapper;
    private final UserFollowService userFollowService;
    private final ProductSourceUserMapper productSourceUserMapper;
    private final com.example.ht.config.ElasticsearchConfig elasticsearchConfig;

    @Autowired(required = false)
    private ProductEsService productEsService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CustomerTagVO createTag(Long userId, CustomerTagDTO tagDTO) {
        // 创建标签
        CustomerTag tag = new CustomerTag();
        tag.setName(tagDTO.getName());
        tag.setDescription(tagDTO.getDescription());
        tag.setUserId(userId);

        customerTagMapper.insert(tag);

        // 添加成员
        if (tagDTO.getCustomerIds() != null && !tagDTO.getCustomerIds().isEmpty()) {
            List<CustomerTagMember> members = tagDTO.getCustomerIds().stream()
                .map(customerId -> {
                    CustomerTagMember member = new CustomerTagMember();
                    member.setTagId(tag.getId());
                    member.setCustomerId(customerId);
                    return member;
                })
                .collect(Collectors.toList());

            members.forEach(customerTagMemberMapper::insert);
        }

        return getTagById(userId, tag.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CustomerTagVO updateTag(Long userId, Long tagId, CustomerTagDTO tagDTO) {
        // 查询标签
        CustomerTag tag = customerTagMapper.selectById(tagId);
        if (tag == null || !tag.getUserId().equals(userId)) {
            throw new RuntimeException("标签不存在或无权限");
        }

        // 更新标签信息
        tag.setName(tagDTO.getName());
        tag.setDescription(tagDTO.getDescription());
        customerTagMapper.updateById(tag);

        // 物理删除旧成员（避免唯一索引uk_tag_customer冲突）
        customerTagMemberMapper.physicalDeleteByTagId(tagId);

        // 添加新成员
        if (tagDTO.getCustomerIds() != null && !tagDTO.getCustomerIds().isEmpty()) {
            List<CustomerTagMember> members = tagDTO.getCustomerIds().stream()
                .map(customerId -> {
                    CustomerTagMember member = new CustomerTagMember();
                    member.setTagId(tagId);
                    member.setCustomerId(customerId);
                    return member;
                })
                .collect(Collectors.toList());

            members.forEach(customerTagMemberMapper::insert);
        }

        return getTagById(userId, tagId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteTag(Long userId, Long tagId) {
        // 查询标签
        CustomerTag tag = customerTagMapper.selectById(tagId);
        if (tag == null || !tag.getUserId().equals(userId)) {
            throw new RuntimeException("标签不存在或无权限");
        }

        // 删除标签
        customerTagMapper.deleteById(tagId);

        // 删除成员
        QueryWrapper<CustomerTagMember> wrapper = new QueryWrapper<>();
        wrapper.eq("tag_id", tagId);
        customerTagMemberMapper.delete(wrapper);

        return true;
    }

    @Override
    public List<CustomerTagVO> listTagsByUserId(Long userId) {
        List<CustomerTag> tags = customerTagMapper.selectByUserId(userId);

        return tags.stream().map(tag -> {
            CustomerTagVO vo = new CustomerTagVO();
            BeanUtils.copyProperties(tag, vo);

            // 查询标签成员
            List<Long> customerIds = customerTagMemberMapper.selectCustomerIdsByTagId(tag.getId());
            List<FollowUserDTO> customers = new ArrayList<>();

            for (Long customerId : customerIds) {
                User user = userMapper.selectById(customerId);
                if (user != null) {
                    FollowUserDTO dto = new FollowUserDTO();
                    dto.setId(user.getId());
                    dto.setUsername(user.getUsername());
                    dto.setNickname(user.getNickname());
                    dto.setAvatarName(user.getAvatarName());
                    customers.add(dto);
                }
            }

            vo.setChildren(customers);
            return vo;
        }).collect(Collectors.toList());
    }

    @Override
    public CustomerTagVO getTagById(Long userId, Long tagId) {
        CustomerTag tag = customerTagMapper.selectById(tagId);
        if (tag == null || !tag.getUserId().equals(userId)) {
            throw new RuntimeException("标签不存在或无权限");
        }

        CustomerTagVO vo = new CustomerTagVO();
        BeanUtils.copyProperties(tag, vo);

        // 查询标签成员
        List<Long> customerIds = customerTagMemberMapper.selectCustomerIdsByTagId(tagId);
        List<FollowUserDTO> customers = new ArrayList<>();

        for (Long customerId : customerIds) {
            User user = userMapper.selectById(customerId);
            if (user != null) {
                FollowUserDTO dto = new FollowUserDTO();
                dto.setId(user.getId());
                dto.setUsername(user.getUsername());
                dto.setNickname(user.getNickname());
                dto.setAvatarName(user.getAvatarName());
                customers.add(dto);
            }
        }

        vo.setChildren(customers);
        return vo;
    }

    @Override
    public Result<?> getAvailableCustomers(Long userId, int page, int size, String searchWords) {
        // 调用UserFollowService获取粉丝列表
        int offset = (page - 1) * size;
        List<FollowUserDTO> followerUsers = userFollowService.getFollowerUsersWithOnlineStatus(userId, offset, size, searchWords);
        Integer totalCount = userFollowService.getFollowerCount(userId);

        // 构建响应
        FollowListResponse response = new FollowListResponse();
        response.setList(followerUsers);
        response.setTotal(totalCount);
        response.setPage(page);
        response.setSize(size);
        response.setTotalPages((int) Math.ceil((double) totalCount / size));

        return Result.success(response);
    }

    @Override
    public Long getSupplierCount(Long userId) {
        try {
            List<Long> supplierIds = getSupplierIds(userId);
            return (long) supplierIds.size();
        } catch (Exception e) {
            log.error("获取供应商列表数量失败: userId={}", userId, e);
            return 0L;
        }
    }

    @Override
    public Result<?> getSuppliers(Long userId, int page, int size, String searchWords) {
        try {
            // 1. 优先从 ES 查询供应商ID，如果失败则降级到数据库查询
            List<Long> supplierIds = getSupplierIds(userId);

            if (supplierIds.isEmpty()) {
                FollowListResponse response = new FollowListResponse();
                response.setList(new ArrayList<>());
                response.setTotal(0);
                response.setPage(page);
                response.setSize(size);
                response.setTotalPages(0);
                return Result.success(response);
            }

            // 2. 根据ID批量查询用户信息
            List<User> suppliers = userMapper.selectBatchIds(supplierIds);

            // 3. 根据搜索关键词过滤
            if (StringUtils.hasText(searchWords)) {
                String keyword = searchWords.toLowerCase();
                suppliers = suppliers.stream()
                    .filter(user ->
                        (user.getNickname() != null && user.getNickname().toLowerCase().contains(keyword)) ||
                        (user.getUsername() != null && user.getUsername().toLowerCase().contains(keyword))
                    )
                    .collect(Collectors.toList());
            }

            // 4. 分页处理
            int total = suppliers.size();
            int offset = (page - 1) * size;
            int end = Math.min(offset + size, total);

            List<FollowUserDTO> supplierList = new ArrayList<>();
            if (offset < total) {
                List<User> pagedSuppliers = suppliers.subList(offset, end);

                for (User user : pagedSuppliers) {
                    FollowUserDTO dto = new FollowUserDTO();
                    dto.setId(user.getId());
                    dto.setUsername(user.getUsername());
                    dto.setNickname(user.getNickname());
                    dto.setAvatarName(user.getAvatarName());
                    supplierList.add(dto);
                }
            }

            // 5. 构建响应
            FollowListResponse response = new FollowListResponse();
            response.setList(supplierList);
            response.setTotal(total);
            response.setPage(page);
            response.setSize(size);
            response.setTotalPages((int) Math.ceil((double) total / size));

            return Result.success(response);

        } catch (Exception e) {
            log.error("获取供应商列表失败", e);
            return Result.error(500, "获取供应商列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取当前用户的供应商ID列表（优先ES查询，失败降级数据库查询）
     */
    private List<Long> getSupplierIds(Long userId) {
        return getSupplierIdsFromDatabase(userId);
//        // 优先从 ES 查询供应商ID；仅当 ES 查询异常且开启"降级MySQL查询"开关时，才降级到数据库查询
//        try {
//            if (productEsService == null) {
//                throw new IllegalStateException("productEsService 未注入");
//            }
//            List<Long> supplierIds = productEsService.getSupplierIdsByUserId(userId);
//            log.info("从 ES 查询供应商ID成功: userId={}, count={}", userId, supplierIds.size());
//            return supplierIds;
//        } catch (Exception e) {
//            log.warn("从 ES 查询供应商ID失败: userId={}", userId, e);
//            if (elasticsearchConfig.isMysqlFallbackEnabled()) {
//                return getSupplierIdsFromDatabase(userId);
//            }
//            // 降级开关关闭：不理会降级查询，向上抛出异常
//            throw new RuntimeException("从 ES 查询供应商ID失败，且降级MySQL查询开关未开启", e);
//        }
    }

    /**
     * 从数据库查询供应商ID列表（降级方案，来源：sys_product_source_user 映射表）
     */
    private List<Long> getSupplierIdsFromDatabase(Long userId) {
        try {
            List<Long> supplierIds = productSourceUserMapper.selectSupplierIdsByUserId(userId);
            log.info("从数据库查询供应商ID成功: userId={}, count={}", userId, supplierIds.size());
            return supplierIds;
        } catch (Exception e) {
            log.error("从数据库查询供应商ID失败: userId={}", userId, e);
            return new ArrayList<>();
        }
    }

    // 内部响应类
    @lombok.Data
    public static class FollowListResponse {
        private List<FollowUserDTO> list;
        private Integer total;
        private Integer page;
        private Integer size;
        private Integer totalPages;
    }
}

