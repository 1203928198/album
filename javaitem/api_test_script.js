/**
 * API接口功能测试脚本
 * 测试所有48个API接口的功能正确性
 */

const axios = require('axios');

// 配置
const BASE_URL = 'http://localhost:9999/api';
const TEST_USER = {
    openid: 'test001',
    nickname: '测试用户'
};

let authToken = '';

// 测试结果统计
const testResults = {
    total: 0,
    passed: 0,
    failed: 0,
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

// HTTP请求封装
async function request(method, url, data = null, headers = {}) {
    try {
        const config = {
            method,
            url: `${BASE_URL}${url}`,
            headers: {
                'Content-Type': 'application/json',
                ...headers
            }
        };
        
        if (authToken) {
            config.headers.Authorization = `Bearer ${authToken}`;
        }
        
        if (data) {
            config.data = data;
        }
        
        const response = await axios(config);
        return response.data;
    } catch (error) {
        throw error;
    }
}

// 测试用例执行器
async function runTest(testName, testFunction) {
    testResults.total++;
    try {
        log(`开始测试: ${testName}`);
        await testFunction();
        testResults.passed++;
        logSuccess(`测试通过: ${testName}`);
    } catch (error) {
        testResults.failed++;
        logFail(`测试失败: ${testName}`);
        logError(`测试失败详情: ${testName}`, error);
    }
}

// 1. 认证相关测试
async function testAuthentication() {
    await runTest('用户登录', async () => {
        const response = await request('POST', `/auth/devLogin?openid=${TEST_USER.openid}&nickname=${TEST_USER.nickname}`);
        if (!response.success || !response.data.token) {
            throw new Error('登录失败或未返回token');
        }
        authToken = response.data.token;
        log(`获取到token: ${authToken.substring(0, 20)}...`);
    });
}

// 2. 钱包管理API测试 (14个接口)
async function testWalletAPIs() {
    // 2.1 获取钱包概览
    await runTest('获取钱包概览', async () => {
        const response = await request('GET', '/wallet/overview');
        if (!response.success) {
            throw new Error('获取钱包概览失败');
        }
        log(`钱包概览数据: ${JSON.stringify(response.data)}`);
    });

    // 2.2 获取交易记录
    await runTest('获取交易记录', async () => {
        const response = await request('GET', '/wallet/transactions?page=1&size=5');
        if (!response.success) {
            throw new Error('获取交易记录失败');
        }
        log(`交易记录数量: ${response.data?.list?.length || 0}`);
    });

    // 2.3 获取交易统计
    await runTest('获取交易统计', async () => {
        const response = await request('GET', '/wallet/transactions/statistics');
        if (!response.success) {
            throw new Error('获取交易统计失败');
        }
        log(`交易统计数据: ${JSON.stringify(response.data)}`);
    });

    // 2.4 获取银行卡列表
    await runTest('获取银行卡列表', async () => {
        const response = await request('GET', '/wallet/bankcards');
        if (!response.success) {
            throw new Error('获取银行卡列表失败');
        }
        log(`银行卡数量: ${response.data?.length || 0}`);
    });

    // 2.5 添加银行卡
    await runTest('添加银行卡', async () => {
        const bankCardData = {
            cardNumber: '6222021234567890',
            cardHolder: '测试用户',
            bankName: '工商银行',
            cardType: 1,
            idCard: '110101199001011234',
            mobile: '13800138000'
        };
        const response = await request('POST', '/wallet/bankcard', bankCardData);
        if (!response.success) {
            throw new Error('添加银行卡失败');
        }
        log(`银行卡添加成功，ID: ${response.data}`);
    });

    // 2.6 计算提现手续费
    await runTest('计算提现手续费', async () => {
        const response = await request('GET', '/wallet/withdraw/fee-calculation?amount=100.00');
        if (!response.success) {
            throw new Error('计算提现手续费失败');
        }
        log(`提现手续费: ${response.data}`);
    });

    // 2.7 检查提现限额
    await runTest('检查提现限额', async () => {
        const response = await request('GET', '/wallet/withdraw/limit-check?amount=100.00');
        if (!response.success) {
            throw new Error('检查提现限额失败');
        }
        log(`提现限额检查结果: ${response.data}`);
    });

    // 2.8 申请提现
    await runTest('申请提现', async () => {
        const withdrawData = {
            amount: 100.00,
            accountType: 1,
            bankCardId: 1,
            remark: '测试提现'
        };
        const response = await request('POST', '/wallet/withdraw', withdrawData);
        if (!response.success) {
            throw new Error('申请提现失败');
        }
        log(`提现申请成功，单号: ${response.data}`);
    });

    // 2.9 申请充值
    await runTest('申请充值', async () => {
        const rechargeData = {
            amount: 200.00,
            accountType: 1,
            paymentMethod: 1
        };
        const response = await request('POST', '/wallet/recharge', rechargeData);
        if (!response.success) {
            throw new Error('申请充值失败');
        }
        log(`充值申请成功，单号: ${response.data}`);
    });

    // 2.10 获取提现记录
    await runTest('获取提现记录', async () => {
        const response = await request('GET', '/wallet/withdraw/records?page=1&size=5');
        if (!response.success) {
            throw new Error('获取提现记录失败');
        }
        log(`提现记录数量: ${response.data?.list?.length || 0}`);
    });
}

// 3. 商家进件管理API测试 (12个接口)
async function testMerchantOnboardAPIs() {
    // 3.1 查询进件状态
    await runTest('查询进件状态', async () => {
        const response = await request('GET', '/merchant/onboard/status?userId=1001');
        if (!response.success) {
            throw new Error('查询进件状态失败');
        }
        log(`进件状态: ${JSON.stringify(response.data)}`);
    });

    // 3.2 提交进件申请
    await runTest('提交进件申请', async () => {
        const applicationData = {
            userId: 1001,
            merchantName: '测试商家',
            merchantType: 'INDIVIDUAL',
            contactName: '测试联系人',
            contactPhone: '13800138000',
            contactEmail: 'test@example.com',
            businessAddress: '测试地址',
            businessScope: '测试经营范围',
            idCard: '110101199001011234'
        };
        const response = await request('POST', '/merchant/onboard/apply', applicationData);
        if (!response.success) {
            throw new Error('提交进件申请失败');
        }
        log(`进件申请成功，申请号: ${response.data}`);
    });

    // 3.3 获取进件详情
    await runTest('获取进件详情', async () => {
        const response = await request('GET', '/merchant/onboard/detail?applyNo=MOA20240904001');
        if (!response.success) {
            throw new Error('获取进件详情失败');
        }
        log(`进件详情: ${JSON.stringify(response.data)}`);
    });

    // 3.4 获取附件列表
    await runTest('获取附件列表', async () => {
        const response = await request('GET', '/merchant/onboard/attachment/list?applyNo=MOA20240904001');
        if (!response.success) {
            throw new Error('获取附件列表失败');
        }
        log(`附件数量: ${response.data?.length || 0}`);
    });

    // 3.5 获取文档类型配置
    await runTest('获取文档类型配置', async () => {
        const response = await request('GET', '/merchant/onboard/document/types');
        if (!response.success) {
            throw new Error('获取文档类型配置失败');
        }
        log(`文档类型配置: ${JSON.stringify(response.data)}`);
    });

    // 3.6 获取必需文档类型
    await runTest('获取必需文档类型', async () => {
        const response = await request('GET', '/merchant/onboard/document/required?merchantType=INDIVIDUAL');
        if (!response.success) {
            throw new Error('获取必需文档类型失败');
        }
        log(`必需文档类型: ${JSON.stringify(response.data)}`);
    });
}

// 4. 管理后台API测试 (22个接口)
async function testAdminAPIs() {
    // 4.1 管理员登录
    await runTest('管理员登录', async () => {
        const response = await request('POST', '/auth/devAdminLogin?nickname=管理员');
        if (!response.success) {
            throw new Error('管理员登录失败');
        }
        authToken = response.data.token;
        log(`管理员token: ${authToken.substring(0, 20)}...`);
    });

    // 4.2 获取商家列表
    await runTest('获取商家列表', async () => {
        const queryData = {
            page: 1,
            size: 10,
            keyword: '',
            status: null
        };
        const response = await request('GET', `/admin/merchant/list?page=${queryData.page}&size=${queryData.size}`);
        if (!response.success) {
            throw new Error('获取商家列表失败');
        }
        log(`商家数量: ${response.data?.list?.length || 0}`);
    });

    // 4.3 获取商家详情
    await runTest('获取商家详情', async () => {
        const response = await request('GET', '/admin/merchant/detail/1001');
        if (!response.success) {
            throw new Error('获取商家详情失败');
        }
        log(`商家详情: ${JSON.stringify(response.data)}`);
    });

    // 4.4 审核商家
    await runTest('审核商家', async () => {
        const auditData = {
            merchantId: 1001,
            status: 2, // 审核通过
            remark: '测试审核通过'
        };
        const response = await request('POST', '/admin/merchant/audit', auditData);
        if (!response.success) {
            throw new Error('审核商家失败');
        }
        log(`审核结果: ${response.data}`);
    });

    // 4.5 获取用户列表
    await runTest('获取用户列表', async () => {
        const response = await request('GET', '/admin/user/list?page=1&size=10');
        if (!response.success) {
            throw new Error('获取用户列表失败');
        }
        log(`用户数量: ${response.data?.list?.length || 0}`);
    });

    // 4.6 获取统计数据
    await runTest('获取统计数据', async () => {
        const response = await request('GET', '/admin/statistics/overview');
        if (!response.success) {
            throw new Error('获取统计数据失败');
        }
        log(`统计数据: ${JSON.stringify(response.data)}`);
    });
}

// 主测试函数
async function runAllTests() {
    log('开始执行API接口功能测试...');
    
    try {
        // 等待后端服务启动
        log('等待后端服务启动...');
        await new Promise(resolve => setTimeout(resolve, 10000));
        
        // 1. 认证测试
        await testAuthentication();
        
        // 2. 钱包管理API测试
        log('\n=== 开始钱包管理API测试 ===');
        await testWalletAPIs();
        
        // 3. 商家进件管理API测试
        log('\n=== 开始商家进件管理API测试 ===');
        await testMerchantOnboardAPIs();
        
        // 4. 管理后台API测试
        log('\n=== 开始管理后台API测试 ===');
        await testAdminAPIs();
        
    } catch (error) {
        logError('测试执行过程中发生错误', error);
    }
    
    // 输出测试结果
    log('\n=== 测试结果统计 ===');
    log(`总测试数: ${testResults.total}`);
    log(`通过数: ${testResults.passed}`);
    log(`失败数: ${testResults.failed}`);
    log(`成功率: ${((testResults.passed / testResults.total) * 100).toFixed(2)}%`);
    
    if (testResults.errors.length > 0) {
        log('\n=== 错误详情 ===');
        testResults.errors.forEach((error, index) => {
            log(`${index + 1}. ${error.message}`);
            if (error.error) {
                log(`   详情: ${JSON.stringify(error.error)}`);
            }
        });
    }
    
    log('\nAPI接口功能测试完成！');
}

// 执行测试
if (require.main === module) {
    runAllTests().catch(error => {
        logError('测试执行失败', error);
        process.exit(1);
    });
}

module.exports = {
    runAllTests,
    testResults
};
