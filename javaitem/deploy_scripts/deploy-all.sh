#!/usr/bin/env bash
set -euo pipefail

# HT商城系统一键部署脚本
# 执行完整的部署流程：环境准备 -> 数据库初始化 -> 代码构建 -> 服务启动 -> HTTPS配置

echo "=========================================="
echo "HT商城系统一键部署脚本"
echo "=========================================="

# 检查是否为 root 用户
if [ "$EUID" -ne 0 ]; then
    echo "[ERROR] 请使用 root 用户执行此脚本"
    exit 1
fi

# 脚本目录
SCRIPT_DIR="/root"
cd "$SCRIPT_DIR"

# 执行步骤标记
STEP_FILE="/tmp/ht_deploy_steps"

# 检查步骤是否已完成
check_step() {
    local step=$1
    if [ -f "$STEP_FILE" ] && grep -q "^$step$" "$STEP_FILE"; then
        return 0
    else
        return 1
    fi
}

# 标记步骤完成
mark_step() {
    local step=$1
    echo "$step" >> "$STEP_FILE"
}

# 步骤1: 变量配置
if ! check_step "vars"; then
    echo ""
    echo "[STEP 1] 配置系统变量..."
    if [ ! -f "/root/00-vars.sh" ]; then
        echo "[ERROR] 变量配置文件不存在，请先运行基础配置脚本"
        exit 1
    fi
    source /root/00-vars.sh
    mark_step "vars"
    echo "[OK] 变量配置完成"
else
    echo "[SKIP] 变量配置已完成"
    source /root/00-vars.sh
fi

# 步骤2: 安装依赖
if ! check_step "install"; then
    echo ""
    echo "[STEP 2] 安装系统依赖..."
    if [ -f "/root/10-install.sh" ]; then
        chmod +x /root/10-install.sh
        /root/10-install.sh
    else
        echo "[WARN] 依赖安装脚本不存在，跳过"
    fi
    mark_step "install"
    echo "[OK] 依赖安装完成"
else
    echo "[SKIP] 依赖安装已完成"
fi

# 步骤3: Nginx 冲突处理
if ! check_step "nginx_scan"; then
    echo ""
    echo "[STEP 3] 处理 Nginx 配置冲突..."
    if [ -f "/root/29-nginx-disable-conflicts.sh" ]; then
        chmod +x /root/29-nginx-disable-conflicts.sh
        /root/29-nginx-disable-conflicts.sh
    else
        echo "[WARN] Nginx 冲突处理脚本不存在，跳过"
    fi
    mark_step "nginx_scan"
    echo "[OK] Nginx 冲突处理完成"
else
    echo "[SKIP] Nginx 冲突处理已完成"
fi

# 步骤4: Nginx 配置
if ! check_step "nginx_conf"; then
    echo ""
    echo "[STEP 4] 配置 Nginx..."
    if [ -f "/root/30-nginx-conf.sh" ]; then
        chmod +x /root/30-nginx-conf.sh
        /root/30-nginx-conf.sh
    else
        echo "[ERROR] Nginx 配置脚本不存在"
        exit 1
    fi
    mark_step "nginx_conf"
    echo "[OK] Nginx 配置完成"
else
    echo "[SKIP] Nginx 配置已完成"
fi

# 步骤5: 后端服务配置
if ! check_step "backend_service"; then
    echo ""
    echo "[STEP 5] 配置后端服务..."
    if [ -f "/root/40-backend-service.sh" ]; then
        chmod +x /root/40-backend-service.sh
        /root/40-backend-service.sh
    else
        echo "[ERROR] 后端服务配置脚本不存在"
        exit 1
    fi
    mark_step "backend_service"
    echo "[OK] 后端服务配置完成"
else
    echo "[SKIP] 后端服务配置已完成"
fi

# 步骤6: 数据库初始化
if ! check_step "db_init"; then
    echo ""
    echo "[STEP 6] 初始化数据库..."
    
    # 先复制 SQL 文件到 /opt/sql
    mkdir -p /opt/sql
    mkdir -p /opt/sql/migration
    
    # 从项目中复制 SQL 文件（如果存在构建目录）
    if [ -d "/root/ht-build-latest" ]; then
        cp -f /root/ht-build-latest/src/main/resources/db/*.sql /opt/sql/ 2>/dev/null || true
        cp -f /root/ht-build-latest/src/main/resources/db/migration/*.sql /opt/sql/migration/ 2>/dev/null || true
    fi
    
    # 复制种子数据
    if [ -f "src/main/resources/db/seed_data.sql" ]; then
        cp src/main/resources/db/seed_data.sql /opt/sql/
    fi
    
    if [ -f "/root/80-db-init.sh" ]; then
        chmod +x /root/80-db-init.sh
        /root/80-db-init.sh
    else
        echo "[WARN] 数据库初始化脚本不存在，跳过"
    fi
    mark_step "db_init"
    echo "[OK] 数据库初始化完成"
else
    echo "[SKIP] 数据库初始化已完成"
fi

# 步骤7: 构建和部署
if ! check_step "build_deploy"; then
    echo ""
    echo "[STEP 7] 构建和部署应用..."
    if [ -f "/root/90-build-and-deploy.sh" ]; then
        chmod +x /root/90-build-and-deploy.sh
        /root/90-build-and-deploy.sh
    else
        echo "[ERROR] 构建部署脚本不存在"
        exit 1
    fi
    mark_step "build_deploy"
    echo "[OK] 构建和部署完成"
else
    echo "[SKIP] 构建和部署已完成"
fi

# 步骤8: HTTPS 配置（可选）
read -p "是否配置 HTTPS？(y/N): " -n 1 -r
echo
if [[ $REPLY =~ ^[Yy]$ ]]; then
    if ! check_step "https"; then
        echo ""
        echo "[STEP 8] 配置 HTTPS..."
        if [ -f "/root/95-setup-https.sh" ]; then
            chmod +x /root/95-setup-https.sh
            /root/95-setup-https.sh
        else
            echo "[WARN] HTTPS 配置脚本不存在，跳过"
        fi
        mark_step "https"
        echo "[OK] HTTPS 配置完成"
    else
        echo "[SKIP] HTTPS 配置已完成"
    fi
fi

# 最终验证
echo ""
echo "=========================================="
echo "部署完成！正在进行最终验证..."
echo "=========================================="

# 检查服务状态
echo "[CHECK] 服务状态:"
systemctl status "$SERVICE_NAME" --no-pager -l | sed -n '1,10p'

# 检查端口监听
echo ""
echo "[CHECK] 端口监听:"
ss -ltnp | grep ":${BACKEND_PORT}" || netstat -lntp | grep ":${BACKEND_PORT}" || true

# 检查 API 访问
echo ""
echo "[CHECK] API 访问测试:"
PROTOCOL="http"
if check_step "https"; then
    PROTOCOL="https"
fi

echo "测试 ping 接口:"
curl -s "${PROTOCOL}://${DOMAIN_H5}${API_CONTEXT}/test/ping" | head -100 || echo "访问失败"

echo ""
echo "=========================================="
echo "部署总结"
echo "=========================================="
echo "H5 站点: ${PROTOCOL}://${DOMAIN_H5}"
echo "管理端: ${PROTOCOL}://${DOMAIN_ADMIN}"
echo "API 文档: ${PROTOCOL}://${DOMAIN_H5}${API_CONTEXT}/swagger-ui.html"
echo "健康检查: ${PROTOCOL}://${DOMAIN_H5}${API_CONTEXT}/test/ping"
echo ""
echo "默认测试账号:"
echo "  管理员: admin / admin123"
echo "  测试用户: test / admin123"
echo "  演示用户: demo / admin123"
echo ""
echo "服务管理命令:"
echo "  查看状态: systemctl status $SERVICE_NAME"
echo "  查看日志: journalctl -u $SERVICE_NAME -f"
echo "  重启服务: systemctl restart $SERVICE_NAME"
echo ""
echo "部署完成！"
