<template>
	<view class="container">
		<!-- VIP权益检查弹窗 -->
		<VipRelease ref="vip_release" @close="onVipClose" title="开通VIP即可复制相册网址" description="开通会员，轻松分享您的专属相册" />

		<!-- 顶部导航栏 -->
		<view class="nav-bar" :style="{ 'padding-top': statusBarHeight + 'px' }">
			<!-- 背景图 - 支持长按查看大图 -->
			<image
				v-if="profileLoaded"
				class="nav-bg"
				:key="backgroundImageUrl"
				:src="backgroundImageUrl"
				mode="aspectFill"
				@longpress="viewBackgroundImage"
			/>

			<!-- 相机图标按钮 - 右上角 -->
			<!-- <view class="camera-btn" @click="showBackgroundMenu">
				<u-icon name="camera-fill" size="48" color="#fff"></u-icon>
			</view> -->

			<view class="nav-content">
				<u-icon @click="goBack" class="back-arrow" name="arrow-left" size="45"></u-icon>
				<view class="user-avatar">

					<view class="avatar-container" @click="uploadUserAvatar">
						<u-avatar class="avatar" :src="avatarUrl" size="120" mode="circle" />
						<view class="nickName">
							<view class="label">{{ userInfo.nickname || "用户昵称" }}</view>
						</view>
					</view>
				</view>
			</view>
			<!-- 主要内容区域 -->
			<scroll-view class="content" scroll-y :scroll-with-animation="true">
				<!-- 用户信息区域 -->
				<view class="user-info">
					<view class="card">
						<view class="info-row" @click="copyAlbumUrl(userInfo.username)">
							<text class="label">账号：</text>
							<text class="input">{{
                  userInfo.username || ""
                }}</text>
						</view>
						<view class="info-row">
							<text class="label">昵称</text>
							<input class="input" v-model="userInfo.nickname" placeholder="请输入昵称"
								placeholder-class="placeholder" :adjust-position="false" />
						</view>
					</view>
					<view class="card">
						<view class="info-row" v-if="isSeller">
							<text class="label">微信二维码</text>
							<view class="avatar-container" @click="openWeChatContactPopup">
								<image v-if="weChatQrDisplay" class="qr-thumb" :src="weChatQrDisplay" mode="aspectFill" />
								<view v-else class="qr-thumb-placeholder">+</view>
							</view>
						</view>
						<view class="info-row">
							<text class="label">QQ</text>
							<input class="input" v-model="userInfo.qqNumber" placeholder="请输入qq号"
								placeholder-class="placeholder" :adjust-position="false" />
						</view>

						<view class="info-row">
							<text class="label">手机</text>
							<input class="input" v-model="userInfo.phone" placeholder="请输入手机号"
								placeholder-class="placeholder" type="number" :adjust-position="false" />
						</view>
					</view>

					<!-- @click="copyAlbumUrl('相册地址')" -->
					<view class="card">
						<view class="info-row clickable" @click="copyAlbumUrl()">
							<text class="label" style="width: 200rpx">复制相册网址</text>
							<text class="album-url-text">{{ albumShareUrl || '暂未开通' }}</text>
						</view>
						<!-- 个人简介 -->
						<view class="bio-section">
							<textarea class="bio-input" v-model="userInfo.memo" placeholder="这个家伙很懒，什么也没有留下。"
								placeholder-class="placeholder" maxlength="500" :auto-height="true"
								:adjust-position="false" :show-confirm-bar="false"></textarea>
							<text class="word-count">{{ memoLength }}/500</text>
						</view>
					</view>
				</view>
			</scroll-view>

			<!-- 底部固定按钮 -->
			<view class="footer" v-if="!shouldHideButtons">
				<button class="btn preview-btn" hover-class="btn-hover" @click="previewAlbum">
					相册预览
				</button>
				<button class="btn save-btn" hover-class="btn-hover" @click="saveInfo">
					保存
				</button>
			</view>

			<u-popup v-model="showWeChatAvatarPopup" mode="center" border-radius="24" width="84%">
				<view style="padding: 30rpx;">
					<view style="font-size: 32rpx; font-weight: bold;">使用微信头像</view>
					<view style="margin-top: 18rpx; font-size: 26rpx; color: #666;">点击下方按钮选择微信头像</view>
					<!-- #ifdef MP-WEIXIN -->
					<button open-type="chooseAvatar" @chooseavatar="onChooseWeChatAvatar"
						style="margin-top: 22rpx; height: 80rpx; line-height: 80rpx; font-size: 28rpx; border-radius: 12rpx; background: #3576f5; color: #fff;">选择微信头像</button>
					<!-- #endif -->
					<view style="display: flex; justify-content: flex-end; margin-top: 20rpx;">
						<button @click="showWeChatAvatarPopup = false"
							style="height: 72rpx; line-height: 72rpx; font-size: 28rpx; padding: 0 28rpx; border-radius: 12rpx; background: #f3f3f3; color: #333;">取消</button>
					</view>
				</view>
			</u-popup>

			<u-popup v-model="showWeChatContactPopup" mode="bottom" border-radius="32">
				<view class="wechat-contact-sheet">
					<view class="wechat-contact-header">
						<view class="wechat-contact-cancel" @tap="closeWeChatContactPopup">取消</view>
						<view class="wechat-contact-title">联系微信</view>
						<view class="wechat-contact-save" :class="{ disabled: !userInfo.qrCodeUrl }" @tap="saveWeChatContact">保存</view>
					</view>

					<view class="wechat-contact-uploader" @tap="chooseWeChatQrCode">
						<image v-if="weChatQrDisplay" :src="weChatQrDisplay" class="wechat-contact-qrcode" mode="aspectFit"></image>
						<view v-else class="wechat-contact-uploader-placeholder">
							<view class="wechat-contact-plus">+</view>
							<view class="wechat-contact-uploader-text">上传微信二维码(必填)</view>
						</view>
					</view>

					<view class="wechat-contact-field">
						<view class="wechat-contact-label">微信号</view>
						<input class="wechat-contact-input" v-model="userInfo.wxNumber" placeholder="选填，与二维码同账号" :adjust-position="false" />
					</view>
					<view class="wechat-contact-safe"></view>
				</view>
			</u-popup>
		</view>
	</view>
</template>

<script>
	import {
		uploadUrl
	} from '@/utils/BaseUrl';
	import { getCurrentUserId } from '@/utils/contact.js'
	import VipRelease from "@/components/Vip/release.vue";
	export default {
		components: {
			VipRelease
		},
		data() {
			return {
				statusBarHeight: 0,
				navBarHeight: 44, // 默认值
				menuButtonHeight: 32, // 微信小程序胶囊按钮高度
				showWeChatAvatarPopup: false,
				showWeChatContactPopup: false,
				// 相册私密性设置
				albumVisibility: null, // '所有人可见' | '密码访问'
				currentUserId: null,
				targetUserId: null,
				shopBannerUrl: null,
				profileLoaded: false,
				// 真实相册网址（后端 /shop/my-shop/link-info 的 fullUrl）
				albumShareUrl: '',
				userInfo: {
					nickname: "",
					username: '',
					userAvatar: "",
					avatarUrl: "", // 后端返回的头像地址
					email: "",
					wxNumber: "",
					qqNumber: "",
					qrCodeUrl: "",
					phone: "",
					memo: '',
					backgroundImageName: '' // 背景图文件名
				},
			};
		},
		computed: {
			isSeller() {
				return this.$store.state.isSeller;
			},
			// 用户头像，后端返回字段为 avatarUrl，兼容旧字段 userAvatar
			avatarUrl() {
				return this.userInfo.avatarUrl || this.userInfo.userAvatar || '';
			},
			isOwner() {
				if (!this.targetUserId) return true;
				if (!this.currentUserId) return false;
				return String(this.targetUserId) === String(this.currentUserId);
			},
			weChatQrDisplay() {
				return this.toDisplayUrl(this.userInfo.qrCodeUrl);
			},
			// 背景图URL（数据未就绪时返回空字符串，避免首帧加载不存在的默认图导致 H5 端 image 组件进入错误态）
			backgroundImageUrl() {
				if (this.shopBannerUrl) return this.shopBannerUrl;
				console.log("是否调用？")
				if (this.userInfo.backgroundImageName) {
					return `${uploadUrl}${this.userInfo.backgroundImageName.replace(/\/uploads\//g, '')}`;
				}
				// 默认背景图：放在资源服务器上，避免占用小程序主包大小
				return 'https://qaw.wwyxc.xyz/api/files/images/public/backgroundBg.jpg';
			},
			shouldHideButtons() {
				if (this.isOwner) return false;
				if (this.albumVisibility === null) return true;
				return this.albumVisibility === '密码访问';
			},
			memoLength() {
				return ((this.userInfo && this.userInfo.memo) || "").length;
			},
		},
		onLoad(options = {}) {
			this.initNavBar();
			this.currentUserId = getCurrentUserId();
			this.targetUserId = options && (options.userId || options.targetUserId) ? (options.userId || options.targetUserId) : null;
			// 并行加载数据（不阻塞渲染，渲染后通过 v-if 等待数据就绪才展示背景图）
			this.info();
			this.getAlbumSettings();
			this.loadShopBackground();
			this.loadAlbumShareUrl();
		},
		async onShow() {
			// 等待组件挂载完成
			await this.$nextTick();
			// 检查VIP权益，弹窗显示后由组件处理
			if (this.$refs.vip_release) {
				await this.$refs.vip_release.getconfig();
			}
		},
		methods: {
			// VIP弹窗关闭时返回上一页
			onVipClose() {
				uni.navigateBack();
			},
			toDisplayUrl(pathOrUrl) {
				if (!pathOrUrl) return '';
				if (/^https?:\/\//i.test(pathOrUrl)) return pathOrUrl;
				return `${uploadUrl}${String(pathOrUrl).replace(/\/uploads\//g, '')}`;
			},
			
			// onLoad 中增加 shop 数据加载
			async loadShopBackground() {
			    try {
			        const shopLink = this.userInfo.shopLink || this.targetUserId; // 根据实际获取 shopLink
			        if (!shopLink) return;
			        const res = await this.$get(`/shop/${shopLink}`, {}, { showLoading: false });
			        if (res && res.data && res.data.banner && res.data.banner.length > 0) {
			            this.shopBannerUrl = this.toDisplayUrl(res.data.banner[0]);
			        }
			    } catch (e) { /* ignore */ }
			},
			
			// 获取用户信息
			async info() {
				try {
					// ✅ 根据 targetUserId 决定请求哪个用户的 profile
					        let url = "/user/profile";
					        if (this.targetUserId && !this.isOwner) {
					            url = `/user/profile/${this.targetUserId}`;
					        }
					
					const data = await this.$get(url, {}, {
						showLoading: false,
					});

					if (data && data.data) {
						const keepAvatarDocId = this.userInfo.avatarDocId
						const keepQrCodeDocId = this.userInfo.qrCodeDocId
						// 直接替换对象，确保 Vue 能追踪新增字段的响应式变化
						this.userInfo = { ...this.userInfo, ...data.data };
						if (!this.userInfo.avatarDocId && keepAvatarDocId) {
							this.userInfo.avatarDocId = keepAvatarDocId
						}
						if (!this.userInfo.qrCodeDocId && keepQrCodeDocId) {
							this.userInfo.qrCodeDocId = keepQrCodeDocId
						}
						// 优先使用接口返回的 avatarUrl；如果没有且只有 avatarName，再拼接 URL
						if (!this.userInfo.avatarUrl && data.data.avatarName) {
							this.userInfo.userAvatar =
								`${uploadUrl}${data.data.avatarName.replace(/\/uploads\//g, '')}`
						}
						console.log(this.userInfo.avatarUrl, "this.userInfo.avatarUrl")

					}
				} catch (err) {

				} finally {
					this.profileLoaded = true;
				}
			},
			// 获取相册私密性设置
			async getAlbumSettings() {
				try {
					const userId = this.targetUserId || this.currentUserId;
					const response = await this.$get('/user/album/settings', { userId: userId }, {
						showLoading: false,
					});
					
					if (response && response.data) {
						// 0: 所有人可见, 1: 密码访问
						const visibility = response.data.albumVisibility;
						
						if (visibility === 0) {
							this.albumVisibility = '所有人可见';
						} else if (visibility === 1) {
							this.albumVisibility = '密码访问';
						}
					}
				} catch (error) {
					console.error('获取相册设置失败:', error);
					// 默认设置为所有人可见
					this.albumVisibility = '所有人可见';
				}
			},
			// 点击头像上传图片
			// ✅ P1-PROFILE-5修复: 移除调试代码
			async uploadUserAvatar() {
				try {
					const {
						tapIndex
					} = await uni.showActionSheet({
						itemList: ['拍摄', '从相册选择', '使用微信头像']
					})

					if (tapIndex === 0) {
						await this.uploadUserImage({
							sourceType: ['camera']
						})
						return
					}
					if (tapIndex === 1) {
						await this.uploadUserImage({
							sourceType: ['album']
						})
						return
					}
					if (tapIndex === 2) {
						this.openWeChatAvatarPicker()
					}
				} catch (e) {}
			},
			async uploadUserImage(options = {}) {
				try {
					const res = await uni.chooseImage({
						count: 1,
						...options
					})
					const filePath = res.tempFilePaths[0]

					const result = await this.$image.upload('/local-file/upload/dto', filePath, {
						path: 'images/avatar',
						sourceType: 1
					})
					if(result.code==200){
						uni.showToast({
							title: "头像上传成功",
							icon: "success",
						});
						this.userInfo.avatarName = result.data.filePath
						this.userInfo.avatarDocId = result.data.docId
						this.userInfo.userAvatar = this.toDisplayUrl(result.data.filePath)
						return result.data.filePath
					}else{
						uni.showToast({
							title: result.message,
							icon: "error",
						});
					}
					
				} catch (error) {
					console.error('上传失败:', error)
				}
			},
			openWeChatAvatarPicker() {
				// #ifdef MP-WEIXIN
				this.showWeChatAvatarPopup = true
				// #endif

				// #ifndef MP-WEIXIN
				uni.showToast({
					title: '仅支持微信小程序使用微信头像',
					icon: 'none'
				})
				// #endif
			},
			async onChooseWeChatAvatar(e) {
				// #ifdef MP-WEIXIN
				const avatarUrl = e && e.detail && e.detail.avatarUrl
				if (!avatarUrl) {
					uni.showToast({
						title: '未获取到微信头像',
						icon: 'none'
					})
					return
				}

				this.showWeChatAvatarPopup = false

				try {
					uni.showLoading({
						title: '设置中...',
						mask: true
					})

					const result = await this.$image.upload('/local-file/upload/dto', avatarUrl, {
						path: 'images/avatar',
						sourceType: 1
					})

					if (!result || !result.data || !result.data.filePath) {
						throw new Error('upload failed')
					}

					this.userInfo.avatarName = result.data.filePath
					this.userInfo.avatarDocId = result.data.docId
					this.userInfo.userAvatar = this.toDisplayUrl(result.data.filePath)
					uni.showToast({
						title: '已使用微信头像',
						icon: 'success'
					})
				} catch (error) {
					uni.showToast({
						title: '设置微信头像失败',
						icon: 'none'
					})
				} finally {
					try {
						uni.hideLoading()
					} catch (e) {}
				}
				// #endif
			},
			openWeChatContactPopup() {
				this.showWeChatContactPopup = true
			},
			closeWeChatContactPopup() {
				this.showWeChatContactPopup = false
			},
			async chooseWeChatQrCode() {
				try {
					const res = await uni.chooseImage({
						count: 1,
						sourceType: ['album', 'camera']
					})
					const filePath = res.tempFilePaths[0]
					uni.showLoading({
						title: '上传中...',
						mask: true
					})
					const result = await this.$image.upload('/local-file/upload/dto', filePath, {
						path: 'images/qrcode',
						sourceType: 1
					})
					uni.hideLoading()
					if (result && result.data && result.data.filePath) {
						this.userInfo.qrCodeDocId = result.data.docId
						this.userInfo.qrCodeUrl = result.data.filePath
					}
				} catch (error) {
					try {
						uni.hideLoading()
					} catch (e) {}
				}
			},
			async saveWeChatContact() {
				if (!this.userInfo.qrCodeDocId) {
					uni.showToast({
						title: '请先上传微信二维码',
						icon: 'none'
					})
					return
				}
				try {
					const payload = {
						wxNumber: this.userInfo.wxNumber || '',
						qrCodeDocId: this.userInfo.qrCodeDocId
					}
					const res = await this.$post('/user/profile', payload, {
						showLoading: false
					})
					if (res && res.success) {
						uni.showToast({
							title: '已保存微信联系信息',
							icon: 'success'
						})
						this.closeWeChatContactPopup()
						await this.info()
						return
					}
					uni.showToast({
						title: (res && res.message) || '保存失败',
						icon: 'none'
					})
				} catch (e) {
					uni.showToast({
						title: '保存失败',
						icon: 'none'
					})
				}
			},
			initNavBar() {
				const systemInfo = uni.getSystemInfoSync();
				this.statusBarHeight = systemInfo.statusBarHeight || 0;

				// #ifdef MP-WEIXIN
				const menuButtonInfo = uni.getMenuButtonBoundingClientRect();
				this.navBarHeight =
					(menuButtonInfo.top - this.statusBarHeight) * 2 + menuButtonInfo.height;
				this.menuButtonHeight = menuButtonInfo.height;
				// #endif

				// #ifdef MP-ALIPAY
				this.navBarHeight = 44;
				// #endif

				// #ifdef MP-TOUTIAO
				this.navBarHeight = 48;
				// #endif

				// #ifdef MP-BAIDU
				this.navBarHeight = 48;
				// #endif

				// 设置CSS变量
				uni.$emit("updateHeaderHeight", this.navBarHeight + this.statusBarHeight);
			},
			goBack() {
				uni.navigateBack();
			},
			/** 加载真实相册网址（他人资料页不展示本人相册链接） */
			async loadAlbumShareUrl() {
				if (this.targetUserId && !this.isOwner) return;
				try {
					const res = await this.$get('/shop/my-shop/link-info', {}, {
						showLoading: false,
						showError: false,
					});
					if (res && (res.success || res.code === 200) && res.data) {
						// fullUrl 恒为平台相册链接（自有域名不替换）
						this.albumShareUrl = res.data.fullUrl || '';
					}
				} catch (e) {
					console.warn('[albuminfo] 获取相册网址失败', e);
				}
			},
			async copyAlbumUrl(data) {
				// 不传参时复制真实相册网址；传参（如账号行）时复制该值
				const value = typeof data === "string" && data ? data : this.albumShareUrl;
				if (!value) {
					uni.showToast({
						title: "暂未获取到相册网址",
						icon: "none",
					});
					return;
				}
				// 检查VIP权益
				const vipOk = await this.$refs.vip_release.getconfig();
				if (!vipOk) return;

				uni.setClipboardData({
					data: value,
					success: () => {
						uni.showToast({
							title: "复制成功",
							icon: "none",
						});
					},
					fail: (err) => {
						console.error("复制失败:", err);
						// #ifdef H5
						try {
							const textarea = document.createElement("textarea");
							textarea.value = value;
							document.body.appendChild(textarea);
							textarea.select();
							document.execCommand("copy");
							document.body.removeChild(textarea);
							uni.showToast({
								title: "复制成功",
								icon: "none",
							});
						} catch (e) {
							uni.showToast({
								title: "复制失败",
								icon: "none",
							});
						}
						// #endif
					},
				});
			},
			previewAlbum() {
				// #ifdef MP-WEIXIN
				uni.previewImage({
					urls: ["https://example.com/album/preview.jpg"],
				});
				// #endif
				// #ifdef H5 || APP
				window.open("https://example.com/album/preview", "_blank");
				// #endif
			},
			// ✅ P1-PROFILE-5修复: 移除调试代码
			// 注意：phone/email 在库里有唯一约束(uk_phone)，传空字符串会导致 Duplicate entry '' 报错，故空值不传
			async saveInfo() {
				if (!this.validateForm()) {
					return;
				}
				try {
					const payload = {
						nickname: this.userInfo.nickname,
						wxNumber: this.userInfo.wxNumber ?? '',
						qqNumber: this.userInfo.qqNumber ?? '',
						avatarName: this.userInfo.avatarName,
						avatarDocId: this.userInfo.avatarDocId,
						gender: this.userInfo.gender,
						country: this.userInfo.country ?? '',
						province: this.userInfo.province ?? '',
						city: this.userInfo.city ?? '',
						memo: this.userInfo.memo ?? '',
						backgroundImageName: this.userInfo.backgroundImageName ?? '',
						qrCodeDocId: this.userInfo.qrCodeDocId
					}
					// 唯一键字段：仅在有值时传入，避免传 "" 触发 uk_phone 重复
					if (this.userInfo.email != null && this.userInfo.email !== '') payload.email = this.userInfo.email
					if (this.userInfo.phone != null && this.userInfo.phone !== '') payload.phone = this.userInfo.phone
					const result = await this.$post(
						"/user/profile",
						payload, {
							showLoading: false,
						}
					);
					uni.showToast({
						title: "保存成功",
						icon: "success",
					});
					await this.info();
				} catch (error) {
					uni.showToast({
						title: "保存失败",
						icon: "none",
					});
				}
			},
			/**
			 * 长按查看背景图大图
			 */
			viewBackgroundImage() {
				if (this.userInfo.backgroundImageName) {
					uni.previewImage({
						urls: [this.backgroundImageUrl],
						current: 0
					});
				} else {
					uni.showToast({
						title: '当前使用默认背景图',
						icon: 'none'
					});
				}
			},

			/**
			 * 显示背景图操作菜单
			 */
			showBackgroundMenu() {
				const itemList = this.userInfo.backgroundImageName
					? ['上传新背景图', '查看背景图', '删除背景图', '取消']
					: ['上传背景图', '取消'];

				uni.showActionSheet({
					itemList: itemList,
					success: (res) => {
						const tapIndex = res.tapIndex;
						if (this.userInfo.backgroundImageName) {
							// 有背景图的情况
							switch (tapIndex) {
								case 0: // 上传新背景图
									this.uploadBackgroundImage();
									break;
								case 1: // 查看背景图
									this.viewBackgroundImage();
									break;
								case 2: // 删除背景图
									this.deleteBackgroundImage();
									break;
							}
						} else {
							// 无背景图的情况
							if (tapIndex === 0) {
								this.uploadBackgroundImage();
							}
						}
					}
				});
			},

			/**
			 * 上传背景图
			 */
			async uploadBackgroundImage() {
				try {
					const res = await uni.chooseImage({
						count: 1,
						sizeType: ['compressed'], // 压缩图
						sourceType: ['album', 'camera']
					});

					const filePath = res.tempFilePaths[0];

					uni.showLoading({
						title: '上传中...',
						mask: true
					});

					const result = await this.$image.upload('/local-file/upload/dto', filePath, {
						path: 'images/background',
						sourceType: 1
					});

					uni.hideLoading();

					if (result && result.data && result.data.filePath) {
						this.userInfo.backgroundImageName = result.data.filePath;

						uni.showToast({
							title: '背景图上传成功',
							icon: 'success'
						});

						// 自动保存
						await this.saveInfo();
					} else {
						throw new Error('上传失败');
					}
				} catch (error) {
					uni.hideLoading();
					console.error('上传背景图失败:', error);
					uni.showToast({
						title: '上传失败，请重试',
						icon: 'none'
					});
				}
			},

			/**
			 * 删除背景图
			 */
			deleteBackgroundImage() {
				uni.showModal({
					title: '提示',
					content: '确定要删除背景图吗？删除后将恢复默认背景',
					success: async (res) => {
						if (res.confirm) {
							try {
								this.userInfo.backgroundImageName = '';

								// 自动保存
								await this.saveInfo();

								uni.showToast({
									title: '背景图已删除',
									icon: 'success'
								});
							} catch (error) {
								console.error('删除背景图失败:', error);
								uni.showToast({
									title: '删除失败，请重试',
									icon: 'none'
								});
							}
						}
					}
				});
			},
			validateForm() {
				if (
					this.userInfo.phone &&
					!/^1[3-9]\d{9}$/.test(this.userInfo.phone)
				) {
					uni.showToast({
						title: "请输入正确的手机号",
						icon: "none",
					});
					return false;
				}

				// ✅ P1-PROFILE-5修复: 修正邮箱验证正则表达式
				// if (
				// 	this.userInfo.email &&
				// 	!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(this.userInfo.email)
				// ) {
				// 	uni.showToast({
				// 		title: "请输入正确的邮箱",
				// 		icon: "none",
				// 	});
				// 	return false;
				// }

				return true;
			},
		},
	};
</script>

<style lang="scss">
	/* 全局样式 */
	page {
		background-color: #fff;
	}

	.container {
		display: flex;
		flex-direction: column;
		// height: 100vh;
		position: relative;
		background-color: #00a8ff;
	}

	/* 导航栏样式 */
	.nav-bar {
		//影响背景图
		//background-color: #ffffff;
		position: relative; // 添加相对定位，用于相机按钮定位
	}

	/* 相机按钮样式 - 右上角 */
	.camera-btn {
		position: absolute;
		right: 30rpx;
		top: 30rpx;
		z-index: 10;
		width: 80rpx;
		height: 80rpx;
		background: rgba(0, 0, 0, 0.3);
		backdrop-filter: blur(10rpx);
		border-radius: 50%;
		display: flex;
		align-items: center;
		justify-content: center;
		transition: all 0.3s ease;

		&:active {
			background: rgba(0, 0, 0, 0.5);
			transform: scale(0.95);
		}
	}

	.nav-content {
		position: relative;
		display: flex;
		justify-content: center;
		align-items: flex-start;
		padding: 30rpx;
		padding-top: 2rem;
		height: 12rem;
		border-radius: 0 0 20px 20px;
	}

	.back-arrow {
		position: absolute;
		left: 30rpx;
		top: 30rpx;
		z-index: 2;
	}

	.nav-bg {
		position: absolute;
		left: 0;
		top: 0;
		width: 100%;
		height: 100%;
		z-index: 0;
	}

	.nav-content>view:not(.nav-bg) {
		position: relative;
		z-index: 1;
	}

	.nav-title {
		font-size: 36rpx;
		font-weight: bold;
	}

	/* 头部样式 */
	.header {
		display: flex;
		align-items: flex-end;
		position: fixed;
		top: 0;
		left: 0;
		right: 0;
		background-color: #ffffff;
		z-index: 999;
		border-bottom: 1px solid #eee;
		box-sizing: content-box;

		.back-btn {
			position: absolute;
			left: 0;
			bottom: 0;
			padding: 0 15px;
			font-size: 20px;
			color: #333;
			z-index: 1;
			display: flex;
			align-items: center;

			.iconfont {
				font-size: 24px;
			}
		}

		.title {
			flex: 1;
			text-align: center;
			font-size: 18px;
			font-weight: bold;
			white-space: nowrap;
			overflow: hidden;
			text-overflow: ellipsis;
			padding: 0 50px;
		}
	}

	/* 内容区域样式 */
	.content {
		flex: 1;
		// padding: 15px;
		overflow: hidden;
		box-sizing: border-box;
		/* #ifdef H5 */
		-webkit-overflow-scrolling: touch;
		padding-bottom: 200rpx;
		/* #endif */
	}

	.user-info {
		background-color: #fff;
		border-radius: 15px;
		padding: 25px 15px 15px;
		position: relative;
		top: -15px;
		margin-bottom: 15px;
		box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);
	}

	.info-row {
		display: flex;
		align-items: center;
		padding: 12px 0;
		border-bottom: 1px solid #f0f0f0;
		justify-content: space-between;

		&:last-child {
			border-bottom: none;
		}

		.label {
			width: 80px;
			font-size: 15px;
			color: #333;
			flex-shrink: 0;
		}

		.input {
			flex: 1;
			font-size: 15px;
			color: #333;
			padding: 5px 0;
			min-height: 20px;
			/* #ifdef H5 */
			outline: none;
			border: none;
			/* #endif */
		}

		.avatar-container {
			flex-shrink: 0;
		}

		.avatar {
			width: 50px;
			height: 50px;
			border-radius: 50%;
			border: 1px solid #f0f0f0;
		}

		.avatar-placeholder {
			width: 50px;
			height: 50px;
			border-radius: 50%;
			border: 1px dashed #d9d9d9;
			display: flex;
			align-items: center;
			justify-content: center;
			color: #999;
			font-size: 26px;
			background: #fafafa;
		}

		.qr-thumb {
			width: 50px;
			height: 50px;
			border-radius: 8px;
			border: 1px solid #f0f0f0;
			background: #fff;
		}

		.qr-thumb-placeholder {
			width: 50px;
			height: 50px;
			border-radius: 8px;
			border: 1px dashed #d9d9d9;
			display: flex;
			align-items: center;
			justify-content: center;
			color: #999;
			font-size: 26px;
			background: #fafafa;
		}

		.nickname {
			font-size: 16px;
			font-weight: bold;
			color: #333;
		}

		.iconfont {
			font-size: 16px;
			color: #999;
		}
	}

	/* 相册网址：单行省略，避免长链接把行撑开 */
	.album-url-text {
		flex: 1;
		min-width: 0;
		font-size: 15px;
		color: #999;
		text-align: right;
		white-space: nowrap;
		overflow: hidden;
		text-overflow: ellipsis;
	}

	.clickable {
		cursor: pointer;

		&:active {
			background-color: #f5f5f5;
			opacity: 0.8;
		}

		/* #ifdef H5 */
		&:hover {
			background-color: #f9f9f9;
		}

		/* #endif */
	}

	.account-row {
		// padding: 12px 0;
		display: flex;
		justify-content: center;
		font-size: 15px;

		.account-label {
			color: #333;
		}

		.account-value {
			color: #4a90e2;
		}
	}

	/* 个人简介样式 */
	.bio-section {
		border-radius: 10px;
		padding: 15px;
		// box-shadow: 0 1px 3px rgba(0, 0, 0, 0.05);

		.bio-input {
			width: 100%;
			font-size: 15px;
			color: #333;
			min-height: 100px;
			line-height: 1.5;
			/* #ifdef H5 */
			resize: none;
			border: none;
			outline: none;
			/* #endif */
		}

		.word-count {
			text-align: right;
			font-size: 12px;
			color: #999;
			margin-top: 5px;
		}
	}

	/* 底部按钮样式 */
	.footer {
		display: flex;
		padding: 10px 15px 30px;
		padding-bottom: 20px;
		background-color: #fff;
		border-top: 1px solid #eee;
		position: fixed;
		bottom: 0;
		left: 0;
		right: 0;
		z-index: 99;
		box-sizing: border-box;

		.btn {
			flex: 1;
			height: 45px;
			line-height: 45px;
			font-size: 16px;
			border-radius: 9rem;
			margin: 0 5px;
			transition: all 0.3s;

			&::after {
				border: none;
			}
		}

		.btn-hover {
			opacity: 0.8;
			transform: scale(0.98);
		}

		.preview-btn {
			background-color: #f0f4f7;
			color: #333;
		}

		.save-btn {
			background-color: #409eff;
			color: #fff;
		}
	}

	/* 安全区域适配 */
	.safe-area-inset-bottom {
		// padding-bottom: constant(safe-area-inset-bottom);
		// padding-bottom: calc(20rpx + env(safe-area-inset-bottom));
		padding-bottom: 30px;
	}

	/* 占位符样式 */
	.placeholder {
		color: #999;
		font-size: 30rpx;
	}

	.user-avatar {
		position: relative;

		.avatar-container {
			flex-shrink: 0;
			display: flex;
			align-items: center;
			justify-content: center;
			flex-direction: column;
			position: absolute;
			top: 40%;
			left: 50%;
			transform: translate(-50%, -50%);
		}

		.avatar {
			width: 60px;
			height: 60px;
			border-radius: 50%;
			border: 1px solid #f0f0f0;
		}

		.nickName {
			margin-top: 16rpx;
			color: #fff;
			font-size: 30rpx;
			width: 300rpx;
			overflow: auto;
			text-align: center;
		}
	}

	.card {
		padding: 0.5rem 1rem;
		margin: 0.5rem;
		border-radius: 1rem;
		box-shadow: 0 10rpx 30rpx rgba(163, 163, 163, 0.212);
	}

	.wechat-contact-sheet {
		background: #fff;
		border-top-left-radius: 32rpx;
		border-top-right-radius: 32rpx;
	}
	.wechat-contact-header {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 24rpx 28rpx;
		border-bottom: 1px solid #f0f0f0;
	}
	.wechat-contact-cancel {
		color: #333;
		font-size: 28rpx;
	}
	.wechat-contact-title {
		font-size: 30rpx;
		font-weight: bold;
	}
	.wechat-contact-save {
		color: #409eff;
		font-size: 28rpx;
	}
	.wechat-contact-save.disabled {
		opacity: 0.4;
		pointer-events: none;
	}
	.wechat-contact-uploader {
		margin: 36rpx 28rpx;
		background: #f7f8fa;
		border-radius: 16rpx;
		height: 360rpx;
		display: flex;
		align-items: center;
		justify-content: center;
		padding: 18rpx;
		box-sizing: border-box;
	}
	.wechat-contact-qrcode {
		width: 100%;
		height: 100%;
		border-radius: 12rpx;
		background: #fff;
	}
	.wechat-contact-uploader-placeholder {
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		color: #999;
	}
	.wechat-contact-plus {
		width: 96rpx;
		height: 96rpx;
		border-radius: 50%;
		background: #fff;
		box-shadow: 0 8rpx 24rpx rgba(0,0,0,0.1);
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 56rpx;
		color: #bbb;
		margin-bottom: 16rpx;
	}
	.wechat-contact-uploader-text {
		font-size: 26rpx;
		color: #666;
	}
	.wechat-contact-field {
		margin: 0 28rpx 40rpx 28rpx;
	}
	.wechat-contact-label {
		font-size: 26rpx;
		color: #333;
		margin-bottom: 16rpx;
	}
	.wechat-contact-input {
		height: 80rpx;
		line-height: 80rpx;
		font-size: 28rpx;
		padding: 0 24rpx;
		border: 1px solid #e5e5e5;
		border-radius: 12rpx;
		background: #fff;
	}
	.wechat-contact-safe {
		height: 80rpx;
	}
</style>
