// 银行卡名称由现有绑定接口提供；这里只选择随包展示资源，不参与银行卡识别。
export const DEFAULT_BANK_ICON = '/subpages/mywallet/static/bank-icons/default.png';

const bankIcons = {
    '工商银行': 'icbc',
    '中国工商银行': 'icbc',
    '建设银行': 'ccb',
    '中国建设银行': 'ccb',
    '农业银行': 'abc',
    '中国农业银行': 'abc',
    '中国银行': 'boc',
    '招商银行': 'cmb',
    '交通银行': 'bcm'
};

export function resolveBankIcon(bankName) {
    const name = typeof bankName === 'string' ? bankName.trim() : '';
    const icon = Object.prototype.hasOwnProperty.call(bankIcons, name) ? bankIcons[name] : null;
    return icon ? `/subpages/mywallet/static/bank-icons/${icon}.png` : DEFAULT_BANK_ICON;
}
