package com.example.ht.membership.service;

import com.example.ht.common.PageResult;
import com.example.ht.membership.dto.CardSecretExportDTO;
import com.example.ht.membership.dto.CardSecretQueryDTO;
import com.example.ht.membership.dto.CardSecretVO;

import java.util.List;

/**
 * 卡密查询服务接口
 * 提供卡密分页查询、详情查询和导出功能
 *
 * @author BlackJack
 * @date 2026-01-12
 */
public interface CardSecretService {
    
    /**
     * 分页查询卡密列表
     * 支持按套餐、代理商、状态、时间筛选
     *
     * @param queryDTO 查询条件
     * @return 卡密分页结果
     * @author BlackJack
     * @date 2026-01-12
     */
    PageResult<CardSecretVO> queryCardSecrets(CardSecretQueryDTO queryDTO);
    
    /**
     * 获取卡密详情
     *
     * @param id 卡密ID
     * @return 卡密详情（包含完整卡号和密码）
     * @author BlackJack
     * @date 2026-01-12
     */
    CardSecretVO getCardSecretDetail(Long id);
    
    /**
     * 获取导出数据列表
     * 按当前筛选条件导出
     *
     * @param queryDTO 查询条件
     * @return 导出数据列表
     * @author BlackJack
     * @date 2026-01-12
     */
    List<CardSecretExportDTO> getExportData(CardSecretQueryDTO queryDTO);
    
    /**
     * 统计符合条件的卡密数量
     *
     * @param queryDTO 查询条件
     * @return 卡密数量
     * @author BlackJack
     * @date 2026-01-12
     */
    long countByCondition(CardSecretQueryDTO queryDTO);
}
