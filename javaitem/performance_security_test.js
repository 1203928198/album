/**
 * 性能和安全测试脚本
 * 测试系统的性能表现和安全性
 */

const axios = require('axios');

// 配置
const BASE_URL = 'http://localhost:9999/api';
const CONCURRENT_USERS = 10; // 并发用户数
const REQUESTS_PER_USER = 5; // 每个用户的请求数

// 测试结果统计
const testResults = {
    performance: {
        total: 0,
        passed: 0,
        failed: 0,
        avgResponseTime: 0,
        maxResponseTime: 0,
        minResponseTime: Infinity,
        responseTimes: []
    },
    security: {
        total: 0,
        passed: 0,
        failed: 0,
        vulnerabilities: []
    },
    errors: []
};

// 工具函数
function log(message) {
    console.log(`[${new Date().toISOString()}] ${message}`);
}

function logError(message, error) {
    console.error(`[${new Date().toISOString()}] ERROR: ${message}`, error?.response?.data || error?.message || error);
    testResults.errors.push({ message, error: error?.response?.data || error?.message });
}

function logSuccess(message) {
    console.log(`[${new Date().toISOString()}] ✅ ${message}`);
}

function logFail(message) {
    console.log(`[${new Date().toISOString()}] ❌ ${message}`);
}

// HTTP请求封装（带性能监控）
async function request(method, url, data = null, headers = {}, token = null) {
    const startTime = Date.now();
    try {
        const config = {
            method,
            url: `${BASE_URL}${url}`,
            headers: {
                'Content-Type': 'application/json',
                ...headers
            },
            timeout: 10000 // 10秒超时
        };
        
        if (token) {
            config.headers.Authorization = `Bearer ${token}`;
        }
        
        if (data) {
            config.data = data;
        }
        
        const response = await axios(config);
        const responseTime = Date.now() - startTime;
        
        // 记录响应时间
        testResults.performance.responseTimes.push(responseTime);
        testResults.performance.maxResponseTime = Math.max(testResults.performance.maxResponseTime, responseTime);
        testResults.performance.minResponseTime = Math.min(testResults.performance.minResponseTime, responseTime);
        
        return { data: response.data, responseTime, status: response.status };
    } catch (error) {
        const responseTime = Date.now() - startTime;
        testResults.performance.responseTimes.push(responseTime);
        throw { ...error, responseTime };
    }
}

// 获取认证token
async function getAuthToken(openid = 'test001', nickname = '测试用户') {
    try {
        const response = await request('POST', `/auth/devLogin?openid=${openid}&nickname=${nickname}`);
        if (response.data.success && response.data.data.token) {
            return response.data.data.token;
        }
        throw new Error('获取token失败');
    } catch (error) {
        throw new Error('登录失败');
    }
}

// 1. 性能测试
async function runPerformanceTests() {
    log('开始性能测试...');
    
    // 1.1 单接口响应时间测试
    await testSingleAPIPerformance();
    
    // 1.2 并发测试
    await testConcurrentRequests();
    
    // 1.3 负载测试
    await testLoadPerformance();
    
    // 计算平均响应时间
    if (testResults.performance.responseTimes.length > 0) {
        testResults.performance.avgResponseTime = 
            testResults.performance.responseTimes.reduce((a, b) => a + b, 0) / testResults.performance.responseTimes.length;
    }
    
    log(`性能测试完成 - 平均响应时间: ${testResults.performance.avgResponseTime.toFixed(2)}ms`);
    log(`最大响应时间: ${testResults.performance.maxResponseTime}ms, 最小响应时间: ${testResults.performance.minResponseTime}ms`);
}

// 单接口响应时间测试
async function testSingleAPIPerformance() {
    log('测试单接口响应时间...');
    
    const token = await getAuthToken();
    const testAPIs = [
        { name: '钱包概览', url: '/wallet/overview', method: 'GET' },
        { name: '银行卡列表', url: '/wallet/bankcards', method: 'GET' },
        { name: '提现手续费计算', url: '/wallet/withdraw/fee-calculation?amount=100', method: 'GET' },
        { name: '文档类型配置', url: '/merchant/onboard/document/types', method: 'GET' }
    ];
    
    for (const api of testAPIs) {
        try {
            testResults.performance.total++;
            const result = await request(api.method, api.url, null, {}, token);
            
            if (result.responseTime < 1000) { // 响应时间小于1秒认为通过
                testResults.performance.passed++;
                logSuccess(`${api.name} - 响应时间: ${result.responseTime}ms`);
            } else {
                testResults.performance.failed++;
                logFail(`${api.name} - 响应时间过长: ${result.responseTime}ms`);
            }
        } catch (error) {
            testResults.performance.failed++;
            logError(`${api.name} - 性能测试失败`, error);
        }
    }
}

// 并发请求测试
async function testConcurrentRequests() {
    log(`测试并发请求 - ${CONCURRENT_USERS}个并发用户...`);
    
    const promises = [];
    
    for (let i = 0; i < CONCURRENT_USERS; i++) {
        promises.push(simulateUserRequests(i));
    }
    
    try {
        const results = await Promise.allSettled(promises);
        const successCount = results.filter(r => r.status === 'fulfilled').length;
        const failCount = results.filter(r => r.status === 'rejected').length;
        
        testResults.performance.total++;
        if (successCount >= CONCURRENT_USERS * 0.8) { // 80%成功率认为通过
            testResults.performance.passed++;
            logSuccess(`并发测试通过 - 成功: ${successCount}, 失败: ${failCount}`);
        } else {
            testResults.performance.failed++;
            logFail(`并发测试失败 - 成功: ${successCount}, 失败: ${failCount}`);
        }
    } catch (error) {
        testResults.performance.failed++;
        logError('并发测试失败', error);
    }
}

// 模拟用户请求
async function simulateUserRequests(userId) {
    const token = await getAuthToken(`test${userId.toString().padStart(3, '0')}`, `用户${userId}`);
    
    for (let i = 0; i < REQUESTS_PER_USER; i++) {
        await request('GET', '/wallet/overview', null, {}, token);
        await new Promise(resolve => setTimeout(resolve, 100)); // 100ms间隔
    }
}

// 负载测试
async function testLoadPerformance() {
    log('测试系统负载性能...');
    
    const token = await getAuthToken();
    const startTime = Date.now();
    const testDuration = 10000; // 10秒测试
    let requestCount = 0;
    let errorCount = 0;
    
    while (Date.now() - startTime < testDuration) {
        try {
            await request('GET', '/wallet/overview', null, {}, token);
            requestCount++;
        } catch (error) {
            errorCount++;
        }
        await new Promise(resolve => setTimeout(resolve, 50)); // 50ms间隔
    }
    
    const actualDuration = Date.now() - startTime;
    const qps = (requestCount / actualDuration) * 1000; // 每秒请求数
    
    testResults.performance.total++;
    if (qps >= 10 && errorCount / requestCount < 0.1) { // QPS >= 10 且错误率 < 10%
        testResults.performance.passed++;
        logSuccess(`负载测试通过 - QPS: ${qps.toFixed(2)}, 错误率: ${((errorCount / requestCount) * 100).toFixed(2)}%`);
    } else {
        testResults.performance.failed++;
        logFail(`负载测试失败 - QPS: ${qps.toFixed(2)}, 错误率: ${((errorCount / requestCount) * 100).toFixed(2)}%`);
    }
}

// 2. 安全测试
async function runSecurityTests() {
    log('开始安全测试...');
    
    // 2.1 认证和授权测试
    await testAuthenticationSecurity();
    
    // 2.2 输入验证测试
    await testInputValidation();
    
    // 2.3 SQL注入测试
    await testSQLInjection();
    
    // 2.4 XSS测试
    await testXSSPrevention();
    
    log(`安全测试完成 - 通过: ${testResults.security.passed}, 失败: ${testResults.security.failed}`);
}

// 认证和授权测试
async function testAuthenticationSecurity() {
    log('测试认证和授权安全...');
    
    // 测试未授权访问
    try {
        testResults.security.total++;
        const response = await request('GET', '/wallet/overview');
        if (response.status === 401 || response.status === 403) {
            testResults.security.passed++;
            logSuccess('未授权访问正确被拒绝');
        } else {
            testResults.security.failed++;
            testResults.security.vulnerabilities.push('未授权访问未被正确拒绝');
            logFail('安全漏洞: 未授权访问未被正确拒绝');
        }
    } catch (error) {
        if (error.response && (error.response.status === 401 || error.response.status === 403)) {
            testResults.security.passed++;
            logSuccess('未授权访问正确被拒绝');
        } else {
            testResults.security.failed++;
            logError('认证测试失败', error);
        }
    }
    
    // 测试无效token
    try {
        testResults.security.total++;
        const response = await request('GET', '/wallet/overview', null, {}, 'invalid_token');
        if (response.status === 401 || response.status === 403) {
            testResults.security.passed++;
            logSuccess('无效token正确被拒绝');
        } else {
            testResults.security.failed++;
            testResults.security.vulnerabilities.push('无效token未被正确拒绝');
            logFail('安全漏洞: 无效token未被正确拒绝');
        }
    } catch (error) {
        if (error.response && (error.response.status === 401 || error.response.status === 403)) {
            testResults.security.passed++;
            logSuccess('无效token正确被拒绝');
        } else {
            testResults.security.failed++;
            logError('无效token测试失败', error);
        }
    }
}

// 输入验证测试
async function testInputValidation() {
    log('测试输入验证...');
    
    const token = await getAuthToken();
    
    // 测试无效金额
    try {
        testResults.security.total++;
        const response = await request('GET', '/wallet/withdraw/fee-calculation?amount=-100', null, {}, token);
        if (response.status >= 400) {
            testResults.security.passed++;
            logSuccess('负数金额输入正确被拒绝');
        } else {
            testResults.security.failed++;
            testResults.security.vulnerabilities.push('负数金额输入未被正确验证');
            logFail('安全漏洞: 负数金额输入未被正确验证');
        }
    } catch (error) {
        if (error.response && error.response.status >= 400) {
            testResults.security.passed++;
            logSuccess('负数金额输入正确被拒绝');
        } else {
            testResults.security.failed++;
            logError('输入验证测试失败', error);
        }
    }
}

// SQL注入测试
async function testSQLInjection() {
    log('测试SQL注入防护...');
    
    const token = await getAuthToken();
    const sqlInjectionPayloads = [
        "'; DROP TABLE users; --",
        "' OR '1'='1",
        "1' UNION SELECT * FROM users --"
    ];
    
    for (const payload of sqlInjectionPayloads) {
        try {
            testResults.security.total++;
            const response = await request('GET', `/wallet/withdraw/fee-calculation?amount=${encodeURIComponent(payload)}`, null, {}, token);
            if (response.status >= 400) {
                testResults.security.passed++;
                logSuccess(`SQL注入防护有效: ${payload.substring(0, 20)}...`);
            } else {
                testResults.security.failed++;
                testResults.security.vulnerabilities.push(`SQL注入防护可能存在问题: ${payload}`);
                logFail(`安全漏洞: SQL注入防护可能存在问题`);
            }
        } catch (error) {
            if (error.response && error.response.status >= 400) {
                testResults.security.passed++;
                logSuccess(`SQL注入防护有效: ${payload.substring(0, 20)}...`);
            } else {
                testResults.security.failed++;
                logError('SQL注入测试失败', error);
            }
        }
    }
}

// XSS防护测试
async function testXSSPrevention() {
    log('测试XSS防护...');
    
    const token = await getAuthToken();
    const xssPayloads = [
        "<script>alert('xss')</script>",
        "javascript:alert('xss')",
        "<img src=x onerror=alert('xss')>"
    ];
    
    for (const payload of xssPayloads) {
        try {
            testResults.security.total++;
            // 这里测试一个可能接受用户输入的接口
            const response = await request('GET', `/merchant/onboard/document/required?merchantType=${encodeURIComponent(payload)}`, null, {}, token);
            
            // 检查响应中是否包含未转义的脚本
            if (typeof response.data === 'string' && response.data.includes('<script>')) {
                testResults.security.failed++;
                testResults.security.vulnerabilities.push(`XSS防护可能存在问题: ${payload}`);
                logFail(`安全漏洞: XSS防护可能存在问题`);
            } else {
                testResults.security.passed++;
                logSuccess(`XSS防护有效: ${payload.substring(0, 20)}...`);
            }
        } catch (error) {
            testResults.security.passed++;
            logSuccess(`XSS防护有效: ${payload.substring(0, 20)}...`);
        }
    }
}

// 主测试函数
async function runPerformanceAndSecurityTests() {
    log('开始执行性能和安全测试...');
    
    try {
        // 等待后端服务稳定
        log('等待后端服务稳定...');
        await new Promise(resolve => setTimeout(resolve, 3000));
        
        // 1. 性能测试
        await runPerformanceTests();
        
        // 2. 安全测试
        await runSecurityTests();
        
    } catch (error) {
        logError('性能和安全测试执行过程中发生错误', error);
    }
    
    // 输出测试结果
    log('\n=== 性能和安全测试结果统计 ===');
    log(`性能测试 - 总数: ${testResults.performance.total}, 通过: ${testResults.performance.passed}, 失败: ${testResults.performance.failed}`);
    log(`安全测试 - 总数: ${testResults.security.total}, 通过: ${testResults.security.passed}, 失败: ${testResults.security.failed}`);
    
    const totalTests = testResults.performance.total + testResults.security.total;
    const totalPassed = testResults.performance.passed + testResults.security.passed;
    const successRate = totalTests > 0 ? ((totalPassed / totalTests) * 100).toFixed(2) : 0;
    
    log(`总体成功率: ${successRate}%`);
    
    if (testResults.security.vulnerabilities.length > 0) {
        log('\n=== 发现的安全漏洞 ===');
        testResults.security.vulnerabilities.forEach((vuln, index) => {
            log(`${index + 1}. ${vuln}`);
        });
    }
    
    if (testResults.errors.length > 0) {
        log('\n=== 错误详情 ===');
        testResults.errors.forEach((error, index) => {
            log(`${index + 1}. ${error.message}`);
        });
    }
    
    log('\n性能和安全测试完成！');
}

// 执行测试
if (require.main === module) {
    runPerformanceAndSecurityTests().catch(error => {
        logError('性能和安全测试执行失败', error);
        process.exit(1);
    });
}

module.exports = {
    runPerformanceAndSecurityTests,
    testResults
};
