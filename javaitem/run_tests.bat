@echo off
chcp 65001 > nul
echo ==================== 支付模块测试报告 ====================
echo 开始时间: %date% %time%
echo.

echo 1. 编译检查...
echo 正在编译项目...
call mvn compile -q
if %ERRORLEVEL% NEQ 0 (
    echo ❌ 编译失败
    exit /b 1
)
echo ✅ 编译成功
echo.

echo 2. 单元测试...
echo ==================== 状态机服务测试 ====================
call mvn test -Dtest=StateMachineServiceImplTest -q
set STATEMACHINE_RESULT=%ERRORLEVEL%

echo.
echo ==================== 支付服务测试 ====================
call mvn test -Dtest=PayServiceImplTest -q
set PAYSERVICE_RESULT=%ERRORLEVEL%

echo.
echo ==================== 支付相关所有测试 ====================
call mvn test -Dtest="*Payment*Test,*Pay*Test" -q
set ALL_PAYMENT_TESTS_RESULT=%ERRORLEVEL%

echo.
echo 3. 测试覆盖率分析...
call mvn jacoco:report -q
set COVERAGE_RESULT=%ERRORLEVEL%

echo.
echo ==================== 测试结果汇总 ====================
if %STATEMACHINE_RESULT% EQU 0 (
    echo 状态机服务测试: ✅ 通过
) else (
    echo 状态机服务测试: ❌ 失败
)

if %PAYSERVICE_RESULT% EQU 0 (
    echo 支付服务测试: ✅ 通过
) else (
    echo 支付服务测试: ❌ 失败
)

if %ALL_PAYMENT_TESTS_RESULT% EQU 0 (
    echo 支付模块全部测试: ✅ 通过
) else (
    echo 支付模块全部测试: ❌ 失败
)

if %COVERAGE_RESULT% EQU 0 (
    echo 测试覆盖率报告: ✅ 已生成
) else (
    echo 测试覆盖率报告: ❌ 生成失败
)

echo.
echo 测试完成时间: %date% %time%
echo ==================== 测试执行完成 ====================

if exist "target\site\jacoco\index.html" (
    echo.
    echo 📊 测试覆盖率报告: target\site\jacoco\index.html
)

if exist "target\surefire-reports" (
    echo 📋 详细测试报告: target\surefire-reports\
)

pause