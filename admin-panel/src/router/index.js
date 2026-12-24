import {
	createRouter,
	createWebHashHistory,
	RouterView
} from 'vue-router';
import Layout from '../layout/index.vue';
import {
	ElMessage
} from 'element-plus';
import {
	h
} from 'vue';

// 引入现有的组件作为临时替代
const Dashboard = () => import('../views/dashboard/index.vue');

// 创建一个只渲染router-view的组件（Vue3 中必须传 RouterView 组件而非字符串 'router-view'）
const RouterViewComponent = {
	render() {
		return h(RouterView)
	}
}

const routes = [{
	path: '/',
	redirect: '/ocr-stats',
},
	{
		path: '/',
		component: Layout,
		children: [{
			path: 'dashboard',
			name: 'Dashboard',
			component: RouterViewComponent,
			redirect: '/dashboard/overview',
			meta: {
				title: '数据统计',
				icon: 'Odometer'
			},
			children: [{
				path: 'overview',
				name: 'DashboardOverview',
				component: Dashboard,
				meta: {
					title: '经营概览'
				}
			},
			{
				path: 'hot-products',
				name: 'DashboardHotProducts',
				component: () => import('../views/dashboard/hotProducts.vue'),
				meta: {
					title: '热销商品'
				}
			},
			{
				path: 'deal-users',
				name: 'DashboardDealUsers',
				component: () => import('../views/dashboard/dealUsers.vue'),
				meta: {
					title: '交易用户'
				}
			}]
		},
		{
			path: 'user',
			name: 'User',
			component: () => import("../views/user/index.vue"),
			meta: {
				title: '用户管理',
				icon: 'User'
			},
			redirect: '/user/list',
			children: [{
				path: 'list',
				name: 'UserList',
				component: () => import('../views/user/list/index.vue'),
				meta: {
					title: '用户列表'
				}
			},
			{
				path: 'merchant',
				name: 'Merchant',
				component: () => import('../views/user/merchant/index.vue'),
				meta: {
					title: '商家管理'
				}
			},
		{
			path: 'agent',
			name: 'Agent',
			component: () => import('../views/user/agent/index.vue'),
			meta: {
				title: '代理商管理'
			}
		},
		{
			path: 'member',
			name: 'MemberUser',
			component: () => import('../views/user/member/index.vue'),
			meta: {
				title: '会员云空间'
			}
		},
		{
			path: 'relation',
			name: 'RelationList',
			component: () => import('../views/user/relation/index.vue'),
			meta: {
				title: '关系列表'
			}
		},
		{
			path: 'business',
			name: 'Business',
			component: () => import('../views/user/merchant-onboard/index.vue'),
			meta: {
				title: '商家申请审核'
			}
		},
		{
			path: 'merchant-onboard',
			name: 'MerchantOnboard',
			component: () => import('../views/user/merchant-onboard/index.vue'),
			meta: {
				title: '汇付进件商户'
			}
		}]
	},
			{
				path: 'user/profile',
				name: 'UserProfile',
				component: () => import('../views/user/profile/index.vue'),
				meta: {
					title: '个人信息'
				},
				hidden: true
			},
			{
				path: 'product',
				name: 'Product',
				component: () => import('../views/product/index.vue'),
				meta: {
					title: '商品管理',
					icon: 'ShoppingBag'
				}
			},
		{
			path: "order",
			name: "Order",
			meta: {
				title: "订单管理",
				icon: "ShoppingCart"
			},
			component: () => import("../views/order/index.vue"),
			redirect: "/order/list",
			children: [{
				path: 'list',
				name: 'OrderList',
				component: () => import('../views/order/list/index.vue'),
				meta: {
					title: '订单列表'
				}
			},
			{
				path: 'complaint',
				name: 'OrderComplaint',
				component: () => import('../views/order/complaint/index.vue'),
				meta: {
					title: '订单投诉'
				},
				hidden: true
			},
			{
				path: 'review',
				name: 'OrderReview',
				component: () => import('../views/order/review/index.vue'),
				meta: {
					title: '评价管理'
				},
				hidden: true
			},
			{
				path: 'refund',
				name: 'OrderRefund',
				component: () => import('../views/order/refund/index.vue'),
				meta: {
					title: '退款管理'
				}
			},
			{
				path: 'intervention',
				name: 'OrderIntervention',
				component: () => import('../views/order/intervention/index.vue'),
				meta: {
					title: '介入管理'
				}
			}]
		},
			{
				path: 'finance',
				name: 'Finance',
				component: () => import('../views/finance/index.vue'),
				meta: {
					title: '财务管理',
					icon: 'Money'
				},
				redirect: '/finance/transaction',
				children: [{
					path: 'transaction',
					name: 'Transaction',
					hidden: true,
					component: () => import('../views/finance/transaction/index.vue'),
					meta: {
						title: '交易记录'
					}
				},
					{
						path: 'self-income-detail',
						name: 'SelfIncomeDetail',
						component: () => import('../views/finance/self-income-detail/index.vue'),
						meta: {
							title: '自营收入明细'
						}
					},
					{
						path: 'withdrawal',
						name: 'Withdrawal',
						component: () => import('../views/finance/withdrawal/index.vue'),
						meta: {
							title: '自营收入'
						}
					},
					{
						path: '619',
						name: 'CommissionIncome', // 语义化命名
						component: () => import('../views/finance/619/index.vue'),
						meta: {
							title: '佣金收入'
						}
					},
					{
						path: 'commission-withdrawal',
						name: 'CommissionWithdrawal',
						component: () => import('../views/finance/commission-withdrawal/index.vue'),
						meta: {
							title: '佣金提现'
						},
					},
					{
						path: 'withdraw-instructions',
						name: 'WithdrawInstructions',
						component: () => import('../views/finance/withdraw-instructions/index.vue'),
						meta: {
							title: '提现说明配置'
						}
					},
					{
						path: 'daily-statement',
						name: 'DailyStatement',
						component: () => import('../views/statement/dailyStatement/index.vue'),
						meta: {
							title: '自营对账单'
						}
					},
					{
						path: 'payment-info',
						name: 'PaymentInfo',
						component: () => import('../views/finance/payment-info/index.vue'),
						meta: {
							title: '支付信息'
						}
					},
				]
			},
	{
		path: "notice",
		name: "Notice",
		component: () => import("../views/notice/index.vue"),
		meta: {
			title: "公告发布",
			icon: "BellFilled"
		}
	},
		{
			path: 'message',
			name: 'Message',
			component: () => import('../views/message/index.vue'),
			meta: {
				title: '消息管理',
				icon: 'ChatDotRound'
			},
			redirect: '/message/chat',
			children: [{
				path: 'chat',
				name: 'Chat',
				component: () => import('../views/message/chat/index.vue'),
				meta: {
					title: '用户聊天'
				}
			},
			{
				path: 'chat-records',
				name: 'ChatRecords',
				component: () => import('../views/message/chat-records/index.vue'),
				meta: {
					title: '聊天记录查询'
				}
			},
			{
				path: 'notification',
				name: 'Notification',
				component: () => import('../views/message/notification/index.vue'),
				meta: {
					title: '系统消息'
				}
			}]
		},
			{
				path: 'setting',
				name: 'Setting',
				component: () => import('../views/setting/index.vue'),
				meta: {
					title: '系统设置',
					icon: 'Setting'
				},
				redirect: '/setting/membership',
				children: [
					{
						path: 'membership',
						name: 'Membership',
						component: () => import('../views/setting/membership/index.vue'),
						meta: {
							title: '会员套餐'
						},
						hidden: true
					},
					{
						path: 'intercept-popup',
						name: 'InterceptPopup',
						component: () => import('../views/setting/intercept-popup/index.vue'),
						meta: {
							title: '会员拦截配置'
						},
						hidden: true
					},
					{
						path: 'sync-boost',
						name: 'SyncBoost',
						component: () => import('../views/setting/sync-boost/index.vue'),
						meta: {
							title: '同步加速'
						},
						hidden: true
					},
					{
						path: 'commission',
						name: 'Commission',
						component: () => import('../views/setting/commission/index.vue'),
						meta: {
							title: '推荐返佣设置'
						},
						hidden: true
					},
					{
						path: 'payment-provider',
						name: 'PaymentProvider',
						component: () => import('../views/setting/payment-provider/index.vue'),
						meta: {
							title: '支付服务商配置'
						},
						hidden: true
					},
					{
						path: 'payment-config',
						name: 'PaymentConfig',
						component: () => import('../views/setting/payment-config/index.vue'),
						meta: {
							title: '支付配置'
						},
						hidden: true
					},
					{
						path: 'miniapp-config',
						name: 'MiniappConfig',
						component: () => import('../views/setting/miniapp-config/index.vue'),
						meta: {
							title: '小程序配置'
						},
						hidden: true
					},
					{
						path: 'huifu-config',
						name: 'HuifuConfig',
						component: () => import('../views/setting/huifu-config/index.vue'),
						meta: {
							title: '汇付SDK配置'
						},
						hidden: true
					},
					{
						path: 'auto-reply',
						name: 'AutoReply',
						component: () => import('../views/setting/auto-reply/index.vue'),
						meta: {
							title: '自动回复'
						},
						hidden: true
					},{
						path: 'official-website',
						name: 'OfficialWebsite',
						component: () => import('../views/setting/official-website/index.vue'),
						meta: {
							title: '官网域名'
						},
						hidden: true
					},
					{
						path: 'domain',
						name: 'Domain',
						component: () => import('../views/setting/website-domain/index.vue'),
						meta: {
							title: '官网域名'
						},
						hidden: true
					},
					{
						path: 'website-config',
						name: 'WebsiteConfig',
						component: () => import('../views/setting/website-config/index.vue'),
						meta: {
							title: '网站配置'
						},
						hidden: true
					},
					{
						path: 'agent',
						name: 'SettingAgent',
						component: () => import('../views/setting/agent/index.vue'),
						meta: {
							title: '代理商购买设置'
						},
						hidden: true
					},
					{
						path: 'admin',
						name: 'Admin',
						component: () => import('../views/setting/admin/index.vue'),
						meta: {
							title: '管理员设置'
						},
						hidden: true
					},
					{
						path: 'log-config',
						name: 'LogConfig',
						component: () => import('../views/setting/log-config/index.vue'),
						meta: {
							title: '日志设置'
						},
						hidden: true
					},
					{
						path: 'password',
						name: 'Password',
						component: () => import('../views/setting/password/index.vue'),
						meta: {
							title: '密码修改'
						},
						hidden: true
					},
					{
						path: 'passeagesetting',
						name: 'passeagesetting',
						component: () => import('../views/setting/passeagesetting/index.vue'),
						meta: {
							title: '短信配置'
						},
						hidden: true
					},
					{
						path: 'card',
						name: 'CardSecret',
						component: () => import('../views/setting/card/index.vue'),
						meta: {
							title: '卡密管理'
						},
						hidden: true
					},
					{
						path: 'storagePackage',
						name: 'StoragePackage',
						component: () => import('../views/setting/storagePackage/index.vue'),
						meta: {
							title: '存储套餐'
						},
						hidden: true
					},
					{
						path: 'order-config',
						name: 'OrderConfig',
						component: () => import('../views/setting/order-config/index.vue'),
						meta: {
							title: '订单配置'
						},
						hidden: true
					},
					{
						path: 'order-identity-api',
						name: 'OrderIdentityApi',
						component: () => import('../views/setting/order-identity-api/index.vue'),
						meta: {
							title: '订单实名API配置'
						},
						hidden: true
					},
					{
						path: 'app-push-switches',
						name: 'AppPushSwitches',
						component: () => import('../views/setting/app-push-switches/index.vue'),
						meta: {
							title: 'APP推送开关'
						},
						hidden: true
					},
					{
						path: 'payment-code',
						name: 'PaymentCode',
						component: () => import('../views/setting/payment-code/index.vue'),
						meta: {
							title: '收款码配置'
						},
						hidden: true
					},
					{
						path: 'product-autosync',
						name: 'productAutosync',
						component: () => import('../views/setting/product-autosync/index.vue'),
						meta: {
							title: '商品自动转存'
						},
						hidden: true
					},
					{
						path: 'text-regex-config',
						name: 'TextRegexConfig',
						component: () => import('../views/setting/text-regex-config/index.vue'),
						meta: { title: '正则匹配设置' },
						hidden: true
					},
					{ path: 'feature-entries', name: 'FeatureEntries', component: () => import('../views/setting/feature-entries/index.vue'), meta: { title: '功能入口开关' }, hidden: true },
					{ path: 'service-health', name: 'ServiceHealth', component: () => import('../views/setting/service-health/index.vue'), meta: { title: '服务健康' }, hidden: true },
				]
			},
			{
				path: 'admin-management',
				name: 'AdminManagement',
				component: RouterViewComponent,
				redirect: '/admin-management/permissions',
				meta: { title: '管理员管理', icon: 'Lock' },
				children: [
					{
						path: 'permissions',
						name: 'AdminPermission',
						component: () => import('../views/setting/admin/index.vue'),
						meta: { title: '管理员权限' }
					},
					{
						path: 'online',
						name: 'AdminOnlineUsers',
						component: () => import('../views/setting/admin-online/index.vue'),
						meta: { title: '在线人员统计' }
					},
					{
						path: 'login-history',
						name: 'AdminLoginHistory',
						component: () => import('../views/setting/admin-login-history/index.vue'),
						meta: { title: '登录历史记录' }
					}
				]
			},
			{
				path: 'admin-permission',
				redirect: '/admin-management/permissions',
				hidden: true
			},
			{
				path: 'systemConfiguration',
				name: 'SystemConfiguration',
				component: () => import('../views/systemConfiguration/index.vue'),
				meta: {
					title: '三方配置',
					icon: 'Connection'
				},
				redirect: '/systemConfiguration/SMSConfiguration',
				children: [
					{
						path: 'SMSConfiguration',
						name: 'SMSConfiguration',
						component: () => import('../views/systemConfiguration/SMSConfiguration/index.vue'),
						meta: {
							title: '短信配置'
						}
					},
					{
						path: 'cloudStorage',
						name: 'CloudStorage',
						component: () => import('../views/systemConfiguration/cloudStorage/index.vue'),
						meta: {
							title: '云储配置'
						}
					},
					{
						path: 'IdentifyConfiguration',
						name: 'WechatIdentifyConfig', // 语义化命名
						component: () => import('../views/systemConfiguration/IdentifyConfiguration/index.vue'),
						meta: {
							title: '微信识别'
						}
					},
					{
						path: 'WechatConfiguration',
						name: 'WechatConfiguration',
						component: () => import('../views/systemConfiguration/WechatConfiguration/index.vue'),
						meta: {
							title: '微信配置'
						}
					},
					{
						path: 'MoveNotification',
						name: 'MoveNotification',
						component: () => import('../views/systemConfiguration/MoveNotification/index.vue'),
						meta: { title: '小程序订阅通知' }
					},
					{
						path: 'MiniappAuth',
						name: 'MiniappAuth',
						component: () => import('../views/systemConfiguration/MiniappAuth/index.vue'),
						meta: {
							title: '小程序授权'
						}
					},
					{
						path: 'MarketingDownload',
						name: 'MarketingDownload',
						component: () => import('../views/systemConfiguration/MarketingDownload/index.vue'),
						meta: {
							title: '客户端下载'
						}
					},
					{
						path: 'MarketingFollow',
						name: 'MarketingFollow',
						component: () => import('../views/systemConfiguration/MarketingFollow/index.vue'),
						meta: {
							title: '公众号关注'
						}
					},
					{
						// 分享卡片配置：对应后端 marketing_config 的 SHARE 类型，
						// 场景 key（shop/dynamic/product/order/recommend/timeline）与小程序端 utils/shareConfig.js 严格对应。
						path: 'MarketingShare',
						name: 'MarketingShare',
						component: () => import('../views/systemConfiguration/MarketingShare/index.vue'),
						meta: {
							title: '分享配置'
						}
					},
					{
						// 客服配置：对应后端 marketing_config 的 CUSTOMER_SERVICE 类型，
						path: 'CustomerService',
						name: 'CustomerService',
						component: () => import('../views/systemConfiguration/CustomerService/index.vue'),
						meta: {
							title: '客服配置'
						}
					},
					{
						// 甲方第3条：原「相册网址域名」页已并入「自定义域名」页（页内 Tab「相册网址域名」）。
						// 本路由只作旧链接兜底重定向，hidden 后不再出现在侧边栏（菜单只保留一个入口）。
						path: 'shop-link-domain',
						name: 'ShopLinkDomain',
						redirect: '/systemConfiguration/custom-domain-audit?tab=shop-link',
						meta: {
							title: '相册网址域名'
						},
						hidden: true
					},
					{
						// 甲方第7条：H5 平台链接动态配置（原「相册网址链接设置」）已摘成顶层菜单项
						// （见本文件 systemConfiguration 之后的 shop-link-default 路由），
						// 本路由只作旧链接兜底重定向，hidden 后不再出现在「三方配置」下。
						path: 'shop-link-default',
						name: 'ShopLinkDefaultLegacy',
						redirect: '/shop-link-default',
						meta: {
							title: '相册网址链接设置'
						},
						hidden: true
					},
					{
						// 甲方第3条：合并后的域名页（「域名审核」+「相册网址域名」+「操作历史」三个 Tab）。
						// 菜单标题由「自定义域名审核」改为「自定义域名」，与甲方口径一致；页面内标题未改动。
						path: 'custom-domain-audit',
						name: 'CustomDomainAudit',
						component: () => import('../views/systemConfiguration/custom-domain-audit/index.vue'),
						meta: {
							title: '自定义域名'
						}
					},
					{
						path: 'platform-domain',
						name: 'PlatformDomainManage',
						component: () => import('../views/systemConfiguration/platform-domain/index.vue'),
						meta: {
							title: '域名管理'
						}
					},
					{
						path: 'shop-popularity',
						name: 'ShopPopularity',
						component: () => import('../views/systemConfiguration/shop-popularity/index.vue'),
						meta: {
							title: '店铺人气配置'
						}
					},
					{
						path: 'shop-list-page-size',
						name: 'ShopListPageSize',
						component: () => import('../views/systemConfiguration/shop-list-page-size/index.vue'),
						meta: {
							title: '店铺列表分页配置'
						}
					},
					{
						path: 'domain-list',
						name: 'DomainList',
						component: () => import('../views/systemConfiguration/WechatConfiguration/domain-list/index.vue'),
						meta: {
							title: '配置域名'
						},
						hidden: true
					}
				]
			},
			{
				// 甲方第7条：H5 平台链接（相册网址链接）的管理端动态配置，
				// 从「三方配置」里摘出来单独做一个顶层菜单项（甲方原话：找不到入口）。
				// 页面文件、调用的接口、字段全部不变（原三方配置 → 相册网址链接设置）：
				// 仍走 GET /admin/system-config/by-key（4 个 shop_link_default_* 键）
				// + POST /admin/system-config/batch-update。
				// 这一项是顶层菜单，放在「三方配置」之后紧邻，便于按原路径找到。
				path: 'shop-link-default',
				name: 'ShopLinkDefault',
				component: () => import('../views/systemConfiguration/shop-link-default/index.vue'),
				meta: {
					title: 'H5平台链接',
					icon: 'Link'
				}
			},
			{
				path: 'image-search-service',
				name: 'ImageSearchService',
				component: () => import('../views/image-search-service/index.vue'),
				meta: {
					title: '搜图服务',
					icon: 'Search'
				}
			},
			{
				path: 'image-search-product-stats',
				name: 'ImageSearchProductStats',
				component: () => import('../views/image-search-product-stats/index.vue'),
				// 该页调用的 /admin/image-search-services/sync/products 与
				// /sync/products/{productId} 两个接口曾长期不存在（javaitem 与 Python 侧都没有），
				// 页面打开必然"加载失败"，故 14:22 先隐藏入口避免误点。
				// 2026-09-19：后端已把这两个接口补出来（javaitem 234a783f），页面现在可以正常打开，
				// 但菜单显隐按甲方要求一直保持隐藏。
				// 2026-09-30：甲方反馈「管理端搜图所有统计 / 用户列表 / 商品详细 未统计内容」，
				// 需要看这页的统计，明确要求放开入口 → 删除 hidden（唯一改动，页面/接口/字段均未动）。
				meta: {
					title: '搜图同步统计',
					icon: 'Picture'
				}
			},
			{
				path: 'image-search-worker-stats',
				name: 'ImageSearchWorkerStats',
				component: () => import('../views/image-search-worker-stats/index.vue'),
				meta: {
					title: 'Worker同步统计',
					icon: 'DataLine'
				}
			},
			{
				path: 'image-search-sync-config',
				name: 'ImageSearchSyncConfig',
				component: () => import('../views/image-search-sync-config/index.vue'),
				meta: {
					title: '同步参数配置',
					icon: 'Tools'
				}
			},
			{
				path: 'sync-rule',
				name: 'SyncRule',
				component: () => import('../views/sync-rule/index.vue'),
				meta: {
					title: '自动转存',
					icon: 'Connection'
				}
			},

			{
				path: 'sync-rule/dashboard',
				name: 'SyncRuleDashboard',
				component: () => import('../views/sync-rule/dashboard.vue'),
				meta: {
					title: '同步规则统计'
				},
				hidden: true
			},
			{
				path: 'oneClickMove',
				name: 'oneClickMove',
				component: () => import('../views/oneClickMove/index.vue'),
				meta: {
					title: '一键搬家配置',
					icon: 'Connection'
				}
			},
			{
				path: 'move-fetch-config',
				name: 'MoveFetchConfig',
				component: () => import('../views/oneClickMove/fetchConfig.vue'),
				hidden: true,
				meta: {
					title: '搬家抓取源配置',
					icon: 'Setting'
				}
			},
			{
				path: 'auto-move-scan',
				name: 'AutoMoveScan',
				component: () => import('../views/oneClickMove/autoMoveScan.vue'),
				hidden: true,
				meta: {
					title: '自动搬家扫描配置',
					icon: 'Timer'
				}
			},
			{
				path: 'apiTokenConfig',
				name: 'apiTokenConfig',
				component: () => import('../views/apiTokenConfig/index.vue'),
				meta: {
					title: '商品抓取配置',
					icon: 'Connection'
				}
			},
			{
				path: 'es-collect',
				name: 'EsCollect',
				component: () => import('../views/es-collect/index.vue'),
				meta: {
					title: 'ES采集配置',
					icon: 'Monitor'
				}
			},
			{
				path: 'es-sync-stats',
				name: 'EsSyncStats',
				component: () => import('../views/es-sync-stats/index.vue'),
				meta: {
					title: 'ES同步统计',
					icon: 'DataLine'
				}
			},
			{
				path: 'es-fallback-status',
				name: 'EsFallbackStatus',
				component: () => import('../views/es-fallback/index.vue'),
				meta: {
				title: 'ES兜底巡检状态',
				icon: 'Monitor'
				}
			},
			{
				path: 'ocr-stats',
				name: 'OcrStats',
				component: () => import('../views/ocr-stats/index.vue'),
				meta: {
					title: 'OCR识别统计',
					icon: 'Picture'
				}
			},
			{
				path: 'transfer-ocr-stats',
				name: 'TransferOcrStats',
				component: () => import('../views/transfer-ocr-stats/index.vue'),
				meta: {
					title: '转存OCR识别统计',
					icon: 'Picture'
				}
			},
			{
				path: 'python-ocr-health',
				name: 'PythonOcrHealth',
				component: () => import('../views/python-ocr-health/index.vue'),
				meta: {
					title: 'Python OCR服务健康检查',
					icon: 'Monitor'
				}
			}
		]
	},
	{
		path: '/login',
		name: 'Login',
		component: () => import('../views/login/index.vue'),
		meta: {
			title: '登录'
		}
	},
	{
		// 子管理员被分配菜单后，直接输入其它菜单的 URL 会落到这里（前端先拦）
		path: '/no-permission',
		name: 'NoPermission',
		component: () => import('../views/error/403.vue'),
		meta: {
			title: '无访问权限'
		}
	},
	{
		path: '/:catchAll(.*)',
		name: '404',
		component: () => import('../views/error/404.vue'),
		meta: {
			title: '404'
		}
	},
	{
		path: "/officialWebsite",
		name: "officiail-website",
		component: () => import("../views/officialWebsite/index.vue")
	}
];

const router = createRouter({
	history: createWebHashHistory(),
	routes
});

// 无需登录即可访问的页面（登录页、对外官网、无权限提示页）
const PUBLIC_PATHS = ['/login', '/officialWebsite', '/no-permission']

// 全局前置守卫：
//   1) 未登录一律回登录页（历史实现只设置标题、不校验登录态，直接访问 "/" 会进入主框架，
//      此时 localStorage 里没有 userInfo，layout 渲染 userInfo.avatar 抛 TypeError → 整页白屏）；
//   2) 已登录时，被分配了菜单权限的账号只能进自己有权访问的路由。
//      菜单隐藏只是"看不见入口"，直接在地址栏敲 URL 仍然能进页面 —— 这里补上这一层，
//      与后端 AdminPermissionCatalog 的接口门禁形成前后端双重校验。
router.beforeEach(async (to, from, next) => {
	document.title = to.meta.title ? `${to.meta.title} - 管理系统` : '管理系统'
	const token = localStorage.getItem('token')
	if (!token && !PUBLIC_PATHS.includes(to.path) && to.name !== '404') {
		return next('/login')
	}
	if (token && to.path === '/login') {
		return next('/')
	}
	if (!token) {
		return next()
	}

	// 动态 import：menuPermissions 依赖 @/api → @/utils/request，而 request 里又会用到 router，
	// 静态引入会造成循环依赖，这里按需加载。
	const { canAccessRoute, loadAdminPermissions, firstAllowedPath } = await import('@/permission/menuPermissions')
	if (!to.name) {
		return next()
	}
	const state = await loadAdminPermissions()
	if (!state || state.failed) {
		// 权限接口暂时取不到：不阻断导航（避免网络抖动就把人锁在 403），
		// 但菜单会按空权限渲染，真正的数据访问仍由后端 403 兜住。
		return next()
	}
	if (canAccessRoute(state.codes, to.name)) {
		return next()
	}
	// 无权访问：优先跳到该账号真正有权限的第一个页面，避免白屏
	const fallback = firstAllowedPath(state.codes)
	if (fallback && fallback !== to.fullPath) {
		return next(fallback)
	}
	return next('/no-permission')
});

export default router;
