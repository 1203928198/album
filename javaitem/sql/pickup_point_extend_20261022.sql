-- 自提点扩展字段：联系人昵称 / 补充说明 / 图片
ALTER TABLE pickup_point
  ADD COLUMN IF NOT EXISTS contact_nickname VARCHAR(64) NULL COMMENT '联系人昵称' AFTER phone,
  ADD COLUMN IF NOT EXISTS remark VARCHAR(500) NULL COMMENT '补充说明' AFTER verify_code,
  ADD COLUMN IF NOT EXISTS image_url VARCHAR(512) NULL COMMENT '提货点图片' AFTER remark;
