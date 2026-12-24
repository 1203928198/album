-- 公网域名由 wwyxc.xyz 迁移到 100xc.top。
-- 仅替换已知旧值，可重复执行，不覆盖后续人工配置。

UPDATE `system_config`
SET `config_value` = 'https://q.100xc.top'
WHERE `config_key` = 'base_domain'
  AND `config_value` IN ('https://q.wwyxc.xyz', 'https://qaw.wwyxc.xyz');

UPDATE `shop_link_domain_config`
SET `base_url` = 'https://31.100xc.top'
WHERE `base_url` = 'https://31.wwyxc.xyz';

UPDATE `shop_link_domain_config`
SET `base_url` = 'https://3.100xc.top'
WHERE `base_url` = 'https://3.wwyxc.xyz';
