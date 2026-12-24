package com.example.ht.dto;

import lombok.Data;

import javax.validation.Valid;
import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 保存代理商套餐请求DTO
 *
 * @author ht
 * @since 2025-01-01
 */
@Data
public class SaveAgentPackagesDTO {

    /**
     * 代理商套餐列表
     */
    @NotNull(message = "套餐列表不能为空")
    @Valid
    private List<AgentPackageDTO> packages;
}
