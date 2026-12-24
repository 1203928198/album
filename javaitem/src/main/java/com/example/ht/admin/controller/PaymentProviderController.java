package com.example.ht.admin.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.ht.annotation.AdminRequired;
import com.example.ht.common.Result;
import com.example.ht.payment.entity.PaymentChannelConfig;
import com.example.ht.payment.mapper.PaymentChannelConfigMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 支付服务商配置管理控制器
 *
 * @author BlackJack
 * @date 2026-01-13
 */
@Slf4j
@RestController
@RequestMapping("/setting/payment-provider")
@RequiredArgsConstructor
@Tag(name = "支付服务商配置管理", description = "支付服务商配置相关接口")
public class PaymentProviderController {

    private final PaymentChannelConfigMapper channelConfigMapper;

    /**
     * 获取支付服务商列表
     *
     * @return 支付服务商列表
     * @author BlackJack
     * @date 2026-01-13
     */
    @GetMapping("/list")
    @AdminRequired
    @Operation(summary = "获取支付服务商列表")
    public Result<List<PaymentChannelConfig>> list() {
        log.info("获取支付服务商列表");
        List<PaymentChannelConfig> list = channelConfigMapper.selectList(
                new LambdaQueryWrapper<PaymentChannelConfig>()
                        .orderByAsc(PaymentChannelConfig::getSortOrder)
                        .orderByDesc(PaymentChannelConfig::getId)
        );
        return Result.success(list);
    }

    /**
     * 获取支付服务商详情
     *
     * @param id 服务商ID
     * @return 服务商详情
     * @author BlackJack
     * @date 2026-01-13
     */
    @GetMapping("/{id}")
    @AdminRequired
    @Operation(summary = "获取支付服务商详情")
    public Result<PaymentChannelConfig> detail(@PathVariable Long id) {
        log.info("获取支付服务商详情, id={}", id);
        PaymentChannelConfig config = channelConfigMapper.selectById(id);
        if (config == null) {
            return Result.error(404, "支付服务商不存在");
        }
        return Result.success(config);
    }

    /**
     * 添加支付服务商
     *
     * @param config 服务商配置
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-13
     */
    @PostMapping
    @AdminRequired
    @Operation(summary = "添加支付服务商")
    public Result<PaymentChannelConfig> add(@RequestBody PaymentChannelConfig config) {
        log.info("添加支付服务商, channelCode={}", config.getChannelCode());
        
        // 检查渠道编码是否已存在
        PaymentChannelConfig existing = channelConfigMapper.selectByChannelCode(config.getChannelCode());
        if (existing != null) {
            return Result.error(400, "渠道编码 [" + config.getChannelCode() + "] 已存在，请使用其他编码");
        }
        
        config.setCreateTime(LocalDateTime.now());
        config.setUpdateTime(LocalDateTime.now());
        channelConfigMapper.insert(config);
        
        return Result.success(config);
    }

    /**
     * 更新支付服务商
     *
     * @param id 服务商ID
     * @param config 服务商配置
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-13
     */
    @PutMapping("/{id}")
    @AdminRequired
    @Operation(summary = "更新支付服务商")
    public Result<Void> update(@PathVariable Long id, @RequestBody PaymentChannelConfig config) {
        log.info("更新支付服务商, id={}", id);

        PaymentChannelConfig existing = channelConfigMapper.selectById(id);
        if (existing == null) {
            return Result.error(404, "支付服务商不存在");
        }

        // 检查渠道编码是否与其他记录冲突
        if (config.getChannelCode() != null && !config.getChannelCode().equals(existing.getChannelCode())) {
            PaymentChannelConfig duplicate = channelConfigMapper.selectByChannelCode(config.getChannelCode());
            if (duplicate != null) {
                return Result.error(400, "渠道编码 [" + config.getChannelCode() + "] 已存在，请使用其他编码");
            }
        }

        config.setId(id);
        config.setUpdateTime(LocalDateTime.now());
        channelConfigMapper.updateById(config);

        return Result.success();
    }

    /**
     * 删除支付服务商
     *
     * @param id 服务商ID
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-13
     */
    @DeleteMapping("/{id}")
    @AdminRequired
    @Operation(summary = "删除支付服务商")
    public Result<Void> delete(@PathVariable Long id) {
        log.info("删除支付服务商, id={}", id);
        
        PaymentChannelConfig existing = channelConfigMapper.selectById(id);
        if (existing == null) {
            return Result.error(404, "支付服务商不存在");
        }
        
        channelConfigMapper.deleteById(id);
        return Result.success();
    }

    /**
     * 设置默认支付服务商
     *
     * @param id 服务商ID
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-13
     */
    @PostMapping("/{id}/default")
    @AdminRequired
    @Operation(summary = "设置默认支付服务商")
    public Result<Void> setDefault(@PathVariable Long id) {
        log.info("设置默认支付服务商, id={}", id);
        
        PaymentChannelConfig existing = channelConfigMapper.selectById(id);
        if (existing == null) {
            return Result.error(404, "支付服务商不存在");
        }
        
        if (existing.getIsEnabled() != 1) {
            return Result.error(400, "只能将启用状态的服务商设为默认");
        }
        
        // 将所有服务商的sortOrder设为较大值，然后将目标服务商设为最小值（表示默认/优先）
        // 这里简单处理：将目标服务商的sortOrder设为0
        channelConfigMapper.update(null, 
                new LambdaUpdateWrapper<PaymentChannelConfig>()
                        .set(PaymentChannelConfig::getSortOrder, 99)
                        .ne(PaymentChannelConfig::getId, id)
        );
        
        channelConfigMapper.update(null,
                new LambdaUpdateWrapper<PaymentChannelConfig>()
                        .set(PaymentChannelConfig::getSortOrder, 0)
                        .set(PaymentChannelConfig::getUpdateTime, LocalDateTime.now())
                        .eq(PaymentChannelConfig::getId, id)
        );
        
        return Result.success();
    }

    /**
     * 切换支付服务商状态
     *
     * @param id 服务商ID
     * @param status 状态：0-禁用，1-启用
     * @return 操作结果
     * @author BlackJack
     * @date 2026-01-13
     */
    @PutMapping("/{id}/status")
    @AdminRequired
    @Operation(summary = "切换支付服务商状态")
    public Result<Void> toggleStatus(@PathVariable Long id, @RequestParam Integer status) {
        log.info("切换支付服务商状态, id={}, status={}", id, status);
        
        PaymentChannelConfig existing = channelConfigMapper.selectById(id);
        if (existing == null) {
            return Result.error(404, "支付服务商不存在");
        }
        
        channelConfigMapper.update(null,
                new LambdaUpdateWrapper<PaymentChannelConfig>()
                        .set(PaymentChannelConfig::getIsEnabled, status)
                        .set(PaymentChannelConfig::getUpdateTime, LocalDateTime.now())
                        .eq(PaymentChannelConfig::getId, id)
        );
        
        return Result.success();
    }
}
