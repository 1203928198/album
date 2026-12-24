#!/usr/bin/env bash
set -euo pipefail

# HT商城端到端业务流程测试脚本
# 测试完整的用户购买流程：注册登录 -> 浏览商品 -> 加购物车 -> 下单 -> 支付 -> 订单状态流转

# 配置
BASE_URL="http://1.wwyxc.cn/api"
TEST_USER="test"
TEST_PASSWORD="admin123"
ADMIN_USER="admin"
ADMIN_PASSWORD="admin123"

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# 日志函数
log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# HTTP请求函数
http_get() {
    local url=$1
    local token=${2:-""}
    local headers=""
    if [ -n "$token" ]; then
        headers="-H 'Authorization: Bearer $token'"
    fi
    eval "curl -s -w '%{http_code}' $headers '$url'"
}

http_post() {
    local url=$1
    local data=$2
    local token=${3:-""}
    local headers="-H 'Content-Type: application/json'"
    if [ -n "$token" ]; then
        headers="$headers -H 'Authorization: Bearer $token'"
    fi
    eval "curl -s -w '%{http_code}' $headers -d '$data' '$url'"
}

# 提取HTTP响应体
extract_body() {
    echo "$1" | sed 's/[0-9]\{3\}$//'
}

# 提取HTTP状态码
extract_status() {
    echo "$1" | tail -c 4
}

# 从JSON中提取字段值
extract_json_field() {
    local json=$1
    local field=$2
    echo "$json" | grep -o "\"$field\":\"[^\"]*\"" | cut -d'"' -f4
}

# 测试变量
TOKEN=""
USER_ID=""
PRODUCT_ID=""
ORDER_NO=""
PAY_ORDER_NO=""

echo "=========================================="
echo "HT商城端到端业务流程测试"
echo "=========================================="

# 步骤1: 健康检查
log_info "步骤1: 系统健康检查"
response=$(http_get "$BASE_URL/test/ping")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "系统健康检查通过"
else
    log_error "系统健康检查失败，状态码: $status"
    exit 1
fi

# 步骤2: 用户登录
log_info "步骤2: 用户登录测试"
login_data='{"username":"'$TEST_USER'","password":"'$TEST_PASSWORD'"}'
response=$(http_post "$BASE_URL/test/login" "$login_data")
status=$(extract_status "$response")
body=$(extract_body "$response")

if [ "$status" = "200" ]; then
    TOKEN=$(extract_json_field "$body" "token")
    USER_ID=$(extract_json_field "$body" "userId")
    if [ -n "$TOKEN" ] && [ -n "$USER_ID" ]; then
        log_success "用户登录成功，用户ID: $USER_ID"
    else
        log_error "登录响应格式错误: $body"
        exit 1
    fi
else
    log_error "用户登录失败，状态码: $status, 响应: $body"
    exit 1
fi

# 步骤3: 获取用户信息
log_info "步骤3: 获取用户信息"
response=$(http_get "$BASE_URL/commAuth/info" "$TOKEN")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "获取用户信息成功"
else
    log_warning "获取用户信息失败，状态码: $status"
fi

# 步骤4: 查询商品列表
log_info "步骤4: 查询商品列表"
response=$(http_get "$BASE_URL/product/list?page=1&size=10" "$TOKEN")
status=$(extract_status "$response")
body=$(extract_body "$response")

if [ "$status" = "200" ]; then
    # 尝试提取第一个商品ID（简化处理）
    PRODUCT_ID=$(echo "$body" | grep -o '"id":[0-9]*' | head -1 | cut -d':' -f2)
    if [ -n "$PRODUCT_ID" ]; then
        log_success "查询商品列表成功，找到商品ID: $PRODUCT_ID"
    else
        log_warning "商品列表为空，将使用默认商品ID: 1"
        PRODUCT_ID="1"
    fi
else
    log_warning "查询商品列表失败，状态码: $status，使用默认商品ID: 1"
    PRODUCT_ID="1"
fi

# 步骤5: 查询商品详情
log_info "步骤5: 查询商品详情"
response=$(http_get "$BASE_URL/product/$PRODUCT_ID" "$TOKEN")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "查询商品详情成功"
else
    log_warning "查询商品详情失败，状态码: $status"
fi

# 步骤6: 添加到购物车
log_info "步骤6: 添加商品到购物车"
cart_data='{"productId":'$PRODUCT_ID',"quantity":1,"specId":null}'
response=$(http_post "$BASE_URL/cart/add" "$cart_data" "$TOKEN")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "添加到购物车成功"
else
    log_warning "添加到购物车失败，状态码: $status"
fi

# 步骤7: 查看购物车
log_info "步骤7: 查看购物车"
response=$(http_get "$BASE_URL/cart/list" "$TOKEN")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "查看购物车成功"
else
    log_warning "查看购物车失败，状态码: $status"
fi

# 步骤8: 创建订单
log_info "步骤8: 创建订单"
order_data='{"items":[{"productId":'$PRODUCT_ID',"quantity":1,"price":"899900"}],"addressId":1,"remark":"测试订单"}'
response=$(http_post "$BASE_URL/order/create" "$order_data" "$TOKEN")
status=$(extract_status "$response")
body=$(extract_body "$response")

if [ "$status" = "200" ]; then
    ORDER_NO=$(extract_json_field "$body" "orderNo")
    if [ -n "$ORDER_NO" ]; then
        log_success "创建订单成功，订单号: $ORDER_NO"
    else
        log_error "订单创建响应格式错误: $body"
        exit 1
    fi
else
    log_error "创建订单失败，状态码: $status, 响应: $body"
    exit 1
fi

# 步骤9: 查询订单详情
log_info "步骤9: 查询订单详情"
response=$(http_get "$BASE_URL/order/$ORDER_NO" "$TOKEN")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "查询订单详情成功"
else
    log_warning "查询订单详情失败，状态码: $status"
fi

# 步骤10: 创建支付订单
log_info "步骤10: 创建支付订单"
pay_data='{"bizOrderNo":"'$ORDER_NO'","payMethod":"WECHAT","clientIp":"127.0.0.1"}'
response=$(http_post "$BASE_URL/pay/create" "$pay_data" "$TOKEN")
status=$(extract_status "$response")
body=$(extract_body "$response")

if [ "$status" = "200" ]; then
    PAY_ORDER_NO=$(extract_json_field "$body" "payOrderNo")
    if [ -n "$PAY_ORDER_NO" ]; then
        log_success "创建支付订单成功，支付订单号: $PAY_ORDER_NO"
    else
        log_warning "支付订单创建响应格式可能异常: $body"
        # 尝试从订单号生成支付订单号
        PAY_ORDER_NO="PAY$(date +%s)"
    fi
else
    log_warning "创建支付订单失败，状态码: $status, 响应: $body"
    PAY_ORDER_NO="PAY$(date +%s)"
fi

# 步骤11: 模拟支付成功
log_info "步骤11: 模拟支付成功"
mock_pay_data='{"payOrderNo":"'$PAY_ORDER_NO'"}'
response=$(http_post "$BASE_URL/test/mock-payment-success" "$mock_pay_data")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "模拟支付成功"
else
    log_warning "模拟支付失败，状态码: $status"
fi

# 步骤12: 查询支付状态
log_info "步骤12: 查询支付状态"
response=$(http_get "$BASE_URL/pay/query/$PAY_ORDER_NO" "$TOKEN")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "查询支付状态成功"
else
    log_warning "查询支付状态失败，状态码: $status"
fi

# 步骤13: 查询订单列表
log_info "步骤13: 查询订单列表"
response=$(http_get "$BASE_URL/order/list?page=1&size=10" "$TOKEN")
status=$(extract_status "$response")
if [ "$status" = "200" ]; then
    log_success "查询订单列表成功"
else
    log_warning "查询订单列表失败，状态码: $status"
fi

echo ""
echo "=========================================="
echo "测试总结"
echo "=========================================="
log_info "测试用户: $TEST_USER (ID: $USER_ID)"
log_info "测试商品: $PRODUCT_ID"
log_info "测试订单: $ORDER_NO"
log_info "支付订单: $PAY_ORDER_NO"
echo ""
log_success "端到端业务流程测试完成！"
echo "请检查上述步骤的执行结果，关注任何警告或错误信息。"
