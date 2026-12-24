#!/usr/bin/env bash
set -euo pipefail

# 数据库初始化脚本
# 导入主要表结构和种子数据

source /root/00-vars.sh

echo "[INFO] 开始数据库初始化..."

# 检查数据库连接
echo "[CHECK] 测试数据库连接"
mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} -e "SELECT 1;" || {
    echo "[ERROR] 数据库连接失败，请检查配置"
    exit 1
}

# 创建数据库（如果不存在）
echo "[CREATE] 创建数据库 ${DB_NAME}"
mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} -e "CREATE DATABASE IF NOT EXISTS ${DB_NAME} DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

# 导入主表结构
INIT_SQL="/opt/sql/init.sql"
if [ -f "$INIT_SQL" ]; then
    echo "[IMPORT] 导入主表结构: $INIT_SQL"
    mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} ${DB_NAME} < "$INIT_SQL"
else
    echo "[SKIP] 主表结构文件不存在: $INIT_SQL"
fi

# 导入支付相关表
PAYMENT_SQL="/opt/sql/payment_tables.sql"
if [ -f "$PAYMENT_SQL" ]; then
    echo "[IMPORT] 导入支付表: $PAYMENT_SQL"
    mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} ${DB_NAME} < "$PAYMENT_SQL"
else
    echo "[SKIP] 支付表文件不存在: $PAYMENT_SQL"
fi

# 导入钱包相关表
WALLET_SQL="/opt/sql/wallet_schema.sql"
if [ -f "$WALLET_SQL" ]; then
    echo "[IMPORT] 导入钱包表: $WALLET_SQL"
    mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} ${DB_NAME} < "$WALLET_SQL"
else
    echo "[SKIP] 钱包表文件不存在: $WALLET_SQL"
fi

# 导入聊天相关表
CHAT_SQL="/opt/sql/chat_tables_v2.sql"
if [ -f "$CHAT_SQL" ]; then
    echo "[IMPORT] 导入聊天表: $CHAT_SQL"
    mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} ${DB_NAME} < "$CHAT_SQL"
else
    echo "[SKIP] 聊天表文件不存在: $CHAT_SQL"
fi

# 执行数据库迁移
MIGRATION_DIR="/opt/sql/migration"
if [ -d "$MIGRATION_DIR" ]; then
    echo "[MIGRATION] 执行数据库迁移"
    for migration_file in "$MIGRATION_DIR"/*.sql; do
        if [ -f "$migration_file" ]; then
            echo "[RUN] 执行迁移: $(basename "$migration_file")"
            mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} ${DB_NAME} < "$migration_file" || {
                echo "[WARN] 迁移失败，可能已执行过: $(basename "$migration_file")"
            }
        fi
    done
else
    echo "[SKIP] 迁移目录不存在: $MIGRATION_DIR"
fi

# 导入种子数据
SEED_SQL="/opt/sql/seed_data.sql"
if [ -f "$SEED_SQL" ]; then
    echo "[IMPORT] 导入种子数据: $SEED_SQL"
    mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} ${DB_NAME} < "$SEED_SQL" || {
        echo "[WARN] 种子数据导入失败，可能已存在"
    }
else
    echo "[SKIP] 种子数据文件不存在: $SEED_SQL"
fi

# 验证数据库状态
echo "[VERIFY] 验证数据库状态"
mysql -h${DB_HOST} -u${DB_USER} -p${DB_PASS} -e "
USE ${DB_NAME};
SELECT 
    COUNT(*) AS total_tables,
    (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='${DB_NAME}') AS table_count
FROM information_schema.tables WHERE table_schema='${DB_NAME}';

-- 检查关键表是否存在
SELECT 
    CASE WHEN COUNT(*) > 0 THEN 'EXISTS' ELSE 'MISSING' END AS sys_user_status
FROM information_schema.tables 
WHERE table_schema='${DB_NAME}' AND table_name='sys_user';

SELECT 
    CASE WHEN COUNT(*) > 0 THEN 'EXISTS' ELSE 'MISSING' END AS product_info_status
FROM information_schema.tables 
WHERE table_schema='${DB_NAME}' AND table_name='product_info';

-- 检查管理员账号
SELECT COUNT(*) AS admin_users FROM sys_user WHERE username IN ('admin', 'test', 'demo');
"

echo "[SUCCESS] 数据库初始化完成"
echo "默认账号信息："
echo "  管理员: admin / admin123"
echo "  测试用户: test / admin123"
echo "  演示用户: demo / admin123"
