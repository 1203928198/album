-- 需求41：自动转存五档价格可见客户标签。保存部署脚本，未在本轮执行。
-- 服务和worker均需本迁移后才能读取/保存完整规则；迁移前勿启动新版worker扫描。
ALTER TABLE shop_sync_rule
 ADD COLUMN price_users TEXT NULL COMMENT '售价可见客户标签ID JSON数组',
 ADD COLUMN price1_users TEXT NULL COMMENT '拿货价可见客户标签ID JSON数组',
 ADD COLUMN price2_users TEXT NULL COMMENT '批发价可见客户标签ID JSON数组',
 ADD COLUMN price3_users TEXT NULL COMMENT '打包价可见客户标签ID JSON数组',
 ADD COLUMN price4_users TEXT NULL COMMENT '代发价可见客户标签ID JSON数组';
