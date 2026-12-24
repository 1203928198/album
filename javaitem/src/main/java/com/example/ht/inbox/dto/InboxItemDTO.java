package com.example.ht.inbox.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import javax.validation.constraints.NotNull;
import java.util.List;

/**
 * 信箱消息DTO
 */
@Data
@Schema(description = "信箱消息信息")
public class InboxItemDTO {
    @Schema(description = "消息ID")
    private Long id;
    
    @Schema(description = "发送用户ID")
    private Long senderId;
    
    @Schema(description = "发送用户昵称")
    private String senderNickname;
    
    @Schema(description = "消息类型：1-系统通知，2-订单消息，3-聊天消息，4-官方公告")
    private Integer itemType;
    
    @Schema(description = "消息类型文本")
    private String itemTypeText;

    @Schema(description = "公告对象：1-买家公告，2-卖家公告（仅官方公告有意义）")
    private Integer audience;
    
    @Schema(description = "消息标题")
    private String title;
    
    @Schema(description = "消息内容")
    private String content;
    
    @Schema(description = "扩展数据")
    private String extraData;
    
    @Schema(description = "关联ID")
    private String relatedId;
    
    @Schema(description = "是否已读：0-未读，1-已读")
    private Integer isRead;
    
    @Schema(description = "优先级：1-普通，2-重要，3-紧急")
    private Integer priority;
    
    @Schema(description = "优先级文本")
    private String priorityText;
    
    @Schema(description = "创建时间")
    private String createTime;
    
    @Schema(description = "阅读时间")
    private String readTime;
    
    @Schema(description = "过期时间")
    private String expireTime;
}

/**
 * 标记已读DTO
 */
@Data
@Schema(description = "标记已读请求")
class MarkReadDTO {
    @NotNull(message = "消息ID列表不能为空")
    @Schema(description = "消息ID列表")
    private List<Long> ids;
}

/**
 * 删除消息DTO
 */
@Data
@Schema(description = "删除消息请求")
class DeleteItemDTO {
    @NotNull(message = "消息ID列表不能为空")
    @Schema(description = "消息ID列表")
    private List<Long> ids;
}

/**
 * 信箱统计DTO
 */
@Data
@Schema(description = "信箱统计信息")
class InboxStatsDTO {
    @Schema(description = "总消息数")
    private Integer totalCount;
    
    @Schema(description = "未读消息数")
    private Integer unreadCount;
    
    @Schema(description = "系统通知未读数")
    private Integer systemUnreadCount;
    
    @Schema(description = "订单消息未读数")
    private Integer orderUnreadCount;
    
    @Schema(description = "聊天消息未读数")
    private Integer chatUnreadCount;
    
    @Schema(description = "官方公告未读数")
    private Integer announcementUnreadCount;
}