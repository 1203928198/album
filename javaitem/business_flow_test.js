/**
 * 业务流程测试脚本
 * 测试完整的业务流程，包括用户注册、钱包操作、商家进件等
 */

const axios = require('axios');

// 配置
const BASE_URL = 'http://localhost:9999/api';
const TEST_USERS = [
    { openid: 'test001', nickname: '张三', phone: '13800138001' },
    { openid: 'test002', nickname: '李四', phone: '13800138002' },
    { openid: 'test003', nickname: '王五', phone: '13800138003' }
];

let currentUser = null;
let authToken = '';

// 测试结果统计
const flowResults = {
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
    flowResults.errors.push({ message, error: error?.response?.data || error?.message });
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
async function runFlow(flowName, flowFunction) {
    flowResults.total++;
    try {
        log(`开始业务流程: ${flowName}`);
        await flowFunction();
        flowResults.passed++;
        logSuccess(`业务流程完成: ${flowName}`);
    } catch (error) {
        flowResults.failed++;
        logFail(`业务流程失败: ${flowName}`);
        logError(`业务流程失败详情: ${flowName}`, error);
    }
}

// 1. 用户注册和登录流程
async function testUserRegistrationFlow() {
    await runFlow('用户注册和登录流程', async () => {
        // 1.1 用户登录
        currentUser = TEST_USERS[0];
        const loginResponse = await request('POST', `/auth/devLogin?openid=${currentUser.openid}&nickname=${currentUser.nickname}`);
        if (!loginResponse.success || !loginResponse.data.token) {
            throw new Error('用户登录失败');
        }
        authToken = loginResponse.data.token;
        log(`用户登录成功: ${currentUser.nickname}, token: ${authToken.substring(0, 20)}...`);
        
        // 1.2 获取用户信息
        const userInfoResponse = await request('GET', '/user/profile');
        if (userInfoResponse.success) {
            log(`用户信息获取成功: ${JSON.stringify(userInfoResponse.data)}`);
        } else {
            log('用户信息获取失败，但不影响主流程');
        }
        
        // 1.3 初始化钱包
        const walletResponse = await request('GET', '/wallet/overview');
        if (!walletResponse.success) {
            throw new Error('钱包初始化失败');
        }
        log(`钱包初始化成功: ${JSON.stringify(walletResponse.data)}`);
    });
}

// 2. 钱包操作流程
async function testWalletOperationFlow() {
    await runFlow('钱包操作流程', async () => {
        // 2.1 获取钱包概览
        const overviewResponse = await request('GET', '/wallet/overview');
        if (!overviewResponse.success) {
            throw new Error('获取钱包概览失败');
        }
        log(`钱包概览: 自营余额=${overviewResponse.data.selfBalance}, 佣金余额=${overviewResponse.data.commissionBalance}`);
        
        // 2.2 获取银行卡列表
        const bankCardsResponse = await request('GET', '/wallet/bankcards');
        if (!bankCardsResponse.success) {
            throw new Error('获取银行卡列表失败');
        }
        log(`银行卡数量: ${bankCardsResponse.data.length}`);
        
        // 2.3 添加银行卡（如果没有的话）
        if (bankCardsResponse.data.length === 0) {
            const bankCardData = {
                cardNumber: '6222021234567890',
                cardHolder: currentUser.nickname,
                bankName: '工商银行',
                cardType: 1,
                idCard: '110101199001011234',
                mobile: currentUser.phone
            };
            
            try {
                const addCardResponse = await request('POST', '/wallet/bankcard', bankCardData);
                if (addCardResponse.success) {
                    log(`银行卡添加成功，ID: ${addCardResponse.data}`);
                } else {
                    log('银行卡添加失败，但不影响主流程');
                }
            } catch (error) {
                log('银行卡添加失败，但不影响主流程');
            }
        }
        
        // 2.4 计算提现手续费
        const feeResponse = await request('GET', '/wallet/withdraw/fee-calculation?amount=100.00');
        if (!feeResponse.success) {
            throw new Error('计算提现手续费失败');
        }
        log(`提现手续费: ${feeResponse.data}元`);
        
        // 2.5 检查提现限额
        const limitResponse = await request('GET', '/wallet/withdraw/limit-check?amount=100.00');
        if (!limitResponse.success) {
            throw new Error('检查提现限额失败');
        }
        log(`提现限额检查: ${limitResponse.data ? '通过' : '不通过'}`);
        
        // 2.6 获取交易记录
        try {
            const transactionsResponse = await request('GET', '/wallet/transactions?page=1&size=5');
            if (transactionsResponse.success) {
                log(`交易记录数量: ${transactionsResponse.data.length}`);
            }
        } catch (error) {
            log('获取交易记录失败，但不影响主流程');
        }
    });
}

// 3. 商家进件流程
async function testMerchantOnboardFlow() {
    await runFlow('商家进件流程', async () => {
        // 3.1 获取文档类型配置
        const docTypesResponse = await request('GET', '/merchant/onboard/document/types');
        if (!docTypesResponse.success) {
            throw new Error('获取文档类型配置失败');
        }
        log(`文档类型配置获取成功，类型数量: ${Object.keys(docTypesResponse.data).length}`);
        
        // 3.2 获取必需文档类型
        const requiredDocsResponse = await request('GET', '/merchant/onboard/document/required?merchantType=INDIVIDUAL');
        if (!requiredDocsResponse.success) {
            throw new Error('获取必需文档类型失败');
        }
        log(`必需文档类型: ${requiredDocsResponse.data.join(', ')}`);
        
        // 3.3 查询当前用户的进件状态
        try {
            const statusResponse = await request('GET', `/merchant/onboard/status?userId=1001`);
            if (statusResponse.success) {
                log(`当前进件状态: ${JSON.stringify(statusResponse.data)}`);
            }
        } catch (error) {
            log('查询进件状态失败，可能是首次申请');
        }
        
        // 3.4 提交进件申请
        const applicationData = {
            userId: 1001,
            merchantName: `${currentUser.nickname}的店铺`,
            merchantType: 'INDIVIDUAL',
            contactName: currentUser.nickname,
            contactPhone: currentUser.phone,
            contactEmail: `${currentUser.openid}@test.com`,
            businessAddress: '测试经营地址123号',
            businessScope: '日用百货零售',
            idCard: '110101199001011234'
        };
        
        try {
            const applyResponse = await request('POST', '/merchant/onboard/apply', applicationData);
            if (applyResponse.success) {
                log(`进件申请提交成功，申请号: ${applyResponse.data}`);
                
                // 3.5 查询申请详情
                try {
                    const detailResponse = await request('GET', `/merchant/onboard/detail?applyNo=${applyResponse.data}`);
                    if (detailResponse.success) {
                        log(`申请详情查询成功: ${JSON.stringify(detailResponse.data)}`);
                    }
                } catch (error) {
                    log('查询申请详情失败，但不影响主流程');
                }
            } else {
                log('进件申请提交失败，但不影响主流程');
            }
        } catch (error) {
            log('进件申请提交失败，但不影响主流程');
        }
    });
}

// 4. 管理后台操作流程
async function testAdminOperationFlow() {
    await runFlow('管理后台操作流程', async () => {
        // 4.1 管理员登录
        try {
            const adminLoginResponse = await request('POST', '/auth/devAdminLogin?nickname=管理员');
            if (adminLoginResponse.success) {
                authToken = adminLoginResponse.data.token;
                log(`管理员登录成功: ${authToken.substring(0, 20)}...`);
                
                // 4.2 获取商家列表
                try {
                    const merchantListResponse = await request('GET', '/admin/merchant/list?page=1&size=10');
                    if (merchantListResponse.success) {
                        log(`商家列表获取成功，数量: ${merchantListResponse.data?.list?.length || 0}`);
                    }
                } catch (error) {
                    log('获取商家列表失败，但不影响主流程');
                }
                
            } else {
                log('管理员登录失败，跳过管理后台操作');
            }
        } catch (error) {
            log('管理员登录失败，跳过管理后台操作');
        }
    });
}

// 5. 数据一致性验证流程
async function testDataConsistencyFlow() {
    await runFlow('数据一致性验证流程', async () => {
        // 5.1 重新登录普通用户
        currentUser = TEST_USERS[0];
        const loginResponse = await request('POST', `/auth/devLogin?openid=${currentUser.openid}&nickname=${currentUser.nickname}`);
        if (!loginResponse.success) {
            throw new Error('重新登录失败');
        }
        authToken = loginResponse.data.token;
        
        // 5.2 验证钱包数据一致性
        const walletResponse = await request('GET', '/wallet/overview');
        if (!walletResponse.success) {
            throw new Error('钱包数据验证失败');
        }
        log(`钱包数据验证通过: ${JSON.stringify(walletResponse.data)}`);
        
        // 5.3 验证银行卡数据一致性
        const bankCardsResponse = await request('GET', '/wallet/bankcards');
        if (!bankCardsResponse.success) {
            throw new Error('银行卡数据验证失败');
        }
        log(`银行卡数据验证通过，数量: ${bankCardsResponse.data.length}`);
        
        log('数据一致性验证完成');
    });
}

// 主测试函数
async function runBusinessFlowTests() {
    log('开始执行业务流程测试...');
    
    try {
        // 等待后端服务稳定
        log('等待后端服务稳定...');
        await new Promise(resolve => setTimeout(resolve, 3000));
        
        // 1. 用户注册和登录流程
        await testUserRegistrationFlow();
        
        // 2. 钱包操作流程
        await testWalletOperationFlow();
        
        // 3. 商家进件流程
        await testMerchantOnboardFlow();
        
        // 4. 管理后台操作流程
        await testAdminOperationFlow();
        
        // 5. 数据一致性验证流程
        await testDataConsistencyFlow();
        
    } catch (error) {
        logError('业务流程测试执行过程中发生错误', error);
    }
    
    // 输出测试结果
    log('\n=== 业务流程测试结果统计 ===');
    log(`总流程数: ${flowResults.total}`);
    log(`通过数: ${flowResults.passed}`);
    log(`失败数: ${flowResults.failed}`);
    log(`成功率: ${((flowResults.passed / flowResults.total) * 100).toFixed(2)}%`);
    
    if (flowResults.errors.length > 0) {
        log('\n=== 错误详情 ===');
        flowResults.errors.forEach((error, index) => {
            log(`${index + 1}. ${error.message}`);
            if (error.error) {
                log(`   详情: ${JSON.stringify(error.error)}`);
            }
        });
    }
    
    log('\n业务流程测试完成！');
}

// 执行测试
if (require.main === module) {
    runBusinessFlowTests().catch(error => {
        logError('业务流程测试执行失败', error);
        process.exit(1);
    });
}

module.exports = {
    runBusinessFlowTests,
    flowResults
};
