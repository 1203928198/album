package com.example.ht.user.dto;

import lombok.Data;

import java.util.List;

/**
 * 单个价格项的店铺级配置
 */
@Data
public class PriceItemSettingDTO {

    /**
     * 是否启用：未启用时发布/编辑页不展示该价格项
     */
    private Boolean enabled;

    /**
     * 可见性：拿货价 1-私密 2-隐藏；其余 1-公开 2-私密 3-部分可见 4-不给谁看 5-隐藏
     */
    private Integer type;

    /**
     * 部分可见/不给谁看 选中的粉丝标签ID
     */
    private List<Long> users;

    /**
     * 拿货价专用：转发时自动填充货价
     */
    private Boolean autoFill;
}
