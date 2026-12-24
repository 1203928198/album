-- 海外联系方式（WhatsApp / Line / Telegram 等）
-- 供小程序「店铺装饰 → 店铺招牌 → 编辑店铺信息 → 联系方式」页配置，原先只有 UI 入口未落库
ALTER TABLE `sys_user`
  ADD COLUMN `overseas_contact` varchar(200) NULL DEFAULT NULL COMMENT '海外联系方式（WhatsApp/Line等）' AFTER `qq_number`;
