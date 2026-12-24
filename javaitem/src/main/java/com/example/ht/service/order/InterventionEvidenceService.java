package com.example.ht.service.order;

import com.example.ht.entity.InterventionEvidence;
import com.example.ht.entity.OrderIntervention;
import com.example.ht.mapper.InterventionEvidenceMapper;
import com.example.ht.mapper.OrderInterventionMapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 介入补充证据服务
 *
 * @author ysg
 * @date 2026-02-08
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InterventionEvidenceService {

    private final InterventionEvidenceMapper evidenceMapper;
    private final OrderInterventionMapper interventionMapper;

    /**
     * 提交补充证据
     *
     * @param interventionNo 介入编号
     * @param submitterId    提交人ID
     * @param submitterType  提交人类型: 1-买家, 2-卖家, 3-平台客服
     * @param images         证据图片(JSON数组)
     * @param description    证据说明
     * @return 证据ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submitEvidence(String interventionNo, Long submitterId, Integer submitterType,
                               String images, String description) {
        // 1. 查询介入记录
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(interventionNo);
        if (intervention == null) {
            throw new RuntimeException("介入记录不存在");
        }

        // 2. 检查介入状态（只有未判决的介入才能补充证据）
        if (intervention.getStatus() >= 3) {
            throw new RuntimeException("介入已判决，无法补充证据");
        }

        // 3. 校验submitterType有效性（同一用户可切换买家/卖家角色，由前端传入角色）
        if (submitterType == null || (submitterType != 1 && submitterType != 2 && submitterType != 3)) {
            throw new RuntimeException("提交人类型无效");
        }

        // 4. 创建证据记录
        InterventionEvidence evidence = new InterventionEvidence();
        evidence.setInterventionNo(interventionNo);
        evidence.setOrderNo(intervention.getOrderNo());
        evidence.setSubmitterId(submitterId);
        evidence.setSubmitterType(submitterType);
        evidence.setEvidenceType(1); // 默认图片类型
        evidence.setImages(images);
        evidence.setDescription(description);
        evidence.setCreateTime(LocalDateTime.now());

        evidenceMapper.insert(evidence);

        log.info("提交补充证据成功 interventionNo={}, submitterId={}, type={}",
                interventionNo, submitterId, submitterType);

        return evidence.getId();
    }

    /**
     * 获取介入的所有补充证据
     *
     * @param interventionNo 介入编号
     * @return 证据列表
     */
    public List<InterventionEvidence> getEvidenceList(String interventionNo) {
        return evidenceMapper.selectByInterventionNo(interventionNo);
    }

    /**
     * 获取订单的所有补充证据
     *
     * @param orderNo 订单号
     * @return 证据列表
     */
    public List<InterventionEvidence> getEvidenceListByOrderNo(String orderNo) {
        return evidenceMapper.selectByOrderNo(orderNo);
    }

    /**
     * 删除证据（仅限提交人本人或管理员）
     *
     * @param evidenceId  证据ID
     * @param operatorId  操作人ID
     * @param isAdmin     是否管理员
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteEvidence(Long evidenceId, Long operatorId, boolean isAdmin) {
        InterventionEvidence evidence = evidenceMapper.selectById(evidenceId);
        if (evidence == null) {
            throw new RuntimeException("证据不存在");
        }

        // 非管理员只能删除自己提交的证据
        if (!isAdmin && !evidence.getSubmitterId().equals(operatorId)) {
            throw new RuntimeException("无权删除此证据");
        }

        // 检查介入状态
        OrderIntervention intervention = interventionMapper.selectByInterventionNo(evidence.getInterventionNo());
        if (intervention != null && intervention.getStatus() >= 3) {
            throw new RuntimeException("介入已判决，无法删除证据");
        }

        evidenceMapper.deleteById(evidenceId);

        log.info("删除证据 evidenceId={}, operatorId={}, isAdmin={}", evidenceId, operatorId, isAdmin);
    }
}
