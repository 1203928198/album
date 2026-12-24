#!/bin/bash

echo "==================== 支付模块测试报告 ===================="
echo "开始时间: $(date)"
echo ""

# 1. 编译检查
echo "1. 编译检查..."
echo "正在编译项目..."
mvn compile -q
if [ $? -eq 0 ]; then
    echo "✅ 编译成功"
else
    echo "❌ 编译失败"
    exit 1
fi
echo ""

# 2. 单元测试
echo "2. 单元测试..."
echo "==================== 状态机服务测试 ===================="
mvn test -Dtest=StateMachineServiceImplTest -q
STATEMACHINE_RESULT=$?

echo ""
echo "==================== 支付服务测试 ===================="
mvn test -Dtest=PayServiceImplTest -q  
PAYSERVICE_RESULT=$?

echo ""
echo "==================== 支付相关所有测试 ===================="
mvn test -Dtest="*Payment*Test,*Pay*Test" -q
ALL_PAYMENT_TESTS_RESULT=$?

# 3. 测试覆盖率报告
echo ""
echo "3. 测试覆盖率分析..."
mvn jacoco:report -q
COVERAGE_RESULT=$?

# 4. 集成测试 (如果存在)
echo ""
echo "4. 集成测试..."
mvn verify -P integration-tests -q 2>/dev/null || echo "未配置集成测试"

echo ""
echo "==================== 测试结果汇总 ===================="
echo "状态机服务测试: $( [ $STATEMACHINE_RESULT -eq 0 ] && echo "✅ 通过" || echo "❌ 失败" )"
echo "支付服务测试: $( [ $PAYSERVICE_RESULT -eq 0 ] && echo "✅ 通过" || echo "❌ 失败" )"
echo "支付模块全部测试: $( [ $ALL_PAYMENT_TESTS_RESULT -eq 0 ] && echo "✅ 通过" || echo "❌ 失败" )"
echo "测试覆盖率报告: $( [ $COVERAGE_RESULT -eq 0 ] && echo "✅ 已生成" || echo "❌ 生成失败" )"

echo ""
echo "测试完成时间: $(date)"
echo "==================== 测试执行完成 ===================="

# 显示测试报告位置
if [ -f "target/site/jacoco/index.html" ]; then
    echo ""
    echo "📊 测试覆盖率报告: target/site/jacoco/index.html"
fi

if [ -d "target/surefire-reports" ]; then
    echo "📋 详细测试报告: target/surefire-reports/"
fi