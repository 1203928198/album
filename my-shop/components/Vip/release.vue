
<template>
    <view class="vip-popup-mask" v-if="BreakTimePicker" @click="closeBreakTimePicker">
        <view class="vip-popup" v-if="BreakTimePicker" @click.stop>
            <!-- 顶部金色背景 -->
            <view class="popup-top">
                <!-- 关闭按钮 -->
                <view class="close-btn" @click="closeBreakTimePicker">×</view>
                <!-- VIP标识 -->
                <view class="vip-popup-tag">
                    <text class="vip-popup-tag-text">{{ benefitConfig.tag || (isUpgrade ? '套餐升级' : 'VIP专属') }}</text>
                </view>
            </view>

            <!-- 白色内容区 -->
            <view class="popup-body">
                <!-- 标题 -->
                <view class="title">{{ displayTitle }}</view>
                <view class="subtitle">{{ displaySubtitle }}</view>

                <!-- 功能卡片 -->
                <view class="func-card">
                    <view class="func-icon-wrap">
                        <text class="vip-lite-icon vip-card-icon">{{ getIconSymbol(benefitConfig.card.icon) }}</text>
                    </view>
                    <view class="func-text">
                        <text class="func-title">{{ benefitConfig.card.title }}</text>
                        <text class="func-desc">{{ benefitConfig.card.desc }}</text>
                    </view>
                </view>

                <!-- 功能标签 -->
                <view class="tag-list">
                    <text class="tag-item" v-for="(tag, index) in benefitConfig.features" :key="index">{{ tag }}</text>
                </view>

                <!-- 权益卡片 -->
                <view class="benefit-card">
                    <view class="benefit-item" v-for="(item, index) in benefitConfig.benefits" :key="index">
                        <view class="benefit-icon-wrap">
                            <text class="vip-lite-icon vip-benefit-icon">{{ getIconSymbol(item.icon) }}</text>
                        </view>
                        <text class="benefit-text">{{ item.text }}</text>
                    </view>
                </view>

                <!-- 按钮 -->
                <view class="vip-btn" @click="getOpen">
                    <text>{{ benefitConfig.buttonText || (isUpgrade ? '立即升级套餐' : '立即开通VIP') }}</text>
                </view>

                <!-- 底部链接 -->
                <view class="more-link" @click="getOpen">{{ isUpgrade ? '查看更高级套餐 >' : '查看全部会员权益 >' }}</view>

                <!-- 次要动作（如「先去清理空间」）：仅配置了 action 的权益才展示 -->
                <view class="secondary-link" v-if="benefitConfig.action" @click="goSecondary">
                    {{ benefitConfig.action.text }}
                </view>
            </view>
        </view>
    </view>
</template>

<script>

// 权益配置映射
const BENEFIT_CONFIG_MAP = {
    // 发布商品
    '发布商品': {
        title: '开通VIP即可「发布」',
        subtitle: '发布到云相册，分享转发更轻松',
        card: { icon: 'cloud-upload-filled', title: '商品发布', desc: '一键上架商品' },
        features: ['存图文', '存商品', '存视频'],
        benefits: [
            { icon: 'gear-filled', text: '好管理' },
            { icon: 'search', text: '好查找' },
            { icon: 'paperplane-filled', text: '好分享' }
        ]
    },
    // 批量转存
    '批量转存': {
        title: '开通VIP即可「批量转存」',
        subtitle: '一键转存多个商品，效率提升10倍',
        card: { icon: 'folder-add-filled', title: '批量转存', desc: '高效管理商品' },
        features: ['批量选择', '快速转存', '自动分类'],
        benefits: [
            { icon: 'star-filled', text: '更高效' },
            { icon: 'list', text: '好整理' },
            { icon: 'download-filled', text: '存更多' }
        ]
    },
    // 自动保存
    '自动保存': {
        title: '开通VIP即可「自动保存」',
        subtitle: '自动同步商品，再也不怕遗漏',
        card: { icon: 'refresh', title: '自动保存', desc: '智能同步数据' },
        features: ['自动同步', '定时保存', '智能识别'],
        benefits: [
            { icon: 'gear-filled', text: '自动化' },
            { icon: 'locked-filled', text: '不遗漏' },
            { icon: 'calendar-filled', text: '省时间' }
        ]
    },
    // 以图搜图
    '以图搜图': {
        title: '开通VIP即可「以图搜图」',
        subtitle: '拍照即搜，精准找到同款商品',
        card: { icon: 'search', title: '以图搜图', desc: '拍照找同款' },
        features: ['拍照搜索', '精准匹配', '快速找货'],
        benefits: [
            { icon: 'camera-filled', text: '拍即搜' },
            { icon: 'eye-filled', text: '更精准' },
            { icon: 'checkbox-filled', text: '找同款' }
        ]
    },
    // 数据查看
    '数据查看': {
        title: '开通VIP即可「查看数据」',
        subtitle: '多维度数据分析，助力经营决策',
        card: { icon: 'bars', title: '数据分析', desc: '洞察经营状况' },
        features: ['销售统计', '趋势分析', '客户画像'],
        benefits: [
            { icon: 'eye-filled', text: '更直观' },
            { icon: 'arrow-up', text: '看趋势' },
            { icon: 'info-filled', text: '有洞察' }
        ]
    },
    // 推送动态
    '推送动态': {
        title: '开通VIP即可「推送动态」',
        subtitle: '一键推送商品动态给好友',
        card: { icon: 'notification-filled', title: '推送动态', desc: '触达更多客户' },
        features: ['商品推送', '好友通知', '批量发送'],
        benefits: [
            { icon: 'location-filled', text: '广传播' },
            { icon: 'personadd-filled', text: '触达多' },
            { icon: 'paperplane-filled', text: '更快速' }
        ]
    },
    // 相册网址
    '相册网址': {
        title: '开通VIP即可「获取网址」',
        subtitle: '生成专属相册链接，随时分享',
        card: { icon: 'link', title: '相册网址', desc: '专属分享链接' },
        features: ['生成链接', '一键分享', '永久有效'],
        benefits: [
            { icon: 'paperplane-filled', text: '易分享' },
            { icon: 'image-filled', text: '随处看' },
            { icon: 'star-filled', text: '永久用' }
        ]
    },
    // 聊天功能
    '聊天功能': {
        title: '开通VIP即可「在线聊天」',
        subtitle: '与买家实时沟通，提升成交率',
        card: { icon: 'chat-filled', title: '在线聊天', desc: '实时沟通买家' },
        features: ['实时消息', '快捷回复', '聊天记录'],
        benefits: [
            { icon: 'paperplane-filled', text: '秒回复' },
            { icon: 'hand-up-filled', text: '促成交' },
            { icon: 'compose', text: '有记录' }
        ]
    },
    // 支付开通
    '支付开通': {
        title: '开通VIP即可「收款」',
        subtitle: '开通支付收款，交易更便捷',
        card: { icon: 'wallet-filled', title: '在线收款', desc: '安全便捷支付' },
        features: ['在线收款', '安全支付', '账单管理'],
        benefits: [
            { icon: 'gift-filled', text: '收款快' },
            { icon: 'locked-filled', text: '更安全' },
            { icon: 'list', text: '账单清' }
        ]
    },
    /*
     * 云空间已满
     * 商品图片、视频、文案都占用云空间；满了以后上传/发布/转存/搬家都会被拦。
     * 这里不区分是否已是 VIP —— 已是 VIP 也会把套餐额度用完，
     * 所以 tag / buttonText / buttonUrl 走「扩容」口径，而不是「开通VIP」。
     */
    '云空间': {
        title: '云空间已满，扩容后可继续使用',
        subtitle: '商品图片、视频和文案都会占用云空间',
        tag: '云空间提醒',
        buttonText: '去扩容 / 升级空间',
        buttonUrl: '/subpages/storage/buy-storage',
        card: { icon: 'cloud-upload-filled', title: '云空间扩容', desc: '买扩容包或升级套餐' },
        features: ['存图片', '存视频', '存文案'],
        benefits: [
            { icon: 'cloud-upload-filled', text: '上传不中断' },
            { icon: 'gear-filled', text: '好管理' },
            { icon: 'paperplane-filled', text: '好分享' }
        ],
        // 次要动作：先清理再上传，避免用户被迫先付费
        action: { text: '先去清理空间 >', url: '/subpages/storage/cleanup' }
    }
};

// 默认配置
const DEFAULT_BENEFIT_CONFIG = {
    title: '开通VIP即可使用',
    subtitle: '开通会员享受更多权益',
    card: { icon: 'vip-filled', title: 'VIP特权', desc: '尊享会员服务' },
    features: ['更多功能', '专属服务', '优先体验'],
    benefits: [
        { icon: 'star-filled', text: '更优质' },
        { icon: 'gift-filled', text: '更超值' },
        { icon: 'medal-filled', text: '更尊享' }
    ]
};

export default {
    props: {
        title: {
            type: String,
            default: ''
        },
        description: {
            type: String,
            default: ''
        }
    },
    data() {
        return {
            BreakTimePicker:false,
            vip_dis:{
            currentPackageName:'普通用户'
            },
            // 存储后端返回的权益信息
            checkResult: null
        };
    },
    computed: {
        // 是否是升级场景（已是VIP但套餐不含该权益）
        isUpgrade() {
            return !!(this.checkResult && this.checkResult.isVip && !this.checkResult.hasBenefit);
        },
        // 显示标题：升级场景用"升级套餐"，非VIP用"开通VIP"
        displayTitle() {
            const config = this.benefitConfig;
            if (this.isUpgrade) {
                return config.title.replace('开通VIP', '升级套餐');
            }
            return config.title;
        },
        // 显示副标题：升级场景提示当前套餐
        displaySubtitle() {
            const config = this.benefitConfig;
            if (this.isUpgrade && this.checkResult.currentPackageName) {
                return '当前套餐「' + this.checkResult.currentPackageName + '」不含此功能，升级后即可使用';
            }
            return config.subtitle;
        },
        // 根据权益名称获取对应的配置
        benefitConfig() {
            const benefitName = this.checkResult?.benefitName || '';
            // 先尝试精确匹配
            if (BENEFIT_CONFIG_MAP[benefitName]) {
                return BENEFIT_CONFIG_MAP[benefitName];
            }
            // 尝试模糊匹配
            for (const key of Object.keys(BENEFIT_CONFIG_MAP)) {
                if (benefitName.includes(key) || key.includes(benefitName)) {
                    return BENEFIT_CONFIG_MAP[key];
                }
            }
            // 返回默认配置
            return DEFAULT_BENEFIT_CONFIG;
        }
    },
    onLoad() {
        this.getVip()
    },
    onShow(){
        this.getVip()
    },
    methods: {
        getIconSymbol(icon) {
            const iconMap = {
                'cloud-upload-filled': '☁️',
                'folder-add-filled': '📁',
                'refresh': '🔄',
                'search': '🔍',
                'bars': '📊',
                'notification-filled': '🔔',
                'link': '🔗',
                'chat-filled': '💬',
                'wallet-filled': '💳',
                'vip-filled': '👑',
                'gear-filled': '⚙️',
                'paperplane-filled': '📤',
                'star-filled': '⭐',
                'list': '☰',
                'download-filled': '⬇️',
                'locked-filled': '🔒',
                'calendar-filled': '📅',
                'camera-filled': '📷',
                'eye-filled': '👁',
                'checkbox-filled': '✓',
                'arrow-up': '↗',
                'info-filled': 'i',
                'location-filled': '📍',
                'personadd-filled': '+',
                'image-filled': '🖼',
                'hand-up-filled': '👍',
                'compose': '✎',
                'gift-filled': '🎁',
                'medal-filled': '🏅'
            };
            return iconMap[icon] || '⭐';
        },
        // 根据当前页面路径自动检查VIP权益
        // 后端通过 page_paths 配置控制哪些页面需要VIP检查
        async getVip() {
            try {
                // 获取当前页面路径
                const pages = getCurrentPages();
                if (!pages || pages.length === 0) {
                    console.warn('无法获取当前页面路径');
                    return true; // 无法获取路径时放行
                }
                const currentPage = pages[pages.length - 1];
                const pagePath = currentPage.route || currentPage.__route__;

                if (!pagePath) {
                    console.warn('当前页面路径为空');
                    return true;
                }

                console.log('自动检查VIP权益，页面路径:', pagePath);

                // 调用后端接口检查
                const res = await this.$get('/membership/check-page', { pagePath }, {
                    showLoading: false
                });

                if (res && res.code === 200 && res.data) {
                    this.checkResult = res.data;

                    // 未匹配到权益配置，不需要检查，直接放行
                    if (!res.data.matched) {
                        console.log('页面未配置权益检查，直接放行');
                        this.BreakTimePicker = false;
                        return true;
                    }

                    // shouldBlock=true 表示需要拦截并显示VIP弹窗
                    if (res.data.shouldBlock) {
                        console.log('需要VIP权益，显示弹窗');
                        this.BreakTimePicker = true;
                        return false;
                    } else {
                        console.log('已有VIP或权益已禁用，放行');
                        this.BreakTimePicker = false;
                        return true;
                    }
                } else {
                    // 接口异常时默认放行
                    console.warn('检查页面权益接口异常，默认放行');
                    this.BreakTimePicker = false;
                    return true;
                }
            } catch (e) {
                console.error('自动检查VIP权益失败:', e);
                // 异常时默认放行，避免影响用户体验
                this.BreakTimePicker = false;
                return true;
            }
        },

        async getconfig(benefitName){
            if (benefitName) {
                return await this.checkBenefit(benefitName);
            }
            return await this.getVip();
        },

        // 根据权益名称检查VIP权益
        async checkBenefit(benefitName) {
            try {
                const res = await this.$get('/membership/check-benefit', { benefitName }, {
                    showLoading: false
                });

                if (res && res.code === 200 && res.data) {
                    this.checkResult = res.data;

                    if (!res.data.matched) {
                        this.BreakTimePicker = false;
                        return true;
                    }

                    if (res.data.shouldBlock) {
                        console.log('需要VIP权益，显示弹窗，权益:', benefitName);
                        this.BreakTimePicker = true;
                        return false;
                    } else {
                        console.log('已有VIP权益或权益已禁用，放行，权益:', benefitName);
                        this.BreakTimePicker = false;
                        return true;
                    }
                } else {
                    this.BreakTimePicker = false;
                    return true;
                }
            } catch (e) {
                console.error('检查VIP权益失败:', e);
                this.BreakTimePicker = false;
                return true;
            }
        },

        // 手动显示指定权益的弹窗
        // @param {String} benefitName 权益名称
        // @param {Object} extra 可选，覆盖 checkResult 里的字段（如 { isVip: true }）
        showForBenefit(benefitName, extra) {
            // 设置 checkResult 以便 benefitConfig 计算属性能获取正确的配置
            this.checkResult = Object.assign({
                benefitName: benefitName
            }, extra && typeof extra === 'object' ? extra : {});
            this.BreakTimePicker = true;
        },

        closeBreakTimePicker(){
            this.BreakTimePicker=false
            // 触发关闭事件，让页面可以处理后续逻辑
            this.$emit('close')
        },
        getOpen(){
            // 权益自带跳转目标时优先用它（如云空间 → 扩容套餐页）
            const url = (this.benefitConfig && this.benefitConfig.buttonUrl) || '/subpages/mine/vipmember/vipmember';
            uni.navigateTo({
                url
            })
        },
        // 次要动作：例如云空间已满时先去清理，而不是必须先付费
        goSecondary() {
            const action = this.benefitConfig && this.benefitConfig.action;
            if (!action || !action.url) return;
            this.BreakTimePicker = false;
            uni.navigateTo({
                url: action.url
            })
        }
    },
}
</script>

<style lang="scss" scoped>
/* 遮罩 */
.vip-popup-mask {
    position: fixed;
    top: 0;
    left: 0;
    right: 0;
    bottom: 0;
    background: rgba(0, 0, 0, 0.55);
    z-index: 999;
    display: flex;
    align-items: center;
    justify-content: center;
    padding: 48rpx 40rpx calc(48rpx + env(safe-area-inset-bottom));
    box-sizing: border-box;
}

/* 弹窗 */
.vip-popup {
    position: relative;
    width: 100%;
    max-width: 640rpx;
    background: #fff;
    border-radius: 28rpx;
    z-index: 1000;
    overflow: hidden;
    box-shadow: 0 24rpx 64rpx rgba(0, 0, 0, 0.18);
}

/* 顶部金色背景 */
.popup-top {
    height: 120rpx;
    background: linear-gradient(135deg, #ffc107 0%, #ff9800 100%);
    position: relative;
    display: flex;
    align-items: center;
    justify-content: center;
}

/* 关闭按钮 */
.close-btn {
    position: absolute;
    left: 24rpx;
    top: 24rpx;
    width: 56rpx;
    height: 56rpx;
    background: rgba(255, 255, 255, 0.3);
    border-radius: 50%;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 40rpx;
    color: #fff;
    line-height: 1;
}

/* VIP标识 */
.vip-popup-tag {
    display: inline-flex;
    flex-direction: row;
    align-items: center;
    flex-wrap: nowrap;
    background: rgba(0, 0, 0, 0.15);
    padding: 10rpx 28rpx;
    border-radius: 30rpx;
    color: #fff;
    font-size: 28rpx;
    font-weight: 500;
}

.vip-lite-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    line-height: 1;
}

.vip-popup-tag .vip-fire-icon {
    margin-right: 8rpx;
    font-size: 28rpx;
}

.vip-card-icon {
    font-size: 48rpx;
}

.vip-benefit-icon,
.vip-btn-icon {
    font-size: 32rpx;
}

.vip-popup-tag-text {
    white-space: nowrap;
}

/* 白色内容区 */
.popup-body {
    padding: 32rpx 36rpx 40rpx;
}

/* 标题 */
.title {
    font-size: 38rpx;
    font-weight: bold;
    color: #333;
    text-align: center;
    margin-bottom: 12rpx;
}

.subtitle {
    font-size: 26rpx;
    color: #999;
    text-align: center;
    margin-bottom: 32rpx;
}

/* 功能卡片 */
.func-card {
    display: flex;
    flex-direction: row;
    align-items: center;
    justify-content: center;
    background: #fff;
    border-radius: 16rpx;
    padding: 28rpx 32rpx;
    margin-bottom: 20rpx;
    box-shadow: 0 4rpx 16rpx rgba(0, 0, 0, 0.08);
}

.func-icon-wrap {
    width: 80rpx;
    height: 80rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-right: 24rpx;
    flex-shrink: 0;
}

.func-text {
    display: flex;
    flex-direction: column;
}

.func-title {
    font-size: 30rpx;
    font-weight: bold;
    color: #333;
    margin-bottom: 6rpx;
}

.func-desc {
    font-size: 24rpx;
    color: #999;
}

/* 功能标签 */
.tag-list {
    display: flex;
    justify-content: center;
    gap: 16rpx;
    margin-bottom: 20rpx;
}

.tag-item {
    font-size: 24rpx;
    color: #666;
    padding: 8rpx 20rpx;
    border: 1rpx solid #ddd;
    border-radius: 20rpx;
}

/* 权益卡片 */
.benefit-card {
    display: flex;
    justify-content: space-around;
    background: #fff;
    border: 2rpx solid #eee;
    border-radius: 16rpx;
    padding: 28rpx 16rpx;
    margin-bottom: 32rpx;
}

.benefit-item {
    display: flex;
    flex-direction: column;
    align-items: center;
}

.benefit-icon-wrap {
    width: 56rpx;
    height: 56rpx;
    display: flex;
    align-items: center;
    justify-content: center;
    margin-bottom: 10rpx;
}

.benefit-text {
    font-size: 26rpx;
    color: #666;
}

/* VIP按钮 */
.vip-btn {
    display: flex;
    align-items: center;
    justify-content: center;
    gap: 10rpx;
    width: 100%;
    height: 96rpx;
    background: linear-gradient(135deg, #ffc107 0%, #ff9800 100%);
    border-radius: 48rpx;
    font-size: 32rpx;
    font-weight: bold;
    color: #5d4037;
}

/* 底部链接 */
.more-link {
    margin-top: 24rpx;
    text-align: center;
    font-size: 26rpx;
    color: #ff9800;
}

/* 次要动作：弱化展示，避免和主按钮抢注意力（如「先去清理空间 >」） */
.secondary-link {
    margin-top: 16rpx;
    text-align: center;
    font-size: 24rpx;
    color: #8a94a6;
    text-decoration: underline;
}
</style>
