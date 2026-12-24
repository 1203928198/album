#!/usr/bin/env bash
set -euo pipefail

# HT商城系统部署验证脚本
# 全面验证系统部署状态、功能完整性和性能基准

source /root/00-vars.sh

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m'

log_info() { echo -e "${BLUE}[INFO]${NC} $1"; }
log_success() { echo -e "${GREEN}[SUCCESS]${NC} $1"; }
log_warning() { echo -e "${YELLOW}[WARNING]${NC} $1"; }
log_error() { echo -e "${RED}[ERROR]${NC} $1"; }

# 验证结果统计
TOTAL_CHECKS=0
PASSED_CHECKS=0
FAILED_CHECKS=0
WARNING_CHECKS=0

check_result() {
    local result=$1
    local message=$2
    TOTAL_CHECKS=$((TOTAL_CHECKS + 1))
    
    if [ "$result" = "PASS" ]; then
        log_success "$message"
        PASSED_CHECKS=$((PASSED_CHECKS + 1))
    elif [ "$result" = "FAIL" ]; then
        log_error "$message"
        FAILED_CHECKS=$((FAILED_CHECKS + 1))
    else
        log_warning "$message"
        WARNING_CHECKS=$((WARNING_CHECKS + 1))
    fi
}

echo "=========================================="
echo "HT商城系统部署验证"
echo "=========================================="

# 1. 系统服务状态检查
log_info "1. 检查系统服务状态"

# 检查后端服务
if systemctl is-active --quiet "$SERVICE_NAME"; then
    check_result "PASS" "后端服务 $SERVICE_NAME 运行正常"
else
    check_result "FAIL" "后端服务 $SERVICE_NAME 未运行"
fi

# 检查Nginx服务
if systemctl is-active --quiet nginx; then
    check_result "PASS" "Nginx服务运行正常"
else
    check_result "FAIL" "Nginx服务未运行"
fi

# 检查MySQL服务
if systemctl is-active --quiet mysqld || systemctl is-active --quiet mysql; then
    check_result "PASS" "MySQL服务运行正常"
else
    check_result "WARN" "MySQL服务状态未知（可能为远程数据库）"
fi

# 2. 端口监听检查
log_info "2. 检查端口监听状态"

if ss -ltn | grep -q ":${BACKEND_PORT}"; then
    check_result "PASS" "后端端口 $BACKEND_PORT 监听正常"
else
    check_result "FAIL" "后端端口 $BACKEND_PORT 未监听"
fi

if ss -ltn | grep -q ":80"; then
    check_result "PASS" "HTTP端口 80 监听正常"
else
    check_result "FAIL" "HTTP端口 80 未监听"
fi

if ss -ltn | grep -q ":443"; then
    check_result "PASS" "HTTPS端口 443 监听正常"
else
    check_result "WARN" "HTTPS端口 443 未监听（可能未配置SSL）"
fi

# 3. 文件和目录检查
log_info "3. 检查关键文件和目录"

if [ -f "$JAR_PATH" ]; then
    check_result "PASS" "后端JAR文件存在: $JAR_PATH"
else
    check_result "FAIL" "后端JAR文件不存在: $JAR_PATH"
fi

if [ -f "$NGINX_CONF" ]; then
    check_result "PASS" "Nginx配置文件存在: $NGINX_CONF"
else
    check_result "FAIL" "Nginx配置文件不存在: $NGINX_CONF"
fi

if [ -d "$H5_ROOT" ]; then
    check_result "PASS" "H5站点目录存在: $H5_ROOT"
    if [ "$(ls -A $H5_ROOT)" ]; then
        check_result "PASS" "H5站点目录非空"
    else
        check_result "WARN" "H5站点目录为空"
    fi
else
    check_result "FAIL" "H5站点目录不存在: $H5_ROOT"
fi

# 4. 数据库连接检查
log_info "4. 检查数据库连接"

if mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} -e "SELECT 1;" >/dev/null 2>&1; then
    check_result "PASS" "数据库连接正常"
    
    # 检查关键表是否存在
    if mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} -e "USE ${DB_NAME}; SHOW TABLES LIKE 'sys_user';" | grep -q "sys_user"; then
        check_result "PASS" "用户表存在"
    else
        check_result "FAIL" "用户表不存在"
    fi
    
    if mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} -e "USE ${DB_NAME}; SHOW TABLES LIKE 'product_info';" | grep -q "product_info"; then
        check_result "PASS" "商品表存在"
    else
        check_result "FAIL" "商品表不存在"
    fi
    
    # 检查管理员账号
    admin_count=$(mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} -e "USE ${DB_NAME}; SELECT COUNT(*) FROM sys_user WHERE username='admin';" 2>/dev/null | tail -1)
    if [ "$admin_count" -gt 0 ]; then
        check_result "PASS" "管理员账号存在"
    else
        check_result "WARN" "管理员账号不存在"
    fi
else
    check_result "FAIL" "数据库连接失败"
fi

# 5. API接口检查
log_info "5. 检查API接口"

# 健康检查接口
if curl -s "http://127.0.0.1:${BACKEND_PORT}${API_CONTEXT}/test/ping" >/dev/null 2>&1; then
    check_result "PASS" "本地健康检查接口正常"
else
    check_result "FAIL" "本地健康检查接口失败"
fi

# 域名访问检查
if curl -s "http://${DOMAIN_H5}${API_CONTEXT}/test/ping" >/dev/null 2>&1; then
    check_result "PASS" "域名API访问正常"
else
    check_result "FAIL" "域名API访问失败"
fi

# 登录接口检查
login_response=$(curl -s -w "%{http_code}" -X POST "http://${DOMAIN_H5}${API_CONTEXT}/test/login" \
    -H "Content-Type: application/json" \
    -d '{"username":"admin","password":"admin123"}' 2>/dev/null)

if echo "$login_response" | tail -c 4 | grep -q "200"; then
    check_result "PASS" "登录接口正常"
else
    check_result "FAIL" "登录接口异常"
fi

# 6. 性能基准检查
log_info "6. 性能基准检查"

# 响应时间检查
response_time=$(curl -s -w "%{time_total}" -o /dev/null "http://${DOMAIN_H5}${API_CONTEXT}/test/ping" 2>/dev/null || echo "999")
if (( $(echo "$response_time < 1.0" | bc -l) )); then
    check_result "PASS" "API响应时间正常 (${response_time}s)"
else
    check_result "WARN" "API响应时间较慢 (${response_time}s)"
fi

# 7. 日志检查
log_info "7. 检查系统日志"

# 检查后端服务日志
if journalctl -u "$SERVICE_NAME" --since "5 minutes ago" | grep -q "Started"; then
    check_result "PASS" "后端服务启动日志正常"
else
    check_result "WARN" "后端服务启动日志未找到"
fi

# 检查错误日志
error_count=$(journalctl -u "$SERVICE_NAME" --since "5 minutes ago" -p err | wc -l)
if [ "$error_count" -eq 0 ]; then
    check_result "PASS" "无错误日志"
else
    check_result "WARN" "发现 $error_count 条错误日志"
fi

# 8. 安全检查
log_info "8. 安全配置检查"

# 检查防火墙状态
if systemctl is-active --quiet firewalld || systemctl is-active --quiet ufw; then
    check_result "PASS" "防火墙服务运行中"
else
    check_result "WARN" "防火墙服务未运行"
fi

# 检查SSL证书（如果配置了HTTPS）
if [ -d "/etc/letsencrypt/live/${DOMAIN_H5}" ]; then
    cert_expiry=$(openssl x509 -enddate -noout -in "/etc/letsencrypt/live/${DOMAIN_H5}/cert.pem" 2>/dev/null | cut -d= -f2)
    if [ -n "$cert_expiry" ]; then
        check_result "PASS" "SSL证书存在，到期时间: $cert_expiry"
    else
        check_result "WARN" "SSL证书文件存在但无法读取"
    fi
else
    check_result "WARN" "未找到SSL证书（可能未配置HTTPS）"
fi

# 9. 资源使用检查
log_info "9. 系统资源使用检查"

# 内存使用率
memory_usage=$(free | grep Mem | awk '{printf "%.1f", $3/$2 * 100.0}')
if (( $(echo "$memory_usage < 80.0" | bc -l) )); then
    check_result "PASS" "内存使用率正常 (${memory_usage}%)"
else
    check_result "WARN" "内存使用率较高 (${memory_usage}%)"
fi

# 磁盘使用率
disk_usage=$(df / | tail -1 | awk '{print $5}' | sed 's/%//')
if [ "$disk_usage" -lt 80 ]; then
    check_result "PASS" "磁盘使用率正常 (${disk_usage}%)"
else
    check_result "WARN" "磁盘使用率较高 (${disk_usage}%)"
fi

# 10. 生成验证报告
echo ""
echo "=========================================="
echo "部署验证报告"
echo "=========================================="
echo "总检查项: $TOTAL_CHECKS"
echo "通过: $PASSED_CHECKS"
echo "失败: $FAILED_CHECKS"
echo "警告: $WARNING_CHECKS"
echo ""

if [ "$FAILED_CHECKS" -eq 0 ]; then
    if [ "$WARNING_CHECKS" -eq 0 ]; then
        log_success "🎉 部署验证完全通过！系统运行正常。"
        exit 0
    else
        log_warning "⚠️  部署基本成功，但有 $WARNING_CHECKS 个警告项需要关注。"
        exit 0
    fi
else
    log_error "❌ 部署验证失败，有 $FAILED_CHECKS 个严重问题需要修复。"
    echo ""
    echo "建议检查步骤："
    echo "1. 查看服务状态: systemctl status $SERVICE_NAME"
    echo "2. 查看服务日志: journalctl -u $SERVICE_NAME -f"
    echo "3. 查看Nginx状态: systemctl status nginx"
    echo "4. 测试数据库连接: mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS}"
    echo "5. 检查端口监听: ss -ltnp"
    exit 1
fi
