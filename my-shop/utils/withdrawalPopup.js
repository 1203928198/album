// 查询不记展示；系统弹窗成功展示并关闭后才发送回执。
export async function showWithdrawalPopup(page, accountType) {
    try {
        const res = await page.$get('/wallet/withdraw/instructions/popup', { accountType }, { showLoading: false });
        if (res.code !== 200 || !res.data) throw new Error(res.message || '加载提现说明失败');
        const { content, showPopup } = res.data;
        if (!showPopup || typeof content !== 'string' || !content.trim()) return;
        await new Promise((resolve, reject) => {
            uni.showModal({ title: '提现说明', content, showCancel: false, confirmText: '我知道了', success: resolve, fail: reject });
        });
        const receipt = await page.$post('/wallet/withdraw/instructions/shown', { accountType }, { showLoading: false });
        if (receipt.code !== 200) throw new Error(receipt.message || '记录提现说明展示失败');
    } catch (error) {
        console.error('提现说明展示或回执失败:', error);
        uni.showToast({ title: '提现说明加载或记录失败', icon: 'none' });
    }
}
