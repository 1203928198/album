<template>
	<div class="setting-container">
		<el-card class="setting-card">
			<template #header>
				<div class="card-header">
					<span>系统设置</span>
				</div>
			</template>

			<el-tabs v-model="activeTab" type="border-card" @tab-click="handleTabClick">
				<el-tab-pane label="会员套餐" name="membership">
					<component :is="currentComponent" v-if="activeTab === 'membership'" />
				</el-tab-pane>

				<el-tab-pane label="会员拦截配置" name="intercept-popup">
					<component :is="currentComponent" v-if="activeTab === 'intercept-popup'" />
				</el-tab-pane>

				<el-tab-pane label="同步加速" name="sync-boost">
					<component :is="currentComponent" v-if="activeTab === 'sync-boost'" />
				</el-tab-pane>

				<el-tab-pane label="存储套餐" name="storagePackage">
					<component :is="currentComponent" v-if="activeTab === 'storagePackage'" />
				</el-tab-pane>

				<el-tab-pane label="推荐返佣设置" name="commission">
					<component :is="currentComponent" v-if="activeTab === 'commission'" />
				</el-tab-pane>

				<el-tab-pane label="支付服务商配置" name="payment-provider">
					<component :is="currentComponent" v-if="activeTab === 'payment-provider'" />
				</el-tab-pane>

				<el-tab-pane label="支付配置" name="payment-config">
					<component :is="currentComponent" v-if="activeTab === 'payment-config'" />
				</el-tab-pane>

				<el-tab-pane label="小程序配置" name="miniapp-config">
					<component :is="currentComponent" v-if="activeTab === 'miniapp-config'" />
				</el-tab-pane>

				<el-tab-pane label="APP推送开关" name="app-push-switches">
					<component :is="currentComponent" v-if="activeTab === 'app-push-switches'" />
				</el-tab-pane>

				<el-tab-pane label="汇付SDK配置" name="huifu-config">
					<component :is="currentComponent" v-if="activeTab === 'huifu-config'" />
				</el-tab-pane>
				
				<el-tab-pane label="收款码配置" name="payment-code">
					<component :is="currentComponent" v-if="activeTab === 'payment-code'" />
				</el-tab-pane>

				<el-tab-pane label="官网域名" name="domain">
					<component :is="currentComponent" v-if="activeTab === 'domain'" />
				</el-tab-pane>

				<el-tab-pane label="代理商购买设置" name="agent">
					<component :is="currentComponent" v-if="activeTab === 'agent'" />
				</el-tab-pane>

				<el-tab-pane label="管理员设置" name="admin">
					<component :is="currentComponent" v-if="activeTab === 'admin'" />
				</el-tab-pane>

				<el-tab-pane label="日志设置" name="log-config">
					<component :is="currentComponent" v-if="activeTab === 'log-config'" />
				</el-tab-pane>

				<el-tab-pane label="密码修改" name="password">
					<component :is="currentComponent" v-if="activeTab === 'password'" />
				</el-tab-pane>

				<!-- 2026-10-21 文案调整：页签由「官网配置」改为「Web端配置」。
					只改展示文案，name（official-website）保持不变 —— 它是路由 /setting/official-website
					与 componentMap 的键，改动会导致旧链接失效、页签点不开。 -->
				<el-tab-pane label="Web端配置" name="official-website">
					<component :is="currentComponent" v-if="activeTab === 'official-website'" />
				</el-tab-pane>
				
				<el-tab-pane label="自动回复设置" name="auto-reply">
					<component :is="currentComponent" v-if="activeTab === 'auto-reply'"></component>
				</el-tab-pane>

				<el-tab-pane label="订单配置" name="order-config">
					<component :is="currentComponent" v-if="activeTab === 'order-config'" />
				</el-tab-pane>

				<el-tab-pane label="订单实名API" name="order-identity-api">
					<component :is="currentComponent" v-if="activeTab === 'order-identity-api'" />
				</el-tab-pane>

				<el-tab-pane label="商品自动转存" name="product-autosync">
					<component :is="currentComponent" v-if="activeTab === 'product-autosync'" />
				</el-tab-pane>
				<el-tab-pane label="正则匹配设置" name="text-regex-config">
					<component :is="currentComponent" v-if="activeTab === 'text-regex-config'" />
				</el-tab-pane>
				<el-tab-pane label="功能入口开关" name="feature-entries"><component :is="currentComponent" v-if="activeTab === 'feature-entries'" /></el-tab-pane>
				<el-tab-pane label="服务健康" name="service-health"><component :is="currentComponent" v-if="activeTab === 'service-health'" /></el-tab-pane>
<!--				<el-tab-pane label="短信配置" name="passeagesetting">
					<component :is="currentComponent" v-if="activeTab === 'passeagesetting'"></component>
				</el-tab-pane>-->
			</el-tabs>
		</el-card>
	</div>
</template>

<script setup>
	import {
		ref,
		shallowRef,
		computed,
		onMounted,
		watch
	} from 'vue'
	import {
		useRoute,
		useRouter
	} from 'vue-router'

	// 导入所有子组件
	import MembershipComponent from './membership/index.vue'
	import InterceptPopupComponent from './intercept-popup/index.vue'
	import SyncBoostComponent from './sync-boost/index.vue'
	import CommissionComponent from './commission/index.vue'
	import PaymentProviderComponent from './payment-provider/index.vue'
	import PaymentConfigComponent from './payment-config/index.vue'
	import MiniappConfigComponent from './miniapp-config/index.vue'
	import AppPushSwitchesComponent from './app-push-switches/index.vue'
	import HuifuConfigComponent from './huifu-config/index.vue'
	import DomainComponent from './website-domain/index.vue'
	import AgentComponent from './agent/index.vue'
	import AdminComponent from './admin/index.vue'
	import PasswordComponent from './password/index.vue'
	import LogConfigComponent from './log-config/index.vue'
	import OfficialWebsite from "./official-website/index.vue"
	import AutoReply from "./auto-reply/index.vue"
	import PasseageSetting from "./passeagesetting/index.vue"
	import StoragePackageComponent from "./storagePackage/index.vue"
	import OrderConfigComponent from "./order-config/index.vue"
	import OrderIdentityApiComponent from "./order-identity-api/index.vue"
	import PaymentCodeComponent from "./payment-code/index.vue"
	import ProductAutosync from "./product-autosync/index.vue"
	import TextRegexConfig from "./text-regex-config/index.vue"
	import FeatureEntries from "./feature-entries/index.vue"
	import ServiceHealth from "./service-health/index.vue"

	const route = useRoute()
	const router = useRouter()

	// 活动标签页
	const activeTab = ref('membership')

	// 组件映射
	const componentMap = {
		'membership': MembershipComponent,
		'intercept-popup': InterceptPopupComponent,
		'sync-boost': SyncBoostComponent,
		'commission': CommissionComponent,
		'payment-provider': PaymentProviderComponent,
		'payment-config': PaymentConfigComponent,
		'miniapp-config': MiniappConfigComponent,
		'app-push-switches': AppPushSwitchesComponent,
		'huifu-config': HuifuConfigComponent,
		'domain': DomainComponent,
		'agent': AgentComponent,
		'admin': AdminComponent,
		'password': PasswordComponent,
		'log-config': LogConfigComponent,
		'official-website': OfficialWebsite,
		"auto-reply": AutoReply,
		"passeagesetting": PasseageSetting,
		"storagePackage": StoragePackageComponent,
		"order-config": OrderConfigComponent,
		"order-identity-api": OrderIdentityApiComponent,
		"payment-code": PaymentCodeComponent,
		"product-autosync": ProductAutosync,
		"text-regex-config": TextRegexConfig,
		"feature-entries": FeatureEntries,
		"service-health": ServiceHealth,
	}

	// 当前显示的组件
	const currentComponent = computed(() => {
		return componentMap[activeTab.value] || null
	})

	// 处理标签页点击
	const handleTabClick = (tab) => {
		// 使用 tab.paneName 获取点击的 tab 名称，而不是 activeTab.value
		// 因为 @tab-click 触发时 v-model 还未更新
		router.push({
			path: `/setting/${tab.paneName}`
		})
	}

	// 监听路由变化，同步选项卡
	watch(() => route.path, (newPath) => {
		const pathMatch = newPath.match(/\/setting\/(.+)/)
		if (pathMatch && pathMatch[1]) {
			activeTab.value = pathMatch[1]
		}
	})

	// 组件挂载时，根据当前路由设置活动标签
	onMounted(() => {
		const pathMatch = route.path.match(/\/setting\/(.+)/)
		if (pathMatch && pathMatch[1]) {
			activeTab.value = pathMatch[1]
		}
	})
</script>

<style scoped>
	.setting-container {
		padding: 20px;
	}

	.setting-card {
		min-height: calc(100vh - 120px);
	}

	.card-header {
		display: flex;
		justify-content: space-between;
		align-items: center;
		font-weight: bold;
	}

	:deep(.el-tabs__item) {
		font-size: 14px;
		padding: 0 15px;
		height: 40px;
		line-height: 40px;
	}

	:deep(.el-tabs__content) {
		padding: 20px;
		height: calc(100vh - 240px);
		overflow-y: auto;
	}
</style>
