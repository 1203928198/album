<template>
	<view class="container">
		<!-- 顶部导航栏 -->
		<view class="nav-bar" :style="{'padding-top':statusBarHeight+'px'}">
			<view class="nav-content">
				<view class="back-btn" @click="handleBack">
					<u-icon  name="arrow-left" size="45"></u-icon>
				</view>
				<view class="nav-title">店铺主体认证(企业)</view>
			</view>
		</view>

		<!-- 进度条 -->
		<view class="progress-container">
			<view class="progress-bar">
				<view class="progress-item" v-for="(item, index) in progressSteps" :key="index" :class="{
            'active': currentStep >= index + 1,
            'current': currentStep === index + 1
          }">
					<view class="step-number">{{ index + 1 }}</view>
					<view class="step-title">{{ item }}</view>
				</view>
			</view>
		</view>

		<!-- 内容区域 -->
		<scroll-view scroll-y class="content" :scroll-with-animation="true">
			<!-- 商户信息 -->
			<view v-show="currentStep === 1" class="form-container">
				<view class="section">
					<view class="section-title">商户信息</view>
					<view class="form-item">
						<view class="form-label">商户名称<text class="required">*</text></view>
						<input class="form-input" placeholder="与营业执照名称一致" v-model="merchantInfo.name" />
					</view>
					<view class="form-item">
						<view class="form-label">统一社会信用代码<text class="required">*</text></view>
						<input class="form-input" placeholder="18位统一社会信用代码" v-model="merchantInfo.licenseNo"
							maxlength="18" />
					</view>
					<view class="form-item">
						<view class="form-label">所属行业<text class="required">*</text></view>
						<input class="form-input" placeholder="选择所属行业" v-model="merchantInfo.mcc" />
						<text class="form-tip">如: 餐饮、零售、教育等</text>
					</view>
				</view>

				<view class="section">
					<view class="section-title">经营信息</view>
					<view class="form-item">
						<view class="form-label">经营地区<text class="required">*</text></view>
						<picker mode="region" @change="onRegionChange" :value="region">
							<view class="picker">
								<text>{{region.length ? region.join(' ') : '请选择省市区'}}</text>
								<uni-icons type="arrowright" size="16" color="#999"></uni-icons>
							</view>
						</picker>
					</view>
					<view class="form-item">
						<view class="form-label">详细地址<text class="required">*</text></view>
						<input class="form-input" placeholder="填写详细经营地址" v-model="merchantInfo.detailAddr" />
					</view>
				</view>
			</view>

			<!-- 法人证件 -->
			<view v-show="currentStep === 2" class="form-container">
				<view class="section">
					<view class="section-title">法人信息</view>
					<view class="form-item">
						<view class="form-label">法人姓名<text class="required">*</text></view>
						<input class="form-input" placeholder="填写法人真实姓名" v-model="legalInfo.name" />
					</view>
					<view class="form-item">
						<view class="form-label">证件号码<text class="required">*</text></view>
						<input class="form-input" placeholder="填写法人身份证号码" v-model="legalInfo.idNo" />
					</view>
					<view class="form-item">
						<view class="form-label">证件有效期<text class="required">*</text></view>
						<view class="date-range">
							<picker mode="date" :value="legalInfo.certStart" @change="onCertStartChange">
								<view class="date-picker">{{legalInfo.certStart || '开始日期'}}</view>
							</picker>
							<text>至</text>
							<picker mode="date" :value="legalInfo.certEnd" @change="onCertEndChange">
								<view class="date-picker">{{legalInfo.certEnd || (legalInfo.certStart ? '长期' : '结束日期')}}
								</view>
							</picker>
						</view>
					</view>
				</view>

				<view class="section">
					<view class="section-title">
						身份证照片
						<text class="ocr-tip">(上传图片自动识别信息)</text>
					</view>
					<view class="photo-upload">
						<view class="upload-item">
							<view class="upload-box" @click="uploadIdCard('front')">
								<image v-if="legalInfo.frontImage" :src="legalInfo.frontImage" class="id-card-image"
									mode="aspectFill"></image>
								<view v-else class="upload-placeholder">
									<uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
									<text class="upload-tip">身份证人像面</text>
								</view>
								<view v-if="legalInfo.frontImage" class="delete-icon"
									@click.stop="deleteImage('front')">
									<uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
								</view>
							</view>
							<view class="ocr-btn" @click="ocrIdCard('front')"
								v-if="legalInfo.frontImage && !legalInfo.idNo">
								<text>识别信息</text>
							</view>
						</view>
						<view class="upload-item">
							<view class="upload-box" @click="uploadIdCard('back')">
								<image v-if="legalInfo.backImage" :src="legalInfo.backImage" class="id-card-image"
									mode="aspectFill"></image>
								<view v-else class="upload-placeholder">
									<uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
									<text class="upload-tip">身份证国徽面</text>
								</view>
								<view v-if="legalInfo.backImage" class="delete-icon" @click.stop="deleteImage('back')">
									<uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
								</view>
							</view>
							<view class="ocr-btn" @click="ocrIdCard('back')"
								v-if="legalInfo.backImage && !legalInfo.certEnd">
								<text>识别有效期</text>
							</view>
						</view>
					</view>
				</view>
			</view>

			<!-- 资金账户 -->
			<view v-show="currentStep === 3" class="form-container">
				<view class="section">
					<view class="section-title">结算账户</view>
					<view class="form-item">
						<view class="form-label">开户名称<text class="required">*</text></view>
						<input class="form-input" placeholder="企业对公账户名称" v-model="bankInfo.accountName" />
					</view>
					<view class="form-item">
						<view class="form-label">银行账号<text class="required">*</text></view>
						<input class="form-input" placeholder="企业对公银行账号" v-model="bankInfo.accountNo" type="number" />
					</view>
					<view class="form-item">
						<view class="form-label">开户银行<text class="required">*</text></view>
						<input class="form-input" placeholder="填写开户银行全称" v-model="bankInfo.bankName" />
					</view>
					<view class="form-item">
						<view class="form-label">开户支行<text class="required">*</text></view>
						<input class="form-input" placeholder="填写支行全称" v-model="bankInfo.branchName" />
					</view>
				</view>
			</view>

			<!-- 店铺信息 -->
			<view v-show="currentStep === 4" class="form-container">
				<view class="section">
					<view class="section-title">营业执照</view>
					<view class="photo-upload">
						<view class="upload-item single">
							<view class="upload-box" @click="uploadLicense">
								<image v-if="licenseImage" :src="licenseImage" class="license-image" mode="aspectFill">
								</image>
								<view v-else class="upload-placeholder">
									<uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
									<text class="upload-tip">上传营业执照</text>
								</view>
								<view v-if="licenseImage" class="delete-icon" @click.stop="deleteImage('license')">
									<uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
								</view>
							</view>
							<view class="ocr-btn" @click="ocrLicense" v-if="licenseImage && !merchantInfo.licenseNo">
								<text>识别统一信用代码</text>
							</view>
						</view>
					</view>
				</view>

				<view class="section">
					<view class="section-title">店铺照片</view>
					<view class="photo-upload-grid">
						<view class="grid-item" v-for="(item, index) in storePhotos" :key="index">
							<view class="photo-title">{{item.title}}<text v-if="item.required" class="required">*</text>
							</view>
							<view class="upload-box" @click="uploadStorePhoto(index)">
								<image v-if="item.url" :src="item.url" class="store-image" mode="aspectFill"></image>
								<view v-else class="upload-placeholder">
									<uni-icons type="plusempty" size="28" color="#ccc"></uni-icons>
								</view>
								<view v-if="item.url" class="delete-icon" @click.stop="deleteStorePhoto(index)">
									<uni-icons type="closeempty" size="20" color="#fff"></uni-icons>
								</view>
							</view>
						</view>
					</view>
				</view>
			</view>

			<!-- 审核状态 -->
			<view v-show="currentStep === 5" class="audit-container">
				<view class="audit-status" v-if="auditStatus === 'pending'">
					<image src="/static/audit-pending.png" class="status-image"></image>
					<view class="status-title">资料审核中</view>
					<view class="status-desc">我们将在1-3个工作日内完成审核</view>
					<view class="status-tip">请保持手机畅通，审核结果将通过短信通知</view>
				</view>

				<view class="audit-status" v-if="auditStatus === 'rejected'">
					<image src="/static/audit-failed.png" class="status-image"></image>
					<view class="status-title">审核未通过</view>
					<view class="status-reason">原因：{{auditRejectReason}}</view>
					<view class="status-desc">请修改以下问题后重新提交</view>
					<view class="problem-list">
						<view v-for="(item, index) in auditProblems" :key="index" class="problem-item">
							{{index + 1}}. {{item}}
						</view>
					</view>
				</view>

				<view class="audit-status" v-if="auditStatus === 'approved'">
					<image src="/static/audit-success.png" class="status-image"></image>
					<view class="status-title">审核已通过</view>
					<view class="status-desc">请完成签约以启用支付功能</view>

					<view class="qrcode-container">
						<image :src="signQrCode" class="qrcode-image" v-if="signQrCode"></image>
						<view class="qrcode-placeholder" v-else>
							<uni-icons type="refreshempty" size="40" color="#09b9a6"></uni-icons>
							<text>加载签约二维码中...</text>
						</view>
						<view class="qrcode-tip">请使用微信扫描二维码完成签约</view>
					</view>

					<view class="sign-steps">
						<view class="step-item">
							<view class="step-number">1</view>
							<view class="step-text">扫描上方二维码</view>
						</view>
						<view class="step-item">
							<view class="step-number">2</view>
							<view class="step-text">确认商户信息</view>
						</view>
						<view class="step-item">
							<view class="step-number">3</view>
							<view class="step-text">签署支付协议</view>
						</view>
					</view>
				</view>
			</view>
		</scroll-view>

		<!-- 底部按钮 -->
		<view class="footer" :class="{'footer-safe': isIPhoneX}">
			<view class="btn-group">
				<button class="prev-btn" @click="prevStep" v-if="currentStep > 1 && currentStep < 5">上一步</button>
				<button class="next-btn" @click="nextStep" v-if="currentStep < 4">下一步</button>
				<button class="submit-btn" @click="submitForm" v-if="currentStep === 4"
					:loading="isSubmitting">提交审核</button>
				<button class="modify-btn" @click="currentStep=1"
					v-if="currentStep === 5 && auditStatus === 'rejected'">修改资料</button>
			</view>
		</view>
	</view>
</template>

<script>
	import baseURL from '@/utils/BaseUrl.js'

	export default {
		data() {
			return {
				statusBarHeight: 0,
				currentStep: 1,
				progressSteps: ['商户信息', '法人证件', '资金账户', '店铺信息'],
				isSubmitting: false,
				auditStatus: '', // pending, approved, rejected
				auditRejectReason: '',
				auditProblems: [],
				signQrCode: '',

				// 商户信息
				merchantInfo: {
					name: '',
					licenseNo: '',
					mcc: '',
					district: [],
					detailAddr: ''
				},

				// 法人信息
				legalInfo: {
					name: '',
					idNo: '',
					certStart: '',
					certEnd: '',
					frontImage: '',
					backImage: ''
				},

				// 银行信息
				bankInfo: {
					accountName: '',
					accountNo: '',
					bankName: '',
					branchName: ''
				},

				// 店铺信息
				licenseImage: '',
				storePhotos: [{
						title: '门头照片',
						url: '',
						required: true
					},
					{
						title: '店内环境',
						url: '',
						required: true
					},
					{
						title: '收银台',
						url: '',
						required: true
					}
				],

				region: []
			}
		},
		onLoad() {
			this.initNavBar()
		},
		methods: {
			initNavBar() {
				const systemInfo = uni.getSystemInfoSync()
				this.statusBarHeight = systemInfo.statusBarHeight || 0
			},

			handleBack() {
				if (this.currentStep > 1) {
					this.currentStep--
				} else {
					uni.navigateBack()
				}
			},

			prevStep() {
				if (this.currentStep > 1) this.currentStep--
			},

			nextStep() {
				if (this.validateCurrentStep()) {
					this.currentStep++
				}
			},

			validateCurrentStep() {
				switch (this.currentStep) {
					case 1:
						if (!this.merchantInfo.name) {
							uni.showToast({
								title: '请输入商户名称',
								icon: 'none'
							})
							return false
						}
						if (!this.merchantInfo.licenseNo || this.merchantInfo.licenseNo.length !== 18) {
							uni.showToast({
								title: '请输入18位统一社会信用代码',
								icon: 'none'
							})
							return false
						}
						break
					case 2:
						if (!this.legalInfo.name) {
							uni.showToast({
								title: '请输入法人姓名',
								icon: 'none'
							})
							return false
						}
						if (!this.legalInfo.idNo) {
							uni.showToast({
								title: '请输入法人身份证号',
								icon: 'none'
							})
							return false
						}
						if (!this.legalInfo.frontImage) {
							uni.showToast({
								title: '请上传身份证人像面',
								icon: 'none'
							})
							return false
						}
						break
					case 3:
						if (!this.bankInfo.accountName) {
							uni.showToast({
								title: '请输入开户名称',
								icon: 'none'
							})
							return false
						}
						if (!this.bankInfo.accountNo) {
							uni.showToast({
								title: '请输入银行账号',
								icon: 'none'
							})
							return false
						}
						break
					case 4:
						if (!this.licenseImage) {
							uni.showToast({
								title: '请上传营业执照',
								icon: 'none'
							})
							return false
						}
						const missingPhotos = this.storePhotos.filter(p => p.required && !p.url)
						if (missingPhotos.length > 0) {
							uni.showToast({
								title: `请上传${missingPhotos[0].title}`,
								icon: 'none'
							})
							return false
						}
						break
				}
				return true
			},

			onRegionChange(e) {
				this.region = e.detail.value
				this.merchantInfo.district = e.detail.value
			},

			onCertStartChange(e) {
				this.legalInfo.certStart = e.detail.value
			},

			onCertEndChange(e) {
				this.legalInfo.certEnd = e.detail.value
			},

			async uploadIdCard(side) {
				try {
					const res = await uni.chooseImage({
						count: 1,
						sizeType: ['compressed'],
						sourceType: ['album', 'camera']
					})

					if (res.tempFilePaths.length > 0) {
						const filePath = res.tempFilePaths[0]

						// 压缩图片
						const compressed = await this.compressImage(filePath)

						// 更新对应面的图片
						if (side === 'front') {
							this.legalInfo.frontImage = compressed
						} else {
							this.legalInfo.backImage = compressed
						}
					}
				} catch (error) {
					console.error('上传身份证失败:', error)
					uni.showToast({
						title: '上传失败，请重试',
						icon: 'none'
					})
				}
			},

			async uploadLicense() {
				try {
					const res = await uni.chooseImage({
						count: 1,
						sizeType: ['compressed'],
						sourceType: ['album', 'camera']
					})

					if (res.tempFilePaths.length > 0) {
						const filePath = res.tempFilePaths[0]
						const compressed = await this.compressImage(filePath)
						this.licenseImage = compressed
					}
				} catch (error) {
					console.error('上传营业执照失败:', error)
					uni.showToast({
						title: '上传失败，请重试',
						icon: 'none'
					})
				}
			},

			async uploadStorePhoto(index) {
				try {
					const res = await uni.chooseImage({
						count: 1,
						sizeType: ['compressed'],
						sourceType: ['album', 'camera']
					})

					if (res.tempFilePaths.length > 0) {
						const filePath = res.tempFilePaths[0]
						const compressed = await this.compressImage(filePath)
						this.storePhotos[index].url = compressed
					}
				} catch (error) {
					console.error('上传店铺照片失败:', error)
				}
			},

			compressImage(filePath) {
				return new Promise((resolve) => {
					// 在小程序中使用压缩API
					// #ifdef MP-WEIXIN
					uni.compressImage({
						src: filePath,
						quality: 80,
						success: (res) => {
							resolve(res.tempFilePath)
						},
						fail: () => resolve(filePath)
					})
					// #endif

					// 在其他平台直接使用原图
					// #ifndef MP-WEIXIN
					resolve(filePath)
					// #endif
				})
			},

			deleteImage(type) {
				if (type === 'front') this.legalInfo.frontImage = ''
				if (type === 'back') this.legalInfo.backImage = ''
				if (type === 'license') this.licenseImage = ''
			},

			deleteStorePhoto(index) {
				this.storePhotos[index].url = ''
			},

			// 调用后端微信 OCR 接口（POST /ai/wx/*，multipart/form-data）
			// 说明：仓库里**不存在** this.$request（main.js 只往 Vue.prototype 注入了
			// $http/$get/$post/$baseUrl → 原实现必然抛 TypeError 并被 try/catch 吞掉），
			// 且 /api/ocr/idcard、/api/ocr/businessLicense 后端无此路由；
			// 线上确实注册的是 /ai/wx/*（微信开放平台 OCR，见 _backend_routes.txt）。
			callWxOcr(path, imagePath, extraFormData) {
				return new Promise((resolve) => {
					uni.uploadFile({
						url: baseURL + path,
						filePath: imagePath,
						name: 'image',
						header: {
							'Authorization': uni.getStorageSync('token') ? `Bearer ${uni.getStorageSync('token')}` : ''
						},
						// uni.uploadFile 的 formData 值必须是字符串（传 JS 布尔值会导致后端 500）
						formData: Object.assign({}, extraFormData),
						success: (res) => {
							let body = null
							try {
								body = typeof res.data === 'string' ? JSON.parse(res.data) : res.data
							} catch (e) {
								console.error('OCR 响应解析失败:', e, res)
							}
							// 后端业务异常是 HTTP 200 + body 里的 code/message，成败一律看 body
							resolve(body || {
								success: false,
								message: `请求失败（${res.statusCode}）`
							})
						},
						fail: (err) => {
							console.error('OCR 请求失败:', err)
							resolve({
								success: false,
								message: '网络异常，请重试'
							})
						}
					})
				})
			},

			// OCR识别身份证
			async ocrIdCard(side) {
				const imagePath = side === 'front' ? this.legalInfo.frontImage : this.legalInfo.backImage
				if (!imagePath) {
					uni.showToast({
						title: '请先上传身份证照片',
						icon: 'none'
					})
					return
				}

				uni.showLoading({
					title: '识别中...',
					mask: true
				})

				try {
					// 后端路由：POST /ai/wx/idcard（multipart：image 文件 + isFront 字符串）
					const result = await this.callWxOcr('/ai/wx/idcard', imagePath, {
						isFront: side === 'front' ? 'true' : 'false'
					})
					const data = result && result.data

					// 先关 loading 再弹提示（hideLoading 会连带关掉 toast 层）
					uni.hideLoading()

					if (result && result.success === true && data) {
						// 填充识别结果（字段名取自后端 IdCardOcrResult）
						if (side === 'front') {
							this.legalInfo.name = data.name || this.legalInfo.name
							this.legalInfo.idNo = data.idNumber || this.legalInfo.idNo
						} else {
							this.legalInfo.certStart = data.issueDate || this.legalInfo.certStart
							this.legalInfo.certEnd = data.expirationDate || this.legalInfo.certEnd
						}
						uni.showToast({
							title: '识别成功',
							icon: 'success'
						})
					} else {
						// 明确告知失败原因，不再让用户误以为"再点一次就好"
						console.error('身份证OCR失败:', result)
						uni.showToast({
							title: `识别失败：${(result && result.message) || '请手动填写'}`,
							icon: 'none',
							duration: 3000
						})
					}
				} catch (error) {
					uni.hideLoading()
					console.error('OCR识别失败:', error)
					uni.showToast({
						title: '识别失败，请手动填写',
						icon: 'none'
					})
				}
			},

			// OCR识别营业执照
			async ocrLicense() {
				if (!this.licenseImage) {
					uni.showToast({
						title: '请先上传营业执照照片',
						icon: 'none'
					})
					return
				}

				uni.showLoading({
					title: '识别中...',
					mask: true
				})

				try {
					// 后端路由：POST /ai/wx/yingyeimage（与 SubmitMaterials.vue 营业执照识别同一路由）
					const result = await this.callWxOcr('/ai/wx/yingyeimage', this.licenseImage, {})
					const data = result && result.data

					uni.hideLoading()

					if (result && result.success === true && data) {
						// 填充识别结果（字段名取自后端 BusinessLicenseOcrResult）
						this.merchantInfo.name = data.companyName || this.merchantInfo.name
						this.merchantInfo.licenseNo = data.socialCreditCode || this.merchantInfo.licenseNo
						uni.showToast({
							title: '识别成功',
							icon: 'success'
						})
					} else {
						console.error('营业执照OCR失败:', result)
						uni.showToast({
							title: `识别失败：${(result && result.message) || '请手动填写'}`,
							icon: 'none',
							duration: 3000
						})
					}
				} catch (error) {
					uni.hideLoading()
					console.error('OCR识别失败:', error)
					uni.showToast({
						title: '识别失败，请手动填写',
						icon: 'none'
					})
				}
			},

			async submitForm() {
				if (this.isSubmitting) return
				this.isSubmitting = true

				try {
					// 构建提交数据
					const formData = {
						merchant: {
							...this.merchantInfo
						},
						legal: {
							...this.legalInfo
						},
						bank: {
							...this.bankInfo
						},
						licenseImage: this.licenseImage,
						storePhotos: this.storePhotos.filter(p => p.url).map(p => p.url)
					}

					// 提交数据
					// const res = await this.$request({
					// 	url: '/api/merchant/register',
					// 	method: 'POST',
					// 	data: formData,
					// 	loading: true
					// })
					// res.success 
					if (true) {
						this.currentStep = 5
						this.auditStatus = 'pending'

						// 模拟审核过程
						setTimeout(() => {
							// 实际中应根据后台返回的状态
							const randomStatus = Math.random() > 0.3 ? 'approved' : 'rejected'
							this.auditStatus = randomStatus

							if (randomStatus === 'approved') {
								this.signQrCode = 'https://example.com/qrcode.jpg' // 实际应为后台返回的签约二维码
							} else {
								this.auditRejectReason = '营业执照信息不清晰'
								this.auditProblems = [
									'营业执照照片模糊，无法识别有效信息',
									'法人身份证有效期不足3个月',
									'门头照片未包含完整店铺招牌'
								]
							}
						}, 3000)
					} else {
						uni.showToast({
							title: '提交失败: ' + res.message,
							icon: 'none'
						})
					}
				} catch (error) {
					console.error('提交失败:', error)
					uni.showToast({
						title: '提交失败，请重试',
						icon: 'none'
					})
				} finally {
					this.isSubmitting = false
				}
			}
		}
	}
</script>

<style lang="scss" scoped>
	.container {
		display: flex;
		flex-direction: column;
		height: 100vh;
		background-color: #f7f7f7;
		box-sizing: border-box;
	}

	.nav-bar {
		background-color: #fff;
		color: #fff;

		.nav-content {
			display: flex;
			justify-content: center;
			align-items: center;
			padding: 30rpx;
			position: relative;
			height: 44px;
			color: #000;

			.back-btn {
				position: absolute;
				left: 30rpx;
				display: flex;
				align-items: center;
			}

			.nav-title {
				font-size: 36rpx;
				font-weight: bold;
			}
		}
	}

	.progress-container {
		padding: 20rpx 30rpx;
		background-color: #fff;

		.progress-bar {
			display: flex;
			justify-content: space-between;
			align-items: center;
			position: relative;

			&::before {
				content: '';
				position: absolute;
				top: 50%;
				left: 30rpx;
				right: 30rpx;
				height: 4rpx;
				background-color: #eee;
				z-index: 1;
			}

			.progress-item {
				display: flex;
				flex-direction: column;
				align-items: center;
				z-index: 2;
				position: relative;

				.step-number {
					width: 50rpx;
					height: 50rpx;
					border-radius: 50%;
					background-color: #eee;
					color: #999;
					display: flex;
					justify-content: center;
					align-items: center;
					font-size: 28rpx;
					margin-bottom: 10rpx;
					border: 2rpx solid #eee;
				}

				.step-title {
					font-size: 24rpx;
					color: #999;
					white-space: nowrap;
				}

				&.active {
					.step-number {
						background-color: #09b9a6;
						color: #fff;
						border-color: #09b9a6;
					}

					.step-title {
						color: #09b9a6;
					}
				}

				&.current {
					.step-number {
						border: 2rpx solid #09b9a6;
						background-color: #fff;
						color: #09b9a6;
					}
				}
			}
		}
	}

	.content {
		flex: 1;
		overflow: hidden;
		padding: 20rpx;
		box-sizing: border-box;

		/* #ifdef H5 */
		::v-deep ::-webkit-scrollbar {
			display: none;
			width: 0 !important;
			height: 0 !important;
			-webkit-appearance: none;
			background: transparent;
		}

		/* #endif */
	}

	.form-container {
		padding-bottom: 120rpx;
	}

	.section {
		margin-bottom: 20rpx;
		background-color: #fff;
		border-radius: 12rpx;
		padding: 30rpx;

		.section-title {
			font-size: 32rpx;
			font-weight: bold;
			margin-bottom: 30rpx;
			color: #333;
			position: relative;
			padding-left: 20rpx;

			&::before {
				content: '';
				position: absolute;
				left: 0;
				top: 50%;
				transform: translateY(-50%);
				width: 8rpx;
				height: 30rpx;
				background-color: #09b9a6;
				border-radius: 4rpx;
			}
		}
	}

	.form-item {
		margin-bottom: 30rpx;

		.form-label {
			font-size: 28rpx;
			color: #666;
			margin-bottom: 15rpx;
		}

		.form-input {
			height: 80rpx;
			font-size: 30rpx;
			border: 1rpx solid #eee;
			border-radius: 8rpx;
			padding: 0 20rpx;
			background-color: #f9f9f9;
		}

		.picker {
			height: 80rpx;
			line-height: 80rpx;
			font-size: 30rpx;
			border: 1rpx solid #eee;
			border-radius: 8rpx;
			padding: 0 20rpx;
			background-color: #f9f9f9;
			display: flex;
			justify-content: space-between;
			align-items: center;
		}

		.date-range {
			display: flex;
			align-items: center;

			.date-picker {
				flex: 1;
				height: 80rpx;
				line-height: 80rpx;
				font-size: 30rpx;
				border: 1rpx solid #eee;
				border-radius: 8rpx;
				padding: 0 20rpx;
				background-color: #f9f9f9;
				text-align: center;
				color: #999;
			}

			text {
				margin: 0 20rpx;
				color: #666;
			}
		}
	}

	.photo-upload-tips {
		font-size: 24rpx;
		color: #999;
		margin-bottom: 20rpx;
	}

	.photo-upload {
		display: flex;
		justify-content: space-between;

		.upload-item {
			width: 48%;

			&.single {
				width: 100%;
			}

			.upload-box {
				height: 200rpx;
				border: 1rpx dashed #ccc;
				border-radius: 8rpx;
				display: flex;
				justify-content: center;
				align-items: center;
				background-color: #f9f9f9;
				position: relative;
				overflow: hidden;

				.id-card-image {
					width: 100%;
					height: 100%;
				}

				.upload-placeholder {
					display: flex;
					flex-direction: column;
					align-items: center;

					.upload-tip {
						font-size: 24rpx;
						color: #999;
						margin-top: 10rpx;
					}
				}

				.delete-icon {
					position: absolute;
					top: 10rpx;
					right: 10rpx;
					width: 40rpx;
					height: 40rpx;
					background-color: rgba(0, 0, 0, 0.5);
					border-radius: 50%;
					display: flex;
					justify-content: center;
					align-items: center;
				}
			}
		}
	}

	.photo-upload-grid {
		display: flex;
		flex-wrap: wrap;
		margin: -10rpx;

		.grid-item {
			width: 33.33%;
			padding: 10rpx;
			box-sizing: border-box;

			.photo-title {
				font-size: 24rpx;
				color: #666;
				text-align: center;
				margin-bottom: 10rpx;
			}

			.upload-box {
				height: 180rpx;
				border: 1rpx dashed #ccc;
				border-radius: 8rpx;
				display: flex;
				justify-content: center;
				align-items: center;
				background-color: #f9f9f9;
				position: relative;
				overflow: hidden;

				.store-image {
					width: 100%;
					height: 100%;
				}

				.delete-icon {
					position: absolute;
					top: 10rpx;
					right: 10rpx;
					width: 40rpx;
					height: 40rpx;
					background-color: rgba(0, 0, 0, 0.5);
					border-radius: 50%;
					display: flex;
					justify-content: center;
					align-items: center;
				}
			}
		}
	}

	.footer {
		padding: 20rpx 30rpx;
		background-color: #fff;
		border-top: 1rpx solid #eee;

		&.footer-safe {
			padding-bottom: constant(safe-area-inset-bottom);
			padding-bottom: env(safe-area-inset-bottom);
		}

		.btn-group {
			display: flex;
			justify-content: space-between;

			button {
				flex: 1;
				height: 90rpx;
				line-height: 90rpx;
				font-size: 32rpx;
				border-radius: 8rpx;

				&.prev-btn {
					background-color: #f8f8f8;
					color: #666;
					margin-right: 20rpx;
				}

				&.next-btn,
				&.submit-btn {
					background-color: #09b9a6;
					color: #fff;
				}

				&[disabled] {
					opacity: 0.6;
				}
			}
		}
	}

	@media (min-width: 768px) {
		.container {
			max-width: 500px;
			margin: 0 auto;
		}
	}

	.required {
		color: #f56c6c;
		margin-left: 6rpx;
	}

	.form-tip {
		font-size: 24rpx;
		color: #999;
		margin-top: 10rpx;
		display: block;
	}

	.ocr-tip {
		font-size: 24rpx;
		color: #09b9a6;
		margin-left: 15rpx;
		font-weight: normal;
	}

	.upload-item {
		margin-bottom: 30rpx;

		.ocr-btn {
			margin-top: 15rpx;
			height: 60rpx;
			line-height: 60rpx;
			text-align: center;
			background-color: #f0f9ff;
			color: #09b9a6;
			border-radius: 8rpx;
			font-size: 26rpx;
		}
	}

	.license-image {
		width: 100%;
		height: 300rpx;
		border-radius: 8rpx;
	}

	/* 审核状态样式 */
	.audit-container {
		padding: 40rpx 30rpx;
	}

	.audit-status {
		text-align: center;
		padding: 40rpx 0;

		.status-image {
			width: 200rpx;
			height: 200rpx;
			margin-bottom: 30rpx;
		}

		.status-title {
			font-size: 40rpx;
			font-weight: bold;
			margin-bottom: 20rpx;
			color: #333;
		}

		.status-reason {
			color: #f56c6c;
			font-size: 32rpx;
			margin: 20rpx 0;
			padding: 20rpx;
			background: #fef0f0;
			border-radius: 8rpx;
		}

		.status-desc {
			font-size: 30rpx;
			color: #666;
			margin-bottom: 10rpx;
		}

		.status-tip {
			font-size: 26rpx;
			color: #999;
			margin-top: 40rpx;
		}

		.problem-list {
			text-align: left;
			margin-top: 40rpx;
			padding: 30rpx;
			background: #f9f9f9;
			border-radius: 12rpx;

			.problem-item {
				font-size: 28rpx;
				color: #f56c6c;
				line-height: 1.8;
			}
		}
	}

	.qrcode-container {
		margin: 40rpx auto;
		padding: 30rpx;
		background: #fff;
		border-radius: 16rpx;
		display: inline-block;

		.qrcode-image {
			width: 400rpx;
			height: 400rpx;
		}

		.qrcode-placeholder {
			width: 400rpx;
			height: 400rpx;
			display: flex;
			flex-direction: column;
			justify-content: center;
			align-items: center;
			background: #f9f9f9;
			color: #999;
		}

		.qrcode-tip {
			font-size: 26rpx;
			color: #666;
			margin-top: 20rpx;
		}
	}

	.sign-steps {
		display: flex;
		justify-content: space-around;
		margin-top: 50rpx;

		.step-item {
			display: flex;
			flex-direction: column;
			align-items: center;
			width: 30%;

			.step-number {
				width: 60rpx;
				height: 60rpx;
				line-height: 60rpx;
				text-align: center;
				background: #09b9a6;
				color: #fff;
				border-radius: 50%;
				font-size: 32rpx;
				margin-bottom: 20rpx;
			}

			.step-text {
				font-size: 26rpx;
				color: #666;
				text-align: center;
			}
		}
	}

	.modify-btn {
		background: #09b9a6;
		color: #fff;
		height: 90rpx;
		line-height: 90rpx;
		font-size: 32rpx;
		border-radius: 8rpx;
		flex: 1;
	}
</style>