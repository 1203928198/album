<template>
	<view class="bill-page">
		<!-- 步骤1：编辑开单 -->
		<scroll-view v-if="step === 1" scroll-y class="bill-scroll" :style="{ height: scrollHeight }">
			<!-- 客户 -->
			<view class="card">
				<view class="card-row" @click="openCustomerPicker">
					<text class="label">客户</text>
					<view class="value-wrap">
						<image v-if="customer && customer.avatar" class="avatar" :src="customer.avatar" mode="aspectFill" />
						<text class="value">{{ customerLabel }}</text>
						<u-icon name="arrow-right" size="28" color="#999"></u-icon>
					</view>
				</view>
				<view class="guest-row">
					<text class="link" @click.stop="useWalkIn">散客开单</text>
				</view>
			</view>

			<!-- 商品 -->
			<view class="card">
				<view class="card-hd">
					<text class="card-title">商品</text>
					<view class="hd-actions">
						<text class="link" @click="scanBarcode">扫码</text>
						<text class="link" @click="imageSearch">图搜</text>
						<text class="link" @click="pickProduct">选商品</text>
						<text class="link" @click="goCreateProduct">创建</text>
						<text class="link" @click="createTempProduct">临时</text>
					</view>
				</view>
				<view v-if="!items.length" class="empty-tip" @click="pickProduct">点击添加商品</view>
				<view v-for="(item, idx) in items" :key="item._key" class="goods-row">
					<image class="goods-cover" :src="item.cover || defaultCover" mode="aspectFill" @click="editProduct(idx)" />
					<view class="goods-body">
						<text class="goods-name" @click="editProduct(idx)">{{ item.name }}</text>
						<text class="goods-spec" @click="editSpec(idx)">{{ item.specText || '选择规格' }}</text>
						<view class="goods-bottom">
							<view class="price-edit">
								<text class="yen">¥</text>
								<input class="price-input" type="digit" v-model="item.price" @blur="onPriceBlur(idx)" />
							</view>
							<view class="qty-box">
								<text class="qty-btn" @click="changeQty(idx, -1)">-</text>
								<input class="qty-input" type="number" v-model.number="item.quantity" />
								<text class="qty-btn" @click="changeQty(idx, 1)">+</text>
							</view>
						</view>
						<view class="goods-extra">
							<text class="muted" @click="editProduct(idx)">{{ item.isTemp ? '改名称' : '编辑商品' }}</text>
							<text v-if="!item.isTemp" class="muted" @click="goPurchaseHistory(item)">购买记录</text>
							<text class="danger" @click="removeItem(idx)">删除</text>
						</view>
					</view>
				</view>
				<view class="promo-row" @click="onPromoTap">
					<text class="label">优惠</text>
					<text class="muted">待定</text>
				</view>
			</view>

			<!-- 发货方式 -->
			<view class="card">
				<view class="card-hd">
					<text class="card-title">发货方式</text>
				</view>
				<view class="seg">
					<view class="seg-item" :class="{ on: deliveryType === 'express' }" @click="deliveryType = 'express'">快递</view>
					<view class="seg-item" :class="{ on: deliveryType === 'pickup' }" @click="deliveryType = 'pickup'">自提</view>
				</view>

				<template v-if="deliveryType === 'express'">
					<view class="paste-box">
						<textarea class="paste-area" v-model="pasteText" placeholder="粘贴收货信息，自动识别姓名/手机/地址" maxlength="500" />
						<view class="paste-actions">
							<text class="link" @click="pasteFromClipboard">粘贴</text>
							<text class="link" @click="parsePaste">识别</text>
						</view>
					</view>
					<view class="form-row">
						<text class="label">姓名</text>
						<input class="input" v-model="receiver.name" placeholder="收货人" />
					</view>
					<view class="form-row">
						<text class="label">手机</text>
						<input class="input" v-model="receiver.phone" type="number" placeholder="手机号" />
					</view>
					<picker mode="region" :value="regionValue" @change="onRegionChange">
						<view class="form-row">
							<text class="label">地区</text>
							<text class="value" :class="{ placeholder: !regionText }">{{ regionText || '选择省市区' }}</text>
							<u-icon name="arrow-right" size="28" color="#999"></u-icon>
						</view>
					</picker>
					<view class="form-row">
						<text class="label">地址</text>
						<input class="input" v-model="receiver.address" placeholder="详细地址" />
					</view>
					<view class="form-row" @click="pickSender">
						<text class="label">发货人</text>
						<text class="value" :class="{ placeholder: !senderLabel }">{{ senderLabel || '选择已保存发货地址' }}</text>
						<u-icon name="arrow-right" size="28" color="#999"></u-icon>
					</view>
					<view class="form-row" v-if="sender.name || sender.phone">
						<text class="label">自定义</text>
						<input class="input" v-model="sender.name" placeholder="姓名" style="flex:0.45" />
						<input class="input" v-model="sender.phone" type="number" placeholder="手机" style="flex:0.55;margin-left:12rpx" />
					</view>
				</template>
				<template v-else>
					<view class="form-row">
						<text class="label">提货人</text>
						<input class="input" v-model="pickup.contactName" placeholder="姓名" />
					</view>
					<view class="form-row">
						<text class="label">手机</text>
						<input class="input" v-model="pickup.contactPhone" type="number" placeholder="手机号" />
					</view>
					<view class="form-row" @click="pickPickupPoint">
						<text class="label">提货点</text>
						<text class="value" :class="{ placeholder: !pickup.pointName }">{{ pickup.pointName || '选择自提点' }}</text>
						<u-icon name="arrow-right" size="28" color="#999"></u-icon>
					</view>
				</template>
			</view>

			<!-- 备注 -->
			<view class="card">
				<view class="form-row">
					<text class="label">备注</text>
					<input class="input" v-model="remark" placeholder="订单备注（选填）" />
				</view>
			</view>

			<view class="bottom-spacer"></view>
		</scroll-view>

		<!-- 步骤2：确认开单 / 收款状态 -->
		<scroll-view v-if="step === 2" scroll-y class="bill-scroll" :style="{ height: scrollHeight }">
			<view class="card">
				<view class="card-hd"><text class="card-title">确认开单</text></view>
				<view class="form-row">
					<text class="label">客户</text>
					<text class="value">{{ customerLabel }}</text>
				</view>
				<view class="form-row">
					<text class="label">商品</text>
					<text class="value">{{ items.length }} 件</text>
				</view>
				<view v-for="item in items" :key="item._key" class="confirm-goods">
					<text class="goods-name">{{ item.name }}</text>
					<text class="muted">{{ item.specText || '默认规格' }} × {{ item.quantity }}　¥{{ item.price }}</text>
				</view>
				<view class="form-row">
					<text class="label">配送</text>
					<text class="value">{{ deliveryType === 'pickup' ? '自提' : '快递' }}</text>
				</view>
				<view class="form-row">
					<text class="label">合计</text>
					<text class="sum-price">¥{{ totalAmount }}</text>
				</view>
			</view>
			<view class="card">
				<view class="card-hd"><text class="card-title">收款状态</text></view>
				<view class="seg">
					<view class="seg-item" :class="{ on: collectStatus === 'UNPAID' }" @click="collectStatus = 'UNPAID'">未收款</view>
					<view class="seg-item" :class="{ on: collectStatus === 'PRIVATE_PAID' }" @click="collectStatus = 'PRIVATE_PAID'">已私下收款</view>
					<view class="seg-item" :class="{ on: collectStatus === 'DEBT' }" @click="collectStatus = 'DEBT'">已欠款</view>
				</view>
			</view>
			<view class="bottom-spacer"></view>
		</scroll-view>
		<view v-if="step === 2" class="footer">
			<button class="btn ghost" @click="step = 1">上一步</button>
			<button class="btn primary" :loading="submitting" @click="submitBill">确认开单</button>
		</view>

		<!-- 步骤3：分享与收款码 -->
		<view v-if="step === 3" class="result-wrap">
			<view class="result-card">
				<text class="result-title">开单成功</text>
				<text class="result-no">订单号 {{ resultOrderNo }}</text>
				<text class="result-amount">¥{{ resultAmount }}</text>
			</view>
			<view class="card">
				<view class="card-hd"><text class="card-title">收款状态</text></view>
				<view class="seg">
					<view class="seg-item" :class="{ on: collectStatus === 'UNPAID' }" @click="collectStatus = 'UNPAID'">未收款</view>
					<view class="seg-item" :class="{ on: collectStatus === 'PRIVATE_PAID' }" @click="collectStatus = 'PRIVATE_PAID'">已私下收款</view>
					<view class="seg-item" :class="{ on: collectStatus === 'DEBT' }" @click="collectStatus = 'DEBT'">已欠款</view>
				</view>
				<text class="muted tip">已提交订单的收款状态以上一步选择为准；此处可再次去收款或分享客户。</text>
			</view>
			<view class="result-actions">
				<button class="btn ghost" @click="shareToCustomer">分享客户</button>
				<button class="btn primary" @click="goCollect">去收款</button>
			</view>
			<button class="btn plain" @click="backHome">完成</button>
		</view>

		<!-- 底部栏（步骤1） -->
		<view v-if="step === 1" class="footer">
			<view class="footer-sum">
				<text class="sum-label">合计</text>
				<text class="sum-price">¥{{ totalAmount }}</text>
			</view>
			<view class="footer-btns">
				<button class="btn ghost" @click="saveDraft">存草稿</button>
				<button class="btn primary" @click="goNext">下一步</button>
			</view>
		</view>

		<!-- 客户选择 -->
		<select-customer-dialog ref="customerDialog" />

	</view>
</template>

<script>
import SelectCustomerDialog from '@/subpages/shop/customerTag/components/SelectCustomerDialog.vue'
import { getImageUrl } from '@/utils/imageUtil.js'
import { baseURL } from '@/utils/BaseUrl.js'
import {
	uploadImageSearchWithRetry,
	normalizeImageSearchResponse,
	hasImageSearchResult
} from '@/utils/imageSearch.js'
import { getCurrentUserId } from '@/utils/contact.js'

const DRAFT_KEY = 'merchant_bill_draft_v1'
const DEFAULT_COVER = 'https://qaw.wwyxc.xyz/api/files/images/public/product.png'

export default {
	components: { SelectCustomerDialog },
	data() {
		return {
			step: 1,
			scrollHeight: '100vh',
			productId: null,
			customer: null,
			items: [],
			deliveryType: 'express',
			pasteText: '',
			receiver: { name: '', phone: '', province: '', city: '', area: '', address: '' },
			sender: { name: '', phone: '' },
			pickup: { pointId: null, pointName: '', contactName: '', contactPhone: '' },
			remark: '',
			collectStatus: 'UNPAID',
			submitting: false,
			resultOrderNo: '',
			resultAmount: '0.00',
			defaultCover: DEFAULT_COVER,
			_keySeq: 1
		}
	},
	computed: {
		customerLabel() {
			if (!this.customer) return '散客（可点选客户）'
			return this.customer.nickname || this.customer.username || '客户'
		},
		senderLabel() {
			if (!this.sender.name && !this.sender.phone) return ''
			return [this.sender.name, this.sender.phone].filter(Boolean).join(' ')
		},
		regionText() {
			const { province, city, area } = this.receiver
			return [province, city, area].filter(Boolean).join(' ')
		},
		regionValue() {
			const { province, city, area } = this.receiver
			if (province && city && area) return [province, city, area]
			return []
		},
		totalAmount() {
			let sum = 0
			this.items.forEach((it) => {
				const p = parseFloat(it.price) || 0
				const q = parseInt(it.quantity, 10) || 0
				sum += p * q
			})
			return sum.toFixed(2)
		}
	},
	onLoad(options) {
		try {
			const sys = uni.getSystemInfoSync()
			this.scrollHeight = `${(sys.windowHeight || 667) - 56}px`
		} catch (e) { /* ignore */ }

		this._onSelectProduct = (data) => { if (data) this.addProductItem(data) }
		this._onSelectPickup = (p) => {
			if (!p) return
			this.pickup.pointId = p.id
			this.pickup.pointName = p.name || p.warehouseName || '自提点'
		}
		this._onAddressSelected = (addr) => {
			if (!addr) return
			this.sender = {
				name: addr.name || '',
				phone: addr.mobile || addr.phone || ''
			}
			uni.setStorageSync('merchant_bill_sender', this.sender)
		}
		uni.$on('selectProduct', this._onSelectProduct)
		uni.$on('selectPickup', this._onSelectPickup)
		uni.$on('addressSelected', this._onAddressSelected)

		if (options && options.productId) {
			this.productId = options.productId
			this.loadProduct(options.productId)
		}
		this.restoreDraft()
		const savedSender = uni.getStorageSync('merchant_bill_sender')
		if (savedSender && typeof savedSender === 'object') {
			this.sender = { name: savedSender.name || '', phone: savedSender.phone || '' }
		}
	},
	onShow() {
		try {
			const fresh = uni.getStorageSync('merchant_bill_new_product')
			if (fresh) {
				uni.removeStorageSync('merchant_bill_new_product')
				this.addProductItem(fresh)
			}
		} catch (e) { /* ignore */ }
	},
	onShareAppMessage() {
		return {
			title: this.resultOrderNo ? `待支付订单 ${this.resultOrderNo}` : '商家开单',
			path: this.resultOrderNo
				? `/subpages/order/others/orderDetail?orderNo=${this.resultOrderNo}`
				: '/subpages/order/merchantBill'
		}
	},
	onUnload() {
		uni.$off('selectProduct', this._onSelectProduct)
		uni.$off('selectPickup', this._onSelectPickup)
		uni.$off('addressSelected', this._onAddressSelected)
	},
	methods: {
		parseJsonList(raw) {
			if (Array.isArray(raw)) return raw
			if (typeof raw === 'string' && raw.trim()) {
				try {
					const parsed = JSON.parse(raw)
					return Array.isArray(parsed) ? parsed : []
				} catch (e) {
					return []
				}
			}
			return []
		},
		firstCover(product) {
			const list = this.parseJsonList(product && product.imageList)
			const first = list[0]
			if (!first) return ''
			if (typeof first === 'string') return getImageUrl(first) || first
			const url = first.url || first.src || first.path || ''
			return url ? (getImageUrl(url) || url) : ''
		},
		async loadProduct(id) {
			try {
				let res = await this.$get(`/product/detail/${id}`, {}, { showLoading: true, showError: false })
				if (!(res && res.code === 200 && res.data)) {
					res = await this.$get(`/product/${id}`, {}, { showLoading: true, showError: false })
				}
				if (res && res.code === 200 && res.data) {
					this.addProductItem(res.data)
				} else {
					uni.showToast({ title: '商品加载失败', icon: 'none' })
				}
			} catch (e) {
				uni.showToast({ title: '商品加载失败', icon: 'none' })
			}
		},
		addProductItem(product) {
			if (!product) return
			const pid = product.id || product.productId
			if (!pid) return
			const exist = this.items.find((i) => !i.isTemp && String(i.productId) === String(pid))
			if (exist) {
				exist.quantity = (parseInt(exist.quantity, 10) || 0) + 1
				return
			}
			const specList = this.parseJsonList(product.specList)
			const specDetailList = this.parseJsonList(product.specDetailList)
			const price = product.priceNum != null
				? String(product.priceNum)
				: (product.price || product.displayPrice || '0')
			this.items.push({
				_key: `p${this._keySeq++}`,
				productId: pid,
				isTemp: false,
				name: product.name || product.description || '未命名商品',
				cover: this.firstCover(product) || this.defaultCover,
				specText: '',
				productSpec: '',
				specList,
				specDetailList,
				price: String(price).replace(/[^\d.]/g, '') || '0',
				quantity: 1
			})
		},
		useWalkIn() {
			this.customer = null
			uni.showToast({ title: '已按散客开单', icon: 'none' })
		},
		onPromoTap() {
			uni.showToast({ title: '优惠待定，本单按现价合计', icon: 'none' })
		},
		async openCustomerPicker() {
			const dialog = this.$refs.customerDialog
			if (!dialog || typeof dialog.open !== 'function') return
			const list = await dialog.open([])
			if (list && list.length) {
				const c = list[0]
				this.customer = {
					id: c.id,
					nickname: c.nickname || c.username,
					username: c.username,
					avatar: c.avatarUrl || c.avatar || ''
				}
			}
		},
		pickProduct() {
			uni.navigateTo({
				url: '/subpages/shop/myProductList/myProductList?mode=select&from=merchantBill',
				events: {
					selectProduct: (data) => {
						if (data) this.addProductItem(data)
					}
				},
				fail: () => {
					uni.showToast({ title: '请从商品详情进入开单，或扫码添加', icon: 'none' })
				}
			})
		},
		scanBarcode() {
			uni.scanCode({
				onlyFromCamera: false,
				success: async (res) => {
					const code = String((res && res.result) || '').trim()
					if (!code) return
					try {
						// 优先按本店条形码/货号精确匹配
						const byCode = await this.$get('/product/by-barcode', { barcode: code }, { showLoading: true, showError: false })
						if (byCode && byCode.code === 200 && byCode.data) {
							this.addProductItem(byCode.data)
							uni.showToast({ title: '已添加商品', icon: 'none' })
							return
						}
						// 降级：关键词搜索
						const r = await this.$get('/product/search', { keyword: code, page: 1, size: 5 }, { showLoading: true, showError: false })
						const list = (r && r.data && (r.data.list || r.data.records || r.data.items || r.data)) || []
						const arr = Array.isArray(list) ? list : []
						const exact = arr.find((p) => p && (p.barcode === code || p.productCode === code))
						const first = exact || arr[0]
						if (first) {
							this.addProductItem(first)
							uni.showToast({ title: '已添加商品', icon: 'none' })
						} else {
							uni.showToast({ title: '未找到条码对应商品', icon: 'none' })
						}
					} catch (e) {
						uni.showToast({ title: '扫码识别失败', icon: 'none' })
					}
				}
			})
		},
		imageSearch() {
			uni.chooseImage({
				count: 1,
				success: (res) => {
					const filePath = res.tempFilePaths && res.tempFilePaths[0]
					if (!filePath) return
					this.runImageSearch(filePath)
				}
			})
		},
		runImageSearch(filePath) {
			const userId = getCurrentUserId()
			uni.showLoading({ title: '搜图中...', mask: true })
			uploadImageSearchWithRetry({
				url: baseURL + '/product/searchByImage',
				showLoading: false,
				filePath,
				name: 'image',
				header: { Authorization: 'Bearer ' + uni.getStorageSync('token') },
				formData: {
					page: 1,
					size: 20,
					searchScope: 'shop',
					targetUserId: userId ? String(userId) : ''
				},
				success: (uploadRes) => {
					uni.hideLoading()
					const result = normalizeImageSearchResponse(uploadRes)
					if (!result.ok || !hasImageSearchResult(result)) {
						uni.showToast({ title: '未找到相似商品', icon: 'none' })
						return
					}
					const items = result.items || []
					if (items.length === 1) {
						this.addProductItem(items[0])
						uni.showToast({ title: '已添加商品', icon: 'none' })
						return
					}
					uni.showActionSheet({
						itemList: items.slice(0, 6).map((it) => (it.name || it.description || '商品').slice(0, 20)),
						success: (sheet) => {
							const picked = items[sheet.tapIndex]
							if (picked) this.addProductItem(picked)
						}
					})
				},
				fail: () => {
					uni.hideLoading()
					uni.showToast({ title: '图搜失败', icon: 'none' })
				}
			})
		},
		goCreateProduct() {
			uni.navigateTo({ url: '/subpages/shop/addProduct/addProduct?from=merchantBill' })
		},
		createTempProduct() {
			// 临时商品仅挂在本单，不写入商品库
			uni.showModal({
				title: '临时商品名称',
				editable: true,
				placeholderText: '输入商品名称',
				success: (nameRes) => {
					if (!nameRes.confirm) return
					const name = (nameRes.content || '').trim()
					if (!name) {
						uni.showToast({ title: '请输入名称', icon: 'none' })
						return
					}
					uni.showModal({
						title: '临时商品价格',
						editable: true,
						placeholderText: '如 99.00',
						success: (priceRes) => {
							if (!priceRes.confirm) return
							const price = String(priceRes.content || '').replace(/[^\d.]/g, '') || '0'
							this.items.push({
								_key: `t${this._keySeq++}`,
								productId: null,
								isTemp: true,
								name,
								cover: this.defaultCover,
								specText: '临时',
								productSpec: '临时',
								specList: [],
								price: parseFloat(price) >= 0 ? Number(price).toFixed(2) : '0.00',
								quantity: 1
							})
							uni.showToast({ title: '已加入本单', icon: 'none' })
						}
					})
				}
			})
		},
		pickSender() {
			uni.navigateTo({
				url: '/subpages/mine/address/address-list?mode=select&addressType=1',
				fail: () => uni.showToast({ title: '打开发货地址失败', icon: 'none' })
			})
		},
		goEditProduct(item) {
			if (!item || item.isTemp || !item.productId) {
				uni.showToast({ title: '临时商品请直接改名称/价格', icon: 'none' })
				return
			}
			uni.navigateTo({ url: `/subpages/shop/addProduct/addProduct?id=${item.productId}&from=merchantBill` })
		},
		goPurchaseHistory(item) {
			if (!item || !item.productId) {
				uni.showToast({ title: '临时商品无购买记录', icon: 'none' })
				return
			}
			uni.navigateTo({
				url: `/subpages/order/all?productId=${item.productId}`,
				fail: () => uni.showToast({ title: '暂无购买记录入口', icon: 'none' })
			})
		},
		editProduct(idx) {
			const item = this.items[idx]
			if (!item) return
			if (item.isTemp || !item.productId) {
				uni.showModal({
					title: '临时商品名称',
					editable: true,
					placeholderText: '商品名称',
					content: item.name || '',
					success: (res) => {
						if (!res.confirm) return
						const name = (res.content || '').trim()
						if (name) item.name = name
					}
				})
				return
			}
			this.goEditProduct(item)
		},
		editSpec(idx) {
			const item = this.items[idx]
			if (!item) return
			const options = this.buildSkuOptions(item)
			if (options.length) {
				uni.showActionSheet({
					itemList: options.slice(0, 6).map((o) => o.label),
					success: (sheet) => {
						const picked = options[sheet.tapIndex]
						if (!picked) return
						item.productSpec = picked.spec
						item.specText = picked.spec
						if (picked.price) {
							const n = parseFloat(picked.price)
							if (Number.isFinite(n) && n >= 0) item.price = n.toFixed(2)
						}
					}
				})
				return
			}
			uni.showModal({
				title: '规格',
				editable: true,
				placeholderText: '如：黑色 / 36',
				content: item.productSpec || '',
				success: (res) => {
					if (res.confirm) {
						item.productSpec = (res.content || '').trim()
						item.specText = item.productSpec || '默认规格'
					}
				}
			})
		},
		buildSkuOptions(item) {
			const details = item && item.specDetailList
			if (Array.isArray(details) && details.length) {
				return details.slice(0, 6).map((d) => {
					const spec = (d && (d.specName || d.name || d.spec || [d.spec1, d.spec2, d.spec3].filter(Boolean).join(' / '))) || ''
					const price = d && (d.price != null ? d.price : (d.price1 != null ? d.price1 : ''))
					const specText = String(spec).trim()
					const priceText = price === '' || price == null ? '' : String(price).replace(/[^\d.]/g, '')
					return {
						spec: specText,
						price: priceText,
						label: priceText ? `${specText} ¥${priceText}` : specText
					}
				}).filter((o) => o.spec)
			}
			return this.buildSpecOptions(item).map((spec) => ({ spec, price: '', label: spec }))
		},
		/** 从商品 specList 拼可选规格文案 */
		buildSpecOptions(item) {
			const list = item && item.specList
			if (!Array.isArray(list) || !list.length) return []
			const dims = list
				.map((spec) => {
					const children = Array.isArray(spec.children) ? spec.children : []
					const names = children
						.map((c) => (c && (c.name || c.value || c.label)) || '')
						.map((s) => String(s).trim())
						.filter(Boolean)
					return names
				})
				.filter((arr) => arr.length)
			if (!dims.length) return []
			// 单维：直接列出；多维：取笛卡尔积前若干组合
			if (dims.length === 1) return dims[0].slice(0, 6)
			const out = []
			const walk = (i, prefix) => {
				if (out.length >= 6) return
				if (i >= dims.length) {
					out.push(prefix.join(' / '))
					return
				}
				dims[i].forEach((v) => walk(i + 1, prefix.concat(v)))
			}
			walk(0, [])
			return out
		},
		changeQty(idx, delta) {
			const item = this.items[idx]
			if (!item) return
			let q = (parseInt(item.quantity, 10) || 0) + delta
			if (q < 1) q = 1
			item.quantity = q
		},
		onPriceBlur(idx) {
			const item = this.items[idx]
			if (!item) return
			const n = parseFloat(item.price)
			item.price = Number.isFinite(n) && n >= 0 ? n.toFixed(2) : '0.00'
		},
		removeItem(idx) {
			this.items.splice(idx, 1)
		},
		async pasteFromClipboard() {
			try {
				const res = await new Promise((resolve, reject) => {
					uni.getClipboardData({ success: resolve, fail: reject })
				})
				this.pasteText = (res && res.data) || ''
				if (this.pasteText) this.parsePaste()
			} catch (e) {
				uni.showToast({ title: '读取剪贴板失败', icon: 'none' })
			}
		},
		parsePaste() {
			const text = (this.pasteText || '').trim()
			if (!text) {
				uni.showToast({ title: '请先粘贴收货信息', icon: 'none' })
				return
			}
			const phoneMatch = text.match(/1[3-9]\d{9}/)
			const phone = phoneMatch ? phoneMatch[0] : ''
			let rest = text
			if (phone) rest = rest.replace(phone, ' ')
			rest = rest.replace(/[\n\r\t]+/g, ' ').replace(/\s+/g, ' ').trim()
			const regionMatch = rest.match(/([\u4e00-\u9fa5]{2,}(?:省|自治区|特别行政区))?([\u4e00-\u9fa5]{1,12}市)?([\u4e00-\u9fa5]{1,12}(?:区|县|旗))?/)
			let province = '', city = '', area = ''
			if (regionMatch) {
				province = regionMatch[1] || ''
				city = regionMatch[2] || ''
				area = regionMatch[3] || ''
			}
			let name = ''
			const nameMatch = rest.match(/^([\u4e00-\u9fa5A-Za-z·]{2,8})\s/)
			if (nameMatch) name = nameMatch[1]
			else {
				const parts = rest.split(/\s+/)
				if (parts[0] && parts[0].length <= 8) name = parts[0].replace(/[0-9]/g, '')
			}
			let address = rest
			if (name) address = address.replace(name, '')
			if (province) address = address.replace(province, '')
			if (city) address = address.replace(city, '')
			if (area) address = address.replace(area, '')
			address = address.replace(/\s+/g, '').trim()
			this.receiver = {
				name: name || this.receiver.name,
				phone: phone || this.receiver.phone,
				province: province || this.receiver.province,
				city: city || this.receiver.city,
				area: area || this.receiver.area,
				address: address || this.receiver.address
			}
			uni.showToast({ title: '已识别', icon: 'none' })
		},
		onRegionChange(e) {
			const val = (e && e.detail && e.detail.value) || []
			this.receiver.province = val[0] || ''
			this.receiver.city = val[1] || ''
			this.receiver.area = val[2] || ''
		},
		pickPickupPoint() {
			uni.navigateTo({
				url: '/subpages/mine/settings/pickupPoints?mode=select',
				events: {
					selectPickup: (p) => {
						if (!p) return
						this.pickup.pointId = p.id
						this.pickup.pointName = p.name || p.warehouseName || '自提点'
					}
				},
				fail: () => uni.showToast({ title: '请先配置自提点', icon: 'none' })
			})
		},
		saveDraft() {
			const draft = {
				customer: this.customer,
				items: this.items,
				deliveryType: this.deliveryType,
				receiver: this.receiver,
				sender: this.sender,
				pickup: this.pickup,
				remark: this.remark,
				collectStatus: this.collectStatus,
				pasteText: this.pasteText
			}
			uni.setStorageSync(DRAFT_KEY, draft)
			uni.setStorageSync('merchant_bill_sender', this.sender)
			uni.showToast({ title: '草稿已保存', icon: 'none' })
		},
		restoreDraft() {
			try {
				const draft = uni.getStorageSync(DRAFT_KEY)
				if (!draft || typeof draft !== 'object') return
				if (this.productId && draft.items && draft.items.length) {
					// 带商品进入时仍恢复客户/地址，商品以当前商品为准
					this.customer = draft.customer || null
					this.deliveryType = draft.deliveryType || 'express'
					this.receiver = draft.receiver || this.receiver
					this.sender = draft.sender || this.sender
					this.pickup = draft.pickup || this.pickup
					this.remark = draft.remark || ''
					return
				}
				Object.assign(this, {
					customer: draft.customer || null,
					items: Array.isArray(draft.items) ? draft.items : [],
					deliveryType: draft.deliveryType || 'express',
					receiver: draft.receiver || this.receiver,
					sender: draft.sender || this.sender,
					pickup: draft.pickup || this.pickup,
					remark: draft.remark || '',
					collectStatus: draft.collectStatus || 'UNPAID',
					pasteText: draft.pasteText || ''
				})
			} catch (e) { /* ignore */ }
		},
		goNext() {
			if (!this.items.length) {
				uni.showToast({ title: '请先添加商品', icon: 'none' })
				return
			}
			if (this.deliveryType === 'express') {
				if (!this.receiver.name || !this.receiver.phone) {
					uni.showToast({ title: '请填写收货人与手机号', icon: 'none' })
					return
				}
			} else if (!this.pickup.pointId) {
				uni.showToast({ title: '请选择自提点', icon: 'none' })
				return
			}
			this.step = 2
		},
		async submitBill() {
			if (this.submitting) return
			this.submitting = true
			try {
				const payload = {
					buyerUserId: this.customer && this.customer.id ? this.customer.id : null,
					items: this.items.map((it) => {
						const row = {
							productSpec: it.productSpec || '',
							quantity: parseInt(it.quantity, 10) || 1,
							price: String(it.price || '0')
						}
						if (it.isTemp || !it.productId) {
							row.productId = null
							row.tempName = it.name || '临时商品'
						} else {
							row.productId = it.productId
						}
						return row
					}),
					deliveryType: this.deliveryType,
					buyerRemark: this.remark,
					collectStatus: this.collectStatus,
					draft: false,
					senderName: this.sender.name,
					senderPhone: this.sender.phone
				}
				if (this.deliveryType === 'express') {
					payload.receiverName = this.receiver.name
					payload.receiverPhone = this.receiver.phone
					payload.receiverProvince = this.receiver.province
					payload.receiverCity = this.receiver.city
					payload.receiverArea = this.receiver.area
					payload.receiverAddress = this.receiver.address
				} else {
					payload.pickupPointId = this.pickup.pointId
					payload.pickupContactName = this.pickup.contactName || this.receiver.name
					payload.pickupContactPhone = this.pickup.contactPhone || this.receiver.phone
				}
				const res = await this.$post('/order/merchant-bill/create', payload, { showLoading: true })
				if (res.code !== 200 || !res.data) {
					uni.showToast({ title: (res && res.message) || '开单失败', icon: 'none' })
					return
				}
				uni.removeStorageSync(DRAFT_KEY)
				uni.setStorageSync('merchant_bill_sender', this.sender)
				this.resultOrderNo = res.data.orderNo
				this.resultAmount = res.data.payAmount || this.totalAmount
				this.step = 3
			} catch (e) {
				uni.showToast({ title: (e && e.message) || '开单失败', icon: 'none' })
			} finally {
				this.submitting = false
			}
		},
		shareToCustomer() {
			const text = `您好，已为您开单，订单号 ${this.resultOrderNo}，金额 ¥${this.resultAmount}，请确认支付。`
			const jumpChat = () => {
				if (this.customer && this.customer.id) {
					uni.navigateTo({
						url: `/subpages/mailbox/messageDetail?toUserId=${this.customer.id}`,
						fail: () => {}
					})
				}
			}
			uni.setClipboardData({
				data: text,
				success: () => uni.showToast({ title: '文案已复制', icon: 'none' })
			})
			// #ifdef APP-PLUS
			if (typeof uni.share === 'function') {
				uni.share({
					provider: 'weixin',
					scene: 'WXSceneSession',
					type: 1,
					summary: text,
					success: jumpChat,
					fail: jumpChat
				})
				return
			}
			// #endif
			jumpChat()
		},
		goCollect() {
			const q = []
			if (this.resultOrderNo) q.push(`orderNo=${encodeURIComponent(this.resultOrderNo)}`)
			if (this.resultAmount) q.push(`amount=${encodeURIComponent(this.resultAmount)}`)
			const qs = q.length ? `?${q.join('&')}` : ''
			uni.navigateTo({
				url: `/subpages/mine/qrcode/paymentQrcode${qs}`,
				fail: () => uni.navigateTo({ url: `/subpages/mine/qrcode/qrcodeShare${qs}` })
			})
		},
		backHome() {
			uni.navigateBack({ fail: () => uni.switchTab({ url: '/pages/index/index' }) })
		}
	}
}
</script>

<style scoped>
.bill-page {
	min-height: 100vh;
	background: #f3f4f6;
}
.bill-scroll {
	box-sizing: border-box;
	padding: 20rpx 24rpx 140rpx;
}
.card {
	background: #fff;
	border-radius: 16rpx;
	padding: 24rpx;
	margin-bottom: 20rpx;
}
.card-hd {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-bottom: 16rpx;
}
.card-title {
	font-size: 30rpx;
	font-weight: 600;
	color: #1f2329;
}
.hd-actions {
	display: flex;
	flex-wrap: wrap;
	gap: 20rpx;
	justify-content: flex-end;
}
.guest-row {
	display: flex;
	justify-content: flex-end;
	padding-top: 8rpx;
}
.confirm-goods {
	padding: 12rpx 0 12rpx 120rpx;
	border-bottom: 1px solid #f4f4f4;
}
.confirm-goods .goods-name {
	display: block;
	font-size: 26rpx;
}
.link {
	font-size: 26rpx;
	color: #3475f5;
}
.card-row,
.form-row {
	display: flex;
	align-items: center;
	min-height: 72rpx;
}
.label {
	width: 120rpx;
	font-size: 28rpx;
	color: #666;
	flex-shrink: 0;
}
.value-wrap {
	flex: 1;
	display: flex;
	align-items: center;
	justify-content: flex-end;
}
.value {
	font-size: 28rpx;
	color: #333;
	margin-right: 8rpx;
}
.value.placeholder,
.placeholder {
	color: #bbb;
}
.avatar {
	width: 48rpx;
	height: 48rpx;
	border-radius: 50%;
	margin-right: 12rpx;
}
.input {
	flex: 1;
	font-size: 28rpx;
	color: #333;
}
.empty-tip {
	padding: 48rpx 0;
	text-align: center;
	color: #999;
	font-size: 28rpx;
}
.goods-row {
	display: flex;
	padding: 20rpx 0;
	border-bottom: 1px solid #f0f0f0;
}
.goods-cover {
	width: 140rpx;
	height: 140rpx;
	border-radius: 12rpx;
	background: #f5f5f5;
	flex-shrink: 0;
}
.goods-body {
	flex: 1;
	margin-left: 20rpx;
}
.goods-name {
	font-size: 28rpx;
	color: #222;
	display: -webkit-box;
	-webkit-line-clamp: 2;
	-webkit-box-orient: vertical;
	overflow: hidden;
}
.goods-spec {
	font-size: 24rpx;
	color: #3475f5;
	margin-top: 8rpx;
}
.goods-bottom {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-top: 12rpx;
}
.price-edit {
	display: flex;
	align-items: center;
}
.yen {
	color: #e54d42;
	font-size: 26rpx;
}
.price-input {
	width: 140rpx;
	font-size: 30rpx;
	color: #e54d42;
	font-weight: 600;
}
.qty-box {
	display: flex;
	align-items: center;
	border: 1px solid #e5e5e5;
	border-radius: 8rpx;
}
.qty-btn {
	width: 52rpx;
	text-align: center;
	font-size: 32rpx;
	color: #666;
	line-height: 52rpx;
}
.qty-input {
	width: 64rpx;
	text-align: center;
	font-size: 26rpx;
}
.goods-extra {
	display: flex;
	gap: 24rpx;
	margin-top: 12rpx;
}
.muted {
	font-size: 24rpx;
	color: #999;
}
.danger {
	font-size: 24rpx;
	color: #e54d42;
}
.promo-row {
	display: flex;
	justify-content: space-between;
	padding-top: 16rpx;
}
.seg {
	display: flex;
	background: #f5f6f8;
	border-radius: 12rpx;
	padding: 6rpx;
	margin-bottom: 16rpx;
}
.seg.tall {
	margin: 24rpx 0;
}
.seg-item {
	flex: 1;
	text-align: center;
	padding: 16rpx 0;
	font-size: 26rpx;
	color: #666;
	border-radius: 10rpx;
}
.seg-item.on {
	background: #fff;
	color: #3475f5;
	font-weight: 600;
	box-shadow: 0 1px 4px rgba(0, 0, 0, 0.06);
}
.paste-box {
	background: #f8f9fb;
	border-radius: 12rpx;
	padding: 16rpx;
	margin-bottom: 12rpx;
}
.paste-area {
	width: 100%;
	min-height: 120rpx;
	font-size: 26rpx;
}
.paste-actions {
	display: flex;
	justify-content: flex-end;
	gap: 24rpx;
	margin-top: 8rpx;
}
.footer {
	position: fixed;
	left: 0;
	right: 0;
	bottom: 0;
	display: flex;
	align-items: center;
	justify-content: space-between;
	padding: 16rpx 24rpx calc(16rpx + env(safe-area-inset-bottom));
	background: #fff;
	box-shadow: 0 -2px 12px rgba(0, 0, 0, 0.04);
	z-index: 20;
}
.footer-sum {
	display: flex;
	align-items: baseline;
	gap: 8rpx;
}
.sum-label {
	font-size: 26rpx;
	color: #666;
}
.sum-price {
	font-size: 36rpx;
	color: #e54d42;
	font-weight: 700;
}
.footer-btns {
	display: flex;
	gap: 16rpx;
}
.btn {
	margin: 0;
	border-radius: 40rpx;
	font-size: 28rpx;
	padding: 0 36rpx;
	height: 72rpx;
	line-height: 72rpx;
}
.btn.primary {
	background: #3475f5;
	color: #fff;
}
.btn.ghost {
	background: #eef3ff;
	color: #3475f5;
}
.btn.plain {
	background: transparent;
	color: #666;
	margin-top: 24rpx;
}
.btn.block {
	width: 100%;
	margin-top: 12rpx;
}
.popup-body {
	padding: 32rpx 28rpx calc(28rpx + env(safe-area-inset-bottom));
}
.popup-title {
	display: block;
	text-align: center;
	font-size: 32rpx;
	font-weight: 600;
	margin-bottom: 8rpx;
}
.result-wrap {
	padding: 40rpx 24rpx;
}
.result-card {
	background: linear-gradient(135deg, #3475f5, #5b9cff);
	border-radius: 20rpx;
	padding: 48rpx 32rpx;
	color: #fff;
	margin-bottom: 24rpx;
}
.result-title {
	font-size: 34rpx;
	font-weight: 600;
}
.result-no {
	display: block;
	margin-top: 12rpx;
	opacity: 0.9;
	font-size: 26rpx;
}
.result-amount {
	display: block;
	margin-top: 24rpx;
	font-size: 56rpx;
	font-weight: 700;
}
.result-actions {
	display: flex;
	gap: 20rpx;
	margin: 24rpx 0;
}
.result-actions .btn {
	flex: 1;
}
.tip {
	display: block;
	margin-top: 12rpx;
	line-height: 1.5;
}
.bottom-spacer {
	height: 40rpx;
}
</style>
