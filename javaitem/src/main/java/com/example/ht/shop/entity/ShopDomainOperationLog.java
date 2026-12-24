package com.example.ht.shop.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 店铺自定义域名操作历史（需求11.1-10：解绑域名 + 管理端历史记录）
 */
@Data
@TableName("shop_domain_operation_log")
public class ShopDomainOperationLog {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 店铺ID */
    @TableField("shop_id")
    private Long shopId;

    /** 店主用户ID */
    @TableField("user_id")
    private Long userId;

    /** 操作 BIND=绑定 UNBIND=解绑 CHANGE=更换域名 */
    @TableField("action")
    private String action;

    /** 涉及域名（解绑=原域名） */
    @TableField("domain_name")
    private String domainName;

    /** 操作方 merchant/admin */
    @TableField("operator")
    private String operator;

    @TableField("remark")
    private String remark;

    @TableField(value = "create_time", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    // ==================== 管理端「操作历史」列表展示字段（非数据库字段） ====================
    // 甲方需求「历史列表显示用户昵称/头像」「历史记录显示管理员审核状态、部署状态」。
    // 这三类数据分别在 sys_user / shop_info / shop_domain_deploy_task 里，由
    // ShopDomainOperationLogQueryService 关联查询后回填，**不给本表加列**：
    // 历史行无法回填，加列等于给所有老记录加一堆 NULL。
    // 与 ShopInfo.checkPassed 同样的写法（@TableField(exist = false)），
    // 因此 MyBatis-Plus 的 insert / selectList / LambdaQueryWrapper 完全忽略这些字段，
    // 写入侧（ShopServiceImpl#recordDomainOperation）行为不变。

    /** 用户昵称（sys_user.nickname；昵称为空时回退 username） */
    @TableField(exist = false)
    private String userNickname;

    /** 用户头像可访问 URL（解析顺序：sys_doc 文档URL &gt; avatar_url &gt; avatar_name） */
    @TableField(exist = false)
    private String userAvatar;

    /** 管理员审核状态：PENDING=待审核 / APPROVED=已通过 / REJECTED=未通过；取不到时为 null */
    @TableField(exist = false)
    private String auditStatus;

    /** 审核状态中文：待审核 / 已通过 / 未通过（与「域名审核」Tab 文案完全一致）；取不到时为 null */
    @TableField(exist = false)
    private String auditStatusText;

    /** 审核说明（驳回原因 / 校验结论），取不到时为 null */
    @TableField(exist = false)
    private String auditReason;

    /** 部署状态（归一化）：DEPLOYING=部署中 / SUCCESS=成功 / FAILED=失败 / CANCELLED=已取消 / NOT_DEPLOYED=未部署 */
    @TableField(exist = false)
    private String deployStatus;

    /** 部署状态中文：部署中 / 成功 / 失败 / 已取消 / 未部署 */
    @TableField(exist = false)
    private String deployStatusText;

    // ==================== 甲方第 8 条：http↔https（或换域名）的"旧值 → 新值" ====================
    // 表里没有协议列、也没有 old/new 列，历史行更无法回填，所以同样**不加列**：
    // 写入侧（ShopServiceImpl#recordDomainOperation）把含协议的完整地址写进 remark，
    // 读取侧（ShopDomainOperationLogQueryService）解析 remark 回填下面 4 个非数据库字段。
    // 老记录（白名单外的文案）解析不出时字段留 null，由前端回落显示 domainName。

    /** 变更前地址（含协议，如 http://a.com）；首次绑定/解绑或老记录解析不出时为 null */
    @TableField(exist = false)
    private String oldValue;

    /** 变更后地址（含协议）；解绑时为 null（以 domainName=被解绑地址为准） */
    @TableField(exist = false)
    private String newValue;

    /** 变更类型码：BIND / UNBIND / CHANGE_DOMAIN / CHANGE_PROTOCOL / CHANGE_CERT / UNKNOWN */
    @TableField(exist = false)
    private String changeType;

    /** 变更类型中文：绑定域名 / 解绑域名 / 更换域名 / 协议变更(http↔https) / 证书变更 */
    @TableField(exist = false)
    private String changeTypeText;
}
