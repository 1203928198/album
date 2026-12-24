package com.example.ht.membership.service;

import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.AgentPackageCreateDTO;
import com.example.ht.membership.dto.AgentPackageUpdateDTO;
import com.example.ht.membership.dto.AgentPackageVO;

import java.util.List;

/**
 * 代理商套餐管理服务接口
 * 提供代理商套餐的CRUD操作和卡密配置管理
 *
 * @author BlackJack
 * @date 2026-01-12
 */
public interface AgentPackageService {

    /**
     * 分页查询代理商套餐列表
     *
     * @param page 页码
     * @param pageSize 每页数量
     * @param status 状态（可选）
     * @param keyword 关键词（可选，搜索套餐名称）
     * @return 分页结果
     * @author BlackJack
     * @date 2026-01-12
     */
    PageResult<AgentPackageVO> listAgentPackages(Integer page, Integer pageSize, Integer status, String keyword);

    /**
     * 获取所有启用状态的代理商套餐列表
     *
     * @return 启用状态的代理商套餐列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<AgentPackageVO> listEnabledAgentPackages();

    /**
     * 根据ID获取代理商套餐详情
     *
     * @param id 套餐ID
     * @return 套餐详情
     * @author BlackJack
     * @date 2026-01-12
     */
    AgentPackageVO getAgentPackageById(Long id);

    /**
     * 创建代理商套餐
     *
     * @param dto 创建参数
     * @return 创建后的套餐（包含ID）
     * @author BlackJack
     * @date 2026-01-12
     */
    AgentPackageVO createAgentPackage(AgentPackageCreateDTO dto);

    /**
     * 更新代理商套餐
     *
     * @param id 套餐ID
     * @param dto 更新参数
     * @return 更新后的套餐
     * @author BlackJack
     * @date 2026-01-12
     */
    AgentPackageVO updateAgentPackage(Long id, AgentPackageUpdateDTO dto);

    /**
     * 删除代理商套餐（逻辑删除）
     *
     * @param id 套餐ID
     * @return 是否删除成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean deleteAgentPackage(Long id);

    /**
     * 切换代理商套餐状态
     *
     * @param id 套餐ID
     * @param status 新状态
     * @return 是否切换成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean toggleAgentPackageStatus(Long id, Integer status);

    /**
     * 检查代理商功能是否启用
     *
     * @return 是否启用
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean isAgentEnabled();

    /**
     * 切换代理商功能开关
     *
     * @param enabled 是否启用
     * @return 是否切换成功
     * @author BlackJack
     * @date 2026-01-12
     */
    boolean toggleAgentEnabled(boolean enabled);

    /**
     * 生成代理商卡密
     *
     * @param agentPackageId 代理商套餐ID
     * @param quantity 生成数量
     * @return 实际生成数量
     */
    int generateAgentCards(Long agentPackageId, Integer quantity);
}
