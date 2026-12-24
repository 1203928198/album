ALTER TABLE admin_user
  ADD COLUMN ip_restriction VARCHAR(1000) NULL COMMENT '允许登录的IP白名单',
  ADD COLUMN region_restriction VARCHAR(500) NULL COMMENT '允许登录的地区白名单';
