#!/usr/bin/env bash
set -euo pipefail

# HTTPS 配置脚本
# 使用 Let's Encrypt 为域名配置 SSL 证书

source /root/00-vars.sh

echo "[INFO] 开始配置 HTTPS..."

# 检查域名解析
echo "[CHECK] 检查域名解析"
for domain in "$DOMAIN_H5" "$DOMAIN_ADMIN"; do
    if ! nslookup "$domain" >/dev/null 2>&1; then
        echo "[WARN] 域名 $domain 解析失败，请检查 DNS 配置"
    else
        echo "[OK] 域名 $domain 解析正常"
    fi
done

# 安装 certbot
echo "[INSTALL] 安装 certbot"
if command -v yum >/dev/null 2>&1; then
    yum install -y epel-release
    yum install -y certbot python3-certbot-nginx
elif command -v apt >/dev/null 2>&1; then
    apt update
    apt install -y certbot python3-certbot-nginx
else
    echo "[ERROR] 不支持的包管理器"
    exit 1
fi

# 备份当前 Nginx 配置
BACKUP_CONF="/etc/nginx/conf.d/ht.conf.backup.$(date +%s)"
cp "$NGINX_CONF" "$BACKUP_CONF"
echo "[BACKUP] Nginx 配置已备份: $BACKUP_CONF"

# 临时修改 Nginx 配置，移除 SSL 相关配置（如果有）
echo "[PREPARE] 准备 HTTP 验证环境"
nginx -t && systemctl reload nginx

# 申请证书
echo "[CERT] 申请 SSL 证书"
certbot --nginx \
    -d "$DOMAIN_H5" \
    -d "$DOMAIN_ADMIN" \
    --non-interactive \
    --agree-tos \
    --email "admin@${DOMAIN_H5}" \
    --redirect || {
    echo "[ERROR] 证书申请失败"
    echo "[RESTORE] 恢复备份配置"
    cp "$BACKUP_CONF" "$NGINX_CONF"
    nginx -t && systemctl reload nginx
    exit 1
}

# 验证证书
echo "[VERIFY] 验证证书"
certbot certificates

# 测试 HTTPS 访问
echo "[TEST] 测试 HTTPS 访问"
for domain in "$DOMAIN_H5" "$DOMAIN_ADMIN"; do
    if curl -s "https://$domain${API_CONTEXT}/test/ping" >/dev/null 2>&1; then
        echo "[OK] HTTPS 访问正常: https://$domain"
    else
        echo "[WARN] HTTPS 访问失败: https://$domain"
    fi
done

# 设置自动续期
echo "[CRON] 设置证书自动续期"
(crontab -l 2>/dev/null; echo "0 12 * * * /usr/bin/certbot renew --quiet") | crontab -

# 更新变量文件中的 URL
echo "[UPDATE] 更新配置文件"
sed -i "s|http://|https://|g" /root/00-vars.sh

echo "[SUCCESS] HTTPS 配置完成！"
echo "H5 站点: https://$DOMAIN_H5"
echo "管理端: https://$DOMAIN_ADMIN"
echo "API 文档: https://$DOMAIN_H5${API_CONTEXT}/swagger-ui.html"
echo "证书续期: certbot renew --dry-run"
