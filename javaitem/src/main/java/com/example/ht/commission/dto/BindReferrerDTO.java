package com.example.ht.commission.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 绑定推荐人DTO
 * 
 * @author Sky
 * @since 2025-10-17
 * @update BlackJack 2026-01-12 增加 bindSource 字段
 */
@Data
@Schema(description = "绑定推荐人请求")
public class BindReferrerDTO {

    @Schema(description = "推荐码", required = true)
    @NotBlank(message = "推荐码不能为空")
    private String referralCode;

    /**
     * 绑定来源：1-专属二维码，2-店铺链接，3-商品链接，4-其他延伸链接
     */
    @Schema(description = "绑定来源：1-专属二维码，2-店铺链接，3-商品链接，4-其他延伸链接")
    private Integer bindSource;
}

