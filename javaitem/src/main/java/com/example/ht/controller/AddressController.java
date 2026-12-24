package com.example.ht.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.ht.common.Result;
import com.example.ht.dto.AddressDTO;
import com.example.ht.entity.UserAddress;
import com.example.ht.mapper.UserAddressMapper;
import com.example.ht.security.SecurityUserUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@RestController
@RequestMapping("/address")
@RequiredArgsConstructor
@Tag(name = "Address", description = "用户收货地址接口")
@Validated
public class AddressController {

    private final UserAddressMapper userAddressMapper;

    @GetMapping("/list")
    @Operation(summary = "地址列表")
    public Result<List<AddressDTO>> list(@RequestParam(required = false) Integer addressType) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");

        LambdaQueryWrapper<UserAddress> wrapper = new LambdaQueryWrapper<UserAddress>()
                .eq(UserAddress::getUserId, userId)
                .eq(UserAddress::getDeleted, 0);
        if (addressType != null) {
            wrapper.eq(UserAddress::getAddressType, addressType);
        }
        wrapper.orderByDesc(UserAddress::getIsDefault).orderByDesc(UserAddress::getUpdateTime);

        List<UserAddress> list = userAddressMapper.selectList(wrapper);
        List<AddressDTO> dtoList = list.stream().map(this::toDTO).collect(Collectors.toList());
        return Result.success(dtoList);
    }

    @PostMapping("/save")
    @Operation(summary = "新增或更新地址")
    public Result<Long> save(@Valid @RequestBody AddressDTO dto) {
        log.info("[地址保存] 接收到的DTO: {}", dto);

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");

        UserAddress ua = new UserAddress();
        ua.setId(dto.getId());
        ua.setUserId(userId);

        // ✅ 强制设置必填字段，确保不为null也不为空字符串
        String name = dto.getName();
        if (name == null || name.trim().isEmpty()) {
            name = "收货人"; // 默认值
        }
        ua.setName(name);

        String phone = dto.getMobile() != null && !dto.getMobile().isEmpty() ? dto.getMobile() : dto.getPhone();
        if (phone == null || phone.trim().isEmpty()) {
            phone = "13800000000"; // 设置一个有效的默认手机号
        }
        ua.setPhone(phone);

        ua.setProvince(dto.getProvince() != null ? dto.getProvince() : "");
        ua.setCity(dto.getCity() != null ? dto.getCity() : "");
        ua.setArea(dto.getArea() != null ? dto.getArea() : "");
        ua.setAddress(dto.getAddress() != null ? dto.getAddress() : "");
        ua.setIsDefault(Boolean.TRUE.equals(dto.getIsDefault()) ? 1 : 0);
        ua.setAddressType(dto.getAddressType() != null ? dto.getAddressType() : 0);

        log.info("[地址保存] 准备插入/更新的实体: name={}, phone={}, province={}, city={}, area={}, address={}, isDefault={}",
                ua.getName(), ua.getPhone(), ua.getProvince(), ua.getCity(), ua.getArea(), ua.getAddress(), ua.getIsDefault());

        if (ua.getId() == null) {
            userAddressMapper.insert(ua);
            log.info("[地址保存] 插入完成，新ID: {}", ua.getId());
        } else {
            userAddressMapper.updateById(ua);
            log.info("[地址保存] 更新完成，ID: {}", ua.getId());
        }
        // 若设为默认，取消同类型的其他默认
        if (ua.getIsDefault() != null && ua.getIsDefault() == 1) {
            UserAddress patch = new UserAddress();
            patch.setIsDefault(0);
            userAddressMapper.update(patch, new LambdaQueryWrapper<UserAddress>()
                    .eq(UserAddress::getUserId, userId)
                    .eq(UserAddress::getAddressType, ua.getAddressType())
                    .ne(UserAddress::getId, ua.getId()));
        }
        return Result.success(ua.getId());
    }

    @PostMapping("/delete")
    @Operation(summary = "删除地址")
    public Result<Boolean> delete(@RequestBody(required = false) java.util.Map<String, Object> params,
                                     @RequestParam(required = false) Long id) {
        log.info("[删除地址] 接收到的请求 - params: {}, query id: {}", params, id);

        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");

        // ✅ 兼容多种参数传递方式：优先从body获取，其次从query参数获取
        Long addressId = null;
        if (params != null && params.get("id") != null) {
            addressId = Long.valueOf(params.get("id").toString());
            log.info("[删除地址] 从body中获取id: {}", addressId);
        } else if (id != null) {
            addressId = id;
            log.info("[删除地址] 从query参数获取id: {}", addressId);
        }

        if (addressId == null) {
            log.warn("[删除地址] 参数为空 - params: {}, query id: {}", params, id);
            return Result.error(400, "地址ID不能为空");
        }

        UserAddress one = userAddressMapper.selectById(addressId);
        if (one == null || !one.getUserId().equals(userId)) {
            log.warn("[删除地址] 地址不存在或不属于当前用户 - addressId: {}, userId: {}", addressId, userId);
            return Result.error(404, "地址不存在");
        }
        userAddressMapper.deleteById(addressId);
        log.info("[删除地址] 成功删除地址ID: {}", addressId);
        return Result.success(true);
    }

    @PostMapping("/get-default")
    @Operation(summary = "获取默认地址")
    public Result<UserAddress> getDefault(@RequestParam(required = false) Integer addressType) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");
        LambdaQueryWrapper<UserAddress> wrapper = new LambdaQueryWrapper<UserAddress>()
                .eq(UserAddress::getUserId, userId)
                .eq(UserAddress::getIsDefault, 1);
        if (addressType != null) {
            wrapper.eq(UserAddress::getAddressType, addressType);
        }
        UserAddress one = userAddressMapper.selectOne(wrapper);
        return Result.success(one);
    }

    @PostMapping("/set-default")
    @Operation(summary = "设为默认地址")
    public Result<Boolean> setDefault(@RequestBody(required = false) java.util.Map<String, Object> params,
                                        @RequestParam(required = false) Long id) {
        Long userId = SecurityUserUtil.currentUserIdOrNull();
        if (userId == null) return Result.error(401, "未登录");

        // ✅ 资深架构方案：兼容多种参数传递方式
        Long addressId = null;

        // 1. 优先从query参数获取
        if (id != null && id > 0) {
            addressId = id;
            log.info("[设置默认地址] 从query参数获取id: {}", id);
        }

        // 2. 从POST body获取（支持id或addressId）
        if (addressId == null && params != null && !params.isEmpty()) {
            log.info("[设置默认地址] 接收到的params: {}", params);

            if (params.get("id") != null) {
                addressId = Long.valueOf(params.get("id").toString());
                log.info("[设置默认地址] 从body中获取id: {}", addressId);
            } else if (params.get("addressId") != null) {
                addressId = Long.valueOf(params.get("addressId").toString());
                log.info("[设置默认地址] 从body中获取addressId: {}", addressId);
            }
        }

        // 3. 参数验证
        if (addressId == null || addressId <= 0) {
            log.warn("[设置默认地址] 地址ID不能为空或无效 - query id: {}, params: {}", id, params);
            return Result.error(400, "地址ID不能为空");
        }

        log.info("[设置默认地址] 用户ID: {}, 地址ID: {}", userId, addressId);

        UserAddress one = userAddressMapper.selectById(addressId);
        if (one == null || !one.getUserId().equals(userId)) {
            log.warn("[设置默认地址] 地址不存在或不属于当前用户 - 用户ID: {}, 地址ID: {}", userId, addressId);
            return Result.error(404, "地址不存在");
        }

        // 取消同类型的其他默认
        UserAddress patch = new UserAddress();
        patch.setIsDefault(0);
        userAddressMapper.update(patch, new LambdaQueryWrapper<UserAddress>()
                .eq(UserAddress::getUserId, userId)
                .eq(UserAddress::getAddressType, one.getAddressType())
                .ne(UserAddress::getId, addressId));

        // 设置该地址为默认
        one.setIsDefault(1);
        userAddressMapper.updateById(one);

        log.info("[设置默认地址] 成功 - 用户ID: {}, 地址ID: {}", userId, addressId);
        return Result.success(true);
    }

    private AddressDTO toDTO(UserAddress e) {
        AddressDTO d = new AddressDTO();
        d.setId(e.getId());
        d.setName(e.getName());
        d.setMobile(e.getPhone());
        d.setPhone(e.getPhone());
        d.setProvince(e.getProvince());
        d.setCity(e.getCity());
        d.setArea(e.getArea());
        d.setAddress(e.getAddress());
        d.setIsDefault(e.getIsDefault() != null && e.getIsDefault() == 1);
        d.setAddressType(e.getAddressType());
        return d;
    }
}

