#!/usr/bin/env bash
set -euo pipefail

# 从 Gitee 拉取代码并构建部署
# 包含：拉取最新代码、Maven构建、部署Jar、重启服务

source /root/00-vars.sh

echo "[INFO] 开始从 Gitee 拉取代码并构建部署..."

# 工作目录
WORK_DIR="/root/ht-build-$(date +%s)"
BACKUP_DIR="/opt/ht-backend/backup"

# 创建工作目录
mkdir -p "$WORK_DIR"
mkdir -p "$BACKUP_DIR"

echo "[STEP 1] 克隆代码仓库"
cd "$WORK_DIR"
git clone https://gitee.com/WWYXCBk/ht.git .

# 检出指定分支（默认 main，可通过环境变量指定）
BRANCH=${DEPLOY_BRANCH:-main}
echo "[INFO] 检出分支: $BRANCH"
git checkout "$BRANCH"

# 显示当前提交信息
echo "[INFO] 当前提交信息:"
git log --oneline -n 3

echo "[STEP 2] Maven 构建"
# 跳过测试，加速构建
mvn clean package -Dmaven.test.skip=true -DskipTests

# 检查构建产物
JAR_FILE=$(find target -name "*.jar" -not -name "*sources.jar" -not -name "*javadoc.jar" | head -1)
if [ ! -f "$JAR_FILE" ]; then
    echo "[ERROR] 构建失败，未找到 JAR 文件"
    exit 1
fi

echo "[INFO] 构建成功: $JAR_FILE"

echo "[STEP 3] 备份当前版本"
if [ -f "$JAR_PATH" ]; then
    BACKUP_NAME="ht-backend-$(date +%Y%m%d_%H%M%S).jar"
    cp "$JAR_PATH" "$BACKUP_DIR/$BACKUP_NAME"
    echo "[INFO] 当前版本已备份为: $BACKUP_DIR/$BACKUP_NAME"
fi

echo "[STEP 4] 停止服务"
systemctl stop "$SERVICE_NAME" || true
sleep 2

echo "[STEP 5] 部署新版本"
cp "$JAR_FILE" "$JAR_PATH"
chown root:root "$JAR_PATH"
chmod 644 "$JAR_PATH"

echo "[STEP 6] 启动服务"
systemctl start "$SERVICE_NAME"
sleep 3

# 检查服务状态
systemctl status "$SERVICE_NAME" --no-pager -l | sed -n '1,120p'

echo "[STEP 7] 健康检查"
# 等待服务启动
for i in {1..30}; do
    if curl -s "http://127.0.0.1:${BACKEND_PORT}${API_CONTEXT}/test/ping" >/dev/null 2>&1; then
        echo "[SUCCESS] 服务启动成功，健康检查通过"
        break
    fi
    if [ $i -eq 30 ]; then
        echo "[ERROR] 服务启动失败或健康检查超时"
        echo "[ROLLBACK] 尝试回滚到备份版本..."
        if [ -f "$BACKUP_DIR/$BACKUP_NAME" ]; then
            systemctl stop "$SERVICE_NAME"
            cp "$BACKUP_DIR/$BACKUP_NAME" "$JAR_PATH"
            systemctl start "$SERVICE_NAME"
            echo "[INFO] 已回滚到备份版本"
        fi
        exit 1
    fi
    echo "[WAIT] 等待服务启动... ($i/30)"
    sleep 2
done

echo "[STEP 8] 验证接口"
echo "测试 ping 接口:"
curl -s "http://127.0.0.1:${BACKEND_PORT}${API_CONTEXT}/test/ping" | head -200

echo ""
echo "测试域名访问:"
curl -s "http://${DOMAIN_H5}${API_CONTEXT}/test/ping" | head -200

echo ""
echo "[STEP 9] 清理工作目录"
cd /root
rm -rf "$WORK_DIR"

echo ""
echo "[SUCCESS] 部署完成！"
echo "服务状态: systemctl status $SERVICE_NAME"
echo "服务日志: journalctl -u $SERVICE_NAME -f"
echo "健康检查: curl http://${DOMAIN_H5}${API_CONTEXT}/test/ping"
echo "API文档: http://${DOMAIN_H5}${API_CONTEXT}/swagger-ui.html"
