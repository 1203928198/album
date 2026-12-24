package com.example.ht.common;

/**
 * 统一错误码定义（业务语义化）
 */
public enum ErrorCode {
    SUCCESS(200, "OK"),
    
    // 通用错误码
    BAD_REQUEST(400, "参数错误"),
    PARAMS_ERROR(400, "参数错误"),  // 别名，兼容旧代码
    OPERATION_ERROR(500, "操作失败"),  // 兼容旧代码
    NOT_FOUND(404, "资源不存在"),
    CONFLICT(409, "状态冲突"),
    TOO_MANY_REQUESTS(429, "请求过于频繁"),
    ERROR(500, "服务器错误"),
    INVALID_PARAMETER(4001, "参数无效"),
    PAYMENT_CREATE_FAILED(8501, "创建支付订单失败"),
    
    // 提现相关错误码
    WITHDRAW_STATUS_ERROR(8601, "提现记录状态错误"),
    WITHDRAW_UPDATE_FAILED(8602, "更新提现记录失败"),
    
    // 认证相关错误码
    UNAUTHORIZED(401, "未认证"),
    FORBIDDEN(403, "无权限"),
    
    // 详细认证错误码
    TOKEN_MISSING(4011, "Token不能为空"),
    TOKEN_INVALID(4012, "Token无效或已过期"),
    TOKEN_EXPIRED(4013, "Token已过期"),
    TOKEN_BLACKLISTED(4014, "Token已被加入黑名单"),
    TOKEN_MALFORMED(4015, "Token格式错误"),
    
    // 登录相关错误码
    LOGIN_FAILED(4021, "登录失败"),
    WX_LOGIN_CODE_INVALID(4022, "微信登录code无效或已过期"),
    WX_LOGIN_FAILED(4023, "微信登录失败"),
    WX_API_ERROR(4024, "微信接口调用失败"),
    SMS_CODE_ERROR(4025, "验证码错误或已过期"),

    // 权限相关错误码
    ACCESS_DENIED(4031, "访问被拒绝"),
    ADMIN_REQUIRED(4032, "需要管理员权限"),
    INSUFFICIENT_PRIVILEGES(4033, "权限不足"),

    // 频控和限流错误码
    RATE_LIMITED(4291, "请求过于频繁，请稍后再试"),
    IDEMPOTENT_CONFLICT(4092, "重复请求，请勿重复提交"),

    // 用户管理相关错误码
    USER_NOT_FOUND(5001, "用户不存在"),
    USER_ALREADY_EXISTS(5002, "用户已存在"),
    EMAIL_ALREADY_EXISTS(5003, "邮箱已被使用"),
    PHONE_ALREADY_EXISTS(5004, "手机号已被使用"),
    CANNOT_DISABLE_ADMIN(5005, "不能禁用管理员账户"),
    CANNOT_DELETE_ADMIN(5006, "不能删除管理员账户"),
    USER_STATUS_INVALID(5007, "用户状态无效"),
    USER_INFO_VALIDATION_FAILED(5008, "用户信息校验失败"),
    NICKNAME_INVALID(5009, "昵称格式不正确"),
    EMAIL_FORMAT_INVALID(5010, "邮箱格式不正确"),
    PHONE_FORMAT_INVALID(5011, "手机号格式不正确"),
    
    // 商品管理相关错误码
    PRODUCT_NOT_FOUND(6001, "商品不存在"),
    PRODUCT_NOT_BELONG_TO_USER(6002, "无权限操作此商品"),
    PRODUCT_STATUS_INVALID(6003, "商品状态无效"),
    PRODUCT_INCOMPLETE_INFO(6004, "商品信息不完整"),
    PRODUCT_NAME_REQUIRED(6005, "商品名称不能为空"),
    PRODUCT_DESCRIPTION_REQUIRED(6006, "商品描述不能为空"),
    PRODUCT_PRICE_INVALID(6007, "商品价格无效"),
    PRODUCT_INVENTORY_INSUFFICIENT(6008, "商品库存不足"),
    PRODUCT_CATEGORY_INVALID(6009, "商品分类无效"),
    PRODUCT_IMAGE_REQUIRED(6010, "商品图片不能为空"),
    PRODUCT_ALREADY_PUBLISHED(6011, "商品已发布"),
    PRODUCT_ALREADY_UNPUBLISHED(6012, "商品已下架"),
    PRODUCT_DELETE_FAILED(6013, "商品删除失败"),
    PRODUCT_UPDATE_FAILED(6014, "商品更新失败"),
    PRODUCT_BATCH_OPERATION_FAILED(6015, "批量操作失败"),
    
    // 商品分类相关错误码
    CATEGORY_NOT_FOUND(6101, "分类不存在"),
    CATEGORY_HAS_PRODUCTS(6102, "分类下存在商品，无法删除"),
    CATEGORY_NAME_REQUIRED(6103, "分类名称不能为空"),
    
    // 商品审核相关错误码
    PRODUCT_AUDIT_PENDING(6201, "商品审核中"),
    PRODUCT_AUDIT_REJECTED(6202, "商品审核被拒绝"),
    PRODUCT_CONTENT_VIOLATION(6203, "商品内容违规"),
    PRODUCT_AUDIT_REQUIRED(6204, "商品需要审核后才能发布"),
    
    // 文件上传相关错误码
    IMAGE_VIOLATION(400, "图片含有违规内容，无法上传"),
    FILE_UPLOAD_FAILED(7001, "文件上传失败"),
    FILE_NOT_PROVIDED(7002, "未提供上传文件"),
    FILE_EMPTY(7003, "上传文件为空"),
    FILE_SIZE_EXCEEDED(7004, "文件大小超出限制"),
    FILE_TYPE_NOT_ALLOWED(7005, "文件类型不允许"),
    FILE_NAME_INVALID(7006, "文件名无效"),
    FILE_EXTENSION_INVALID(7007, "文件扩展名无效"),
    FILE_MIME_TYPE_INVALID(7008, "文件MIME类型无效"),
    FILE_CONTENT_TYPE_MISMATCH(7009, "文件内容与扩展名不匹配"),
    FILE_SECURITY_CHECK_FAILED(7010, "文件安全检查失败"),
    FILE_VIRUS_DETECTED(7011, "检测到病毒文件"),
    FILE_MALICIOUS_CONTENT(7012, "检测到恶意内容"),
    FILE_PATH_INVALID(7013, "文件路径无效"),
    FILE_STORAGE_FAILED(7014, "文件存储失败"),
    FILE_ACCESS_DENIED(7015, "文件访问被拒绝"),
    FILE_NOT_FOUND(7016, "文件不存在"),
    FILE_DELETE_FAILED(7017, "文件删除失败"),
    FILE_COPY_FAILED(7018, "文件复制失败"),
    FILE_MOVE_FAILED(7019, "文件移动失败"),
    FILE_OPERATION_NOT_ALLOWED(7020, "文件操作不被允许"),
    
    // 文件限流和权限错误码
    FILE_UPLOAD_RATE_LIMITED(7021, "文件上传频率限制"),
    FILE_UPLOAD_QUOTA_EXCEEDED(7022, "文件上传配额已超"),
    FILE_USER_QUOTA_EXCEEDED(7023, "用户文件配额已超"),
    FILE_ROLE_PERMISSION_DENIED(7024, "角色文件权限被拒绝"),
    FILE_PATH_ACCESS_DENIED(7025, "文件路径访问被拒绝"),
    // 云空间余量不足
    STORAGE_QUOTA_EXCEEDED(7030, "云空间余量不足，请清理空间或升级套餐"),

    // 钱包相关错误码
    ACCOUNT_NOT_FOUND(8001, "账户不存在"),
    INSUFFICIENT_BALANCE(8002, "账户余额不足"),
    ACCOUNT_FROZEN(8003, "账户已冻结"),
    FREEZE_FAILED(8004, "冻结资金失败"),
    UNFREEZE_FAILED(8005, "解冻资金失败"),
    BALANCE_UPDATE_FAILED(8006, "余额更新失败"),
    ACCOUNT_CREATE_FAILED(8007, "账户创建失败"),
    ACCOUNT_BALANCE_NEGATIVE(8008, "账户余额不能为负数"),
    ACCOUNT_TYPE_INVALID(8009, "无效的账户类型"),
    AMOUNT_FORMAT_INVALID(8010, "金额格式无效"),
    AMOUNT_TOO_SMALL(8011, "金额过小"),
    AMOUNT_TOO_LARGE(8012, "金额过大"),
    
    // 银行卡相关错误码
    BANK_CARD_NOT_FOUND(8101, "银行卡不存在"),
    BANK_CARD_DISABLED(8102, "银行卡已禁用"),
    BANK_CARD_ALREADY_EXISTS(8103, "银行卡已存在"),
    BANK_CARD_VALIDATION_FAILED(8104, "银行卡验证失败"),
    BANK_CARD_NUMBER_INVALID(8105, "银行卡号格式无效"),
    BANK_CARD_HOLDER_NAME_INVALID(8106, "持卡人姓名无效"),
    BANK_CARD_EXPIRED(8107, "银行卡已过期"),
    BANK_CARD_CANNOT_DELETE_DEFAULT(8108, "不能删除默认银行卡"),
    BANK_CARD_LIMIT_EXCEEDED(8109, "银行卡数量超出限制"),
    
    // 提现相关错误码
    WITHDRAW_NOT_FOUND(8201, "提现记录不存在"),
    WITHDRAW_LIMIT_EXCEEDED(8202, "超出提现限额"),
    WITHDRAW_AMOUNT_INVALID(8203, "提现金额无效"),
    WITHDRAW_APPLY_FAILED(8204, "提现申请失败"),
    WITHDRAW_CANCEL_FAILED(8205, "取消提现失败"),
    WITHDRAW_AUDIT_FAILED(8206, "审核提现失败"),
    WITHDRAW_TRANSFER_FAILED(8207, "提现打款失败"),
    WITHDRAW_CANNOT_CANCEL(8208, "当前状态不允许取消提现"),
    WITHDRAW_CANNOT_AUDIT(8209, "当前状态不允许审核提现"),
    WITHDRAW_CANNOT_TRANSFER(8210, "当前状态不允许打款"),
    WITHDRAW_FEE_CALCULATION_FAILED(8211, "提现手续费计算失败"),
    WITHDRAW_STATUS_INVALID(8212, "提现状态无效"),
    WITHDRAW_DAILY_LIMIT_EXCEEDED(8213, "超出每日提现限额"),
    WITHDRAW_SINGLE_LIMIT_EXCEEDED(8214, "超出单笔提现限额"),
    WITHDRAW_BANK_CARD_REQUIRED(8215, "请选择提现银行卡"),
    
    // 充值相关错误码
    RECHARGE_NOT_FOUND(8301, "充值记录不存在"),
    RECHARGE_AMOUNT_INVALID(8302, "充值金额无效"),
    RECHARGE_APPLY_FAILED(8303, "充值申请失败"),
    RECHARGE_CANCEL_FAILED(8304, "取消充值失败"),
    RECHARGE_STATUS_INVALID(8305, "充值状态无效"),
    RECHARGE_PAYMENT_FAILED(8306, "充值支付失败"),
    RECHARGE_CALLBACK_FAILED(8307, "充值回调处理失败"),
    
    // 交易相关错误码
    TRANSACTION_FAILED(8401, "交易失败"),
    TRANSACTION_NOT_FOUND(8402, "交易记录不存在"),
    TRANSACTION_AMOUNT_INVALID(8403, "交易金额无效"),
    TRANSACTION_DUPLICATE(8404, "重复交易"),
    TRANSACTION_TYPE_INVALID(8405, "交易类型无效"),
    TRANSACTION_BUSINESS_TYPE_INVALID(8406, "业务类型无效"),
    TRANSACTION_CREATE_FAILED(8407, "创建交易记录失败"),
    TRANSACTION_STATUS_INVALID(8408, "交易状态无效"),
    
    // 分账相关错误码
    SPLIT_ACCOUNT_FAILED(8501, "分账失败"),
    SPLIT_ACCOUNT_RATIO_INVALID(8502, "分账比例无效"),
    SPLIT_ACCOUNT_AMOUNT_EXCEEDED(8503, "分账金额超出订单金额"),
    SPLIT_ACCOUNT_MERCHANT_NOT_FOUND(8504, "分账商家不存在"),
    SPLIT_ACCOUNT_STATUS_INVALID(8505, "分账状态无效"),
    
    // 权限相关错误码  
    PERMISSION_DENIED(8601, "权限不足"),
    WALLET_ACCESS_DENIED(8602, "无权限访问此钱包"),
    TRANSACTION_ACCESS_DENIED(8603, "无权限访问此交易记录"),
    WITHDRAW_ACCESS_DENIED(8604, "无权限访问此提现记录"),

    // 聊天相关错误码
    CHAT_MESSAGE_SEND_FAILED(9001, "消息发送失败"),
    CHAT_MESSAGE_CONTENT_INVALID(9002, "消息内容无效"),
    CHAT_MESSAGE_TOO_LONG(9003, "消息内容过长"),
    CHAT_MESSAGE_TYPE_INVALID(9004, "消息类型无效"),
    CHAT_SESSION_NOT_FOUND(9005, "会话不存在"),
    CHAT_MESSAGE_NOT_FOUND(9006, "消息不存在"),
    CHAT_MESSAGE_DUPLICATE(9007, "重复消息"),
    CHAT_MESSAGE_SPAM_DETECTED(9008, "检测到垃圾消息"),
    CHAT_MESSAGE_RATE_LIMITED(9009, "消息发送频率过高"),
    CHAT_HISTORY_FETCH_FAILED(9010, "获取聊天历史失败"),
    CHAT_HISTORY_RATE_LIMITED(9011, "聊天历史拉取频率过高"),
    CHAT_READ_RECEIPT_FAILED(9012, "已读回执处理失败"),
    CHAT_UNREAD_COUNT_FAILED(9013, "未读数获取失败"),
    CHAT_CONNECTION_FAILED(9014, "连接失败"),
    CHAT_HEARTBEAT_FAILED(9015, "心跳失败"),

    // 支付状态机相关错误码
    PAYMENT_STATUS_INVALID(9101, "支付状态无效"),
    PAYMENT_ORDER_NOT_FOUND(9102, "支付订单不存在"),
    PAYMENT_AMOUNT_MISMATCH(9103, "支付金额不匹配"),
    PAYMENT_ALREADY_SUCCESS(9104, "订单已支付成功"),
    PAYMENT_ALREADY_FAILED(9105, "订单已支付失败"),
    PAYMENT_ALREADY_CLOSED(9106, "订单已关闭"),
    PAYMENT_ALREADY_REFUNDED(9107, "订单已退款"),
    PAYMENT_CALLBACK_VERIFY_FAILED(9108, "支付回调验签失败"),
    PAYMENT_CALLBACK_DUPLICATE(9109, "重复的支付回调"),
    PAYMENT_CALLBACK_PROCESS_FAILED(9110, "支付回调处理失败"),
    PAYMENT_CANNOT_REFUND(9111, "当前支付状态不支持退款"),
    
    // 退款相关错误码
    REFUND_AMOUNT_INVALID(9151, "退款金额无效"),
    REFUND_ALREADY_EXISTS(9152, "已存在进行中的退款申请"),
    REFUND_NOT_FOUND(9153, "退款记录不存在"),
    REFUND_STATUS_INVALID(9154, "退款状态无效"),
    REFUND_PROCESSING_FAILED(9155, "退款处理失败"),
    
    // 充值提现状态机相关错误码
    WITHDRAW_STATUS_TRANSITION_INVALID(9201, "提现状态流转无效"),
    WITHDRAW_CANNOT_PROCESS(9202, "当前状态不允许处理提现"),
    WITHDRAW_PROCESSING_FAILED(9203, "提现处理失败"),
    RECHARGE_STATUS_TRANSITION_INVALID(9204, "充值状态流转无效"),
    RECHARGE_CANNOT_PROCESS(9205, "当前状态不允许处理充值"),
    RECHARGE_PROCESSING_FAILED(9206, "充值处理失败"),
    
    // 交易记录查询扩展错误码
    TRANSACTION_QUERY_PARAM_INVALID(9301, "交易查询参数无效"),
    TRANSACTION_TIME_RANGE_INVALID(9302, "交易时间范围无效"),
    TRANSACTION_TYPE_FILTER_INVALID(9303, "交易类型筛选参数无效"),
    TRANSACTION_DATE_FORMAT_INVALID(9304, "交易日期格式无效"),
    
    // 分账清结算相关错误码
    SETTLEMENT_NOT_FOUND(9401, "结算记录不存在"),
    SETTLEMENT_ALREADY_PROCESSED(9402, "结算已处理"),
    SETTLEMENT_AMOUNT_INVALID(9403, "结算金额无效"),
    RECONCILIATION_FAILED(9404, "对账失败"),
    DAILY_SUMMARY_FAILED(9405, "日终汇总失败"),
    SPLIT_ACCOUNT_CONFIG_INVALID(9406, "分账配置无效"),
    
    // 新增测试需要的错误码
    DATABASE_ERROR(8901, "数据库操作失败"),
    OPERATION_TIMEOUT(8902, "操作超时"),
    CONCURRENT_UPDATE_ERROR(8903, "并发更新失败"),
    INSUFFICIENT_STOCK(8904, "库存不足"),
    INSUFFICIENT_PERMISSION(8905, "权限不足"),
    USER_DISABLED(8906, "用户已禁用"),
    IP_RESTRICTED(8907, "IP访问受限"),
    TIME_RESTRICTED(8908, "时间访问受限"),
    RATE_LIMIT_EXCEEDED(8909, "访问频率超限"),
    BUSINESS_PERMISSION_DENIED(8910, "业务权限不足"),
    
    CHAT_RECONNECT_FAILED(9016, "重连失败"),
    CHAT_ACK_FAILED(9017, "消息确认失败"),
    CHAT_MEDIA_UPLOAD_REQUIRED(9018, "需要上传媒体文件"),
    CHAT_MEDIA_TYPE_NOT_SUPPORTED(9019, "不支持的媒体文件类型"),
    CHAT_MEDIA_SIZE_EXCEEDED(9020, "媒体文件大小超出限制"),
    CHAT_MEDIA_SECURITY_CHECK_FAILED(9021, "媒体文件安全检查失败"),
    CHAT_MESSAGE_RECALL_DENIED(9022, "只能撤回自己发送的消息"),
    CHAT_MESSAGE_RECALL_EXPIRED(9023, "超过2分钟的消息不能撤回"),
    CHAT_MESSAGE_RECALL_FAILED(9024, "撤回失败"),
    
    // 远程服务和系统错误码
    REMOTE_SERVICE_ERROR(9501, "远程服务调用失败"),
    DATABASE_CONSTRAINT_ERROR(9502, "数据库约束冲突"),
    INVALID_STATUS_TRANSITION(9503, "无效的状态转换"),
    DUPLICATE_REQUEST(9504, "重复请求"),
    SYSTEM_BUSY(9505, "系统繁忙，请稍后重试"),
    
    // 好友关系相关错误码 (10001-10099)
    FRIEND_ALREADY_FOLLOWED(10001, "已关注该用户"),
    FRIEND_NOT_FOLLOWED(10002, "未关注该用户"),
    FRIEND_CANNOT_FOLLOW_SELF(10003, "不能关注自己"),
    FRIEND_FOLLOW_LIMIT_EXCEEDED(10004, "关注数量已达上限"),
    FRIEND_DAILY_LIMIT_EXCEEDED(10005, "今日关注次数已达上限"),
    FRIEND_USER_NOT_FOUND(10006, "用户不存在"),
    FRIEND_PERMISSION_DENIED(10007, "权限不足"),
    FRIEND_OPERATION_FAILED(10008, "好友操作失败"),
    FRIEND_LIST_ACCESS_DENIED(10009, "无权限查看该用户的关注列表"),
    FRIEND_RECOMMENDATION_NOT_FOUND(10010, "推荐信息不存在"),

    OPERATION_FAILED(10011, "置顶失败"),

    SYSTEM_ERROR(10011, "系统繁忙，请稍后再试");


    private final int code;
    private final String msg;

    ErrorCode(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

    public int code() { return code; }
    public String msg() { return msg; }
}