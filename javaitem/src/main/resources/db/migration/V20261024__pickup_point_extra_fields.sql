-- 自提点：联系人昵称 / 补充说明 / 图片（前端与实体已有，补齐表字段）
ALTER TABLE pickup_point
    ADD COLUMN contact_nickname VARCHAR(64) NULL DEFAULT NULL COMMENT '联系人昵称' AFTER phone,
    ADD COLUMN remark VARCHAR(500) NULL DEFAULT NULL COMMENT '补充说明' AFTER verify_code,
    ADD COLUMN image_url VARCHAR(512) NULL DEFAULT NULL COMMENT '提货点图片' AFTER remark;
