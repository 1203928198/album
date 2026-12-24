<template>
	<view class="add-product-page">
		<!-- 自定义导航栏 -->
		<u-navbar :is-back="true" back-icon-name="close" back-icon-color="#333333" back-icon-size="32" :is-fixed="true"
			:border-bottom="false" :background="{ background: '#ffffff' }">
			<template #right>
				<view class="nav-right-wrap" >
					<!-- 微信好友分享按钮 -->
					<view class="nav-weixin-btn" @click="handleWeixinShare">
						<u-icon name="weixin-fill" inactive-color="#19be6b" size="28" color="#FFF" />
					</view>
					<!-- #ifdef H5 || APP-PLUS -->
					<button 
						class="nav-share-btn" 
						:class="{ disabled: isPublishDisabled }" 
						:disabled="isPublishDisabled"
						@click="handleNavRightClick"
					>分享</button>
					<!-- #endif -->
				</view>
			</template>
		</u-navbar>

		<scroll-view class="page-body" scroll-y :scroll-with-animation="true" :scroll-into-view="scrollIntoViewId">
			<!-- 顶部文案输入 + 媒体上传 -->
			<view class="card-section editor-card">
				<textarea v-model="product.description" class="publish-textarea" placeholder="✍️ 轻松发布你的素材/商品/笔记…"
					placeholder-class="publish-placeholder" :auto-height="true" :cursor-spacing="120" :maxlength="-1" />
				<view class="media-upload-wrap">
					<custom-uploader ref="mainMediaUploader" @success="handleSuccessImageList"
						@remove="handleMainMediaRemove" upload-path="images/product" :source-type="3"
						:empty-large-button="true" :empty-button-text="emptyButtonText" empty-button-align="left"
						:existing-images="existingImgs1" :enable-video="true" :silent-upload="true"
						:before-choose="checkStorageQuota" :on-quota-exceeded="showStorageQuotaModal"
						:size-type="['original', 'compressed']" />
				</view>
			</view>

			<!-- 单独上传详情图文案：与同步主图互斥 -->
			<view v-if="showDetailEditor" class="card-section separate-detail-card">
				<view class="separate-detail-head">
					<text class="separate-detail-title">单独上传详情图文案</text>
					<text class="separate-detail-tip">填写后详情图与文案以本框为准，不再同步主图</text>
				</view>
				<!-- 统一入口按钮：点击后进入可编辑态；未单独填写的默认占位体现"默认用主图"，不再用"请输入详情文案" -->
				<view v-if="!separateDetailEditing" class="separate-detail-entry" @click="separateDetailEditing = true">
					<text class="separate-detail-entry-text">
						{{ hasSeparateDetailContent() ? '编辑单独详情图/文案' : '点击填写详情（未填写将使用主图）' }}
					</text>
				</view>
				<template v-else>
					<textarea v-model="product.separateDetailDescription" class="detail-textarea"
							placeholder="" placeholder-class="detail-placeholder"
							:auto-height="true" :cursor-spacing="120" :maxlength="-1" />
					<custom-uploader ref="separateDetailUploader" @success="handleSeparateDetailSuccess"
						@remove="handleSeparateDetailRemove" :source-type="3" upload-path="images/product"
						:existing-images="existingSeparateDetailImgs" :silent-upload="true"
						:before-choose="checkStorageQuota" :on-quota-exceeded="showStorageQuotaModal"
						:size-type="['original', 'compressed']" />
				</template>
			</view>

			<!-- 快捷标签栏 -->
			<view class="card-section quick-bar-card">
				<QuickTagBar :search-code="searchCode" :has-match="product.hasMatch" @add-detail="toggleDetailEditor"
					@add-match="insertMatchTag" :generating="generatingSearchCode" @generate-code="generateSearchCode" />
			</view>



			<!-- 基础设置 -->
			<view class="card-section form-card">
				<view class="form-list">
					<FormCell icon="tags" title="标签" :value="categoryText" placeholder="选择图文分类"
						@click="handleSelectCategory" />
					<view class="form-divider"></view>
					<FormCell icon="eye" title="谁可以看" :value="viewerText"
						@click="showViewerPicker = true" />
                    <view v-if="product.viewer === '2'" class="public-schedule-note" @click="chooseViewerUsers">已选{{ (product.viewerUserIds || []).length }}人，点击调整</view>
					<view class="form-divider"></view>
					<FormCell icon="bag" title="来源" note="（仅自己可见）" :value="sourceText" placeholder="无"
						@click="handleSelectSource" />
					<view class="form-divider"></view>
					<FormCell icon="car" title="运费模板" :value="deliveryTemplateText"
						@click="openDeliveryTemplatePicker" />
				</view>
			</view>

			<view class="card-section">
				<ProductTransferOptions :value="scheduleOptions" :show-code="false" :show-visibility="false"
					@input="scheduleOptions = $event; scheduleChanged = true" />
				<text v-if="id && !scheduleChanged" style="font-size:24rpx;color:#8792a2;padding:20rpx;display:block">未操作时保留现有定时任务</text>
                <view v-if="product.viewer !== '0'" class="public-schedule">
                    <view class="public-schedule-row"><text>定时公开</text><switch :checked="publicScheduleEnabled" color="#3576f5" @change="changePublicSchedule($event.detail.value)" /></view>
                    <view v-if="publicScheduleEnabled" class="public-schedule-row">
                        <picker mode="date" :value="publicAt.slice(0,10)" @change="setPublicDate($event.detail.value)"><text>{{ publicAt.slice(0,10) || '选择日期' }} ›</text></picker>
                        <picker mode="time" :value="publicAt.slice(11,16)" @change="setPublicTime($event.detail.value)"><text>{{ publicAt.slice(11,16) || '选择时间' }} ›</text></picker>
                    </view>
                    <text class="public-schedule-note">到时改为所有人可见，不改变商品的上下架状态。</text>
                </view>
			</view>
			<!-- 商品属性（可折叠） -->
			<view class="card-section form-card">
				<view class="section-header-wrap">
					<view id="more-settings" class="section-header" @click="toggleExpand">
						<text class="section-title">商品属性（价格）</text>
						<u-icon :name="isExpand ? 'arrow-up' : 'arrow-down'" size="24" color="#999" />
					</view>
				</view>
				<template v-if="isExpand">
					<view class="new-form-item">
						<view class="body">
							<view class="label">条形码</view>
							<u-input placeholder="请输入条形码" class="flex-1" v-model="product.barcode"></u-input>
							<view v-if="recognitionSettings.barcodeEnabled" class="ai-btn" @click="recognizeBarcodeFromText">{{ recognitionBusy ? '识别中' : '识别' }}</view>
						</view>
					</view>

					<view class="new-form-item">
						<view class="body">
							<view class="label">货号</view>
							<u-input placeholder="请输入货号" class="flex-1" v-model="product.productCode"></u-input>
							<view v-if="recognitionSettings.productCodeEnabled" class="ai-btn" @click="recognizeProductCodeFromText">{{ recognitionBusy ? '识别中' : '识别' }}</view>
						</view>
					</view>

					<view class="new-form-item">
						<view class="body">
							<view class="label">商品简称</view>
							<u-input placeholder="请输入商品简称" class="flex-1" v-model="product.name" />
						</view>
					</view>

					<view class="new-form-item">
						<view class="body">
							<view class="label">规格</view>
							<view class="content text-right" @click="handleEditSpec">
								{{ specView }}
								<text v-if="!specView" class="placeholder-text"> 请选择 </text>
								<u-icon class="arrow-right" name="arrow-right"></u-icon>
							</view>
						</view>
					</view>

					<!-- 取消售价隐藏配置判断 -->
					<view class="new-form-item">
						<view class="body">
							<view class="label">售价</view>
							<view v-if="isMultiSpec" class="content content-value" @click="handlePriceClick">
								<text v-if="product.price.price">{{ product.price.price }}</text>
								<text v-else class="placeholder-text dim">点击设置</text>
							</view>
							<u-input v-else placeholder="请输入售价" class="flex-1" v-model="product.price.price"
								type="text"></u-input>
							<view class="action-text link-text" @click="setViewer('price')">设置</view>
						</view>
						<view class="footer">
							<view>
								<template v-if="product.price.type">
									{{ priceViewType[product.price.type] }}
									<template v-if="product.price.users.length">
										：{{ formatTagNames(product.price.users) }}
									</template>
								</template>
							</view>
							<view @click="handleEditPriceMarkup" v-if="transferId">
								<view v-if="product.priceMarkupType === 'fixed'">
									固定值 {{ product.priceMarkupFixed }}元
								</view>
								<view v-if="product.priceMarkupType === 'ratio'">
									按比例 {{ product.priceMarkupRatio }}%
								</view>
							</view>
						</view>
					</view>

					<view class="new-form-item" v-if="showPriceField.take">
						<view class="body">
							<view class="label">拿货价</view>
							<view v-if="isMultiSpec" class="content content-value" @click="handlePriceClick">
								<text v-if="product.price1.price">{{ product.price1.price }}</text>
								<text v-else class="placeholder-text dim">点击设置</text>
							</view>
							<u-input v-else placeholder="请输入拿货价" class="flex-1" v-model="product.price1.price"
								type="text"></u-input>
							<!-- 拿货价不再是固定「私密」：设成私密后整行不展示，能展示就说明不是私密，允许继续改可见性 -->
							<view class="action-text link-text" @click="setViewer('price1')">设置</view>
						</view>
						<view v-if="product.price1.type" class="footer">
							{{ priceViewType[product.price1.type] }}
							<template v-if="product.price1.users.length">
								：{{ formatTagNames(product.price1.users) }}
							</template>
						</view>
					</view>

					<view class="new-form-item" v-if="showPriceField.wholesale">
						<view class="body">
							<view class="label">批发价</view>
							<view v-if="isMultiSpec" class="content content-value" @click="handlePriceClick">
								<text v-if="product.price2.price">{{ product.price2.price }}</text>
								<text v-else class="placeholder-text dim">点击设置</text>
							</view>
							<u-input v-else placeholder="请输入批发价" class="flex-1" v-model="product.price2.price"
								type="text"></u-input>
							<view class="action-text link-text" @click="setViewer('price2')">设置</view>
						</view>
						<view v-if="product.price2.type" class="footer">
							{{ priceViewType[product.price2.type] }}
							<template v-if="product.price2.users.length">
								：{{ formatTagNames(product.price2.users) }}
							</template>
						</view>
					</view>

					<view class="new-form-item" v-if="showPriceField.myPackage">
						<view class="body">
							<view class="label">打包价</view>
							<view v-if="isMultiSpec" class="content content-value" @click="handlePriceClick">
								<text v-if="product.price3.price">{{ product.price3.price }}</text>
								<text v-else class="placeholder-text dim">点击设置</text>
							</view>
							<u-input v-else placeholder="请输入打包价" class="flex-1" v-model="product.price3.price"
								type="text"></u-input>
							<view class="action-text link-text" @click="setViewer('price3')">设置</view>
						</view>
						<view v-if="product.price3.type" class="footer">
							{{ priceViewType[product.price3.type] }}
							<template v-if="product.price3.users.length">
								：{{ formatTagNames(product.price3.users) }}
							</template>
						</view>
					</view>

					<view class="new-form-item" v-if="showPriceField.offer">
						<view class="body">
							<view class="label">代发价</view>
							<view v-if="isMultiSpec" class="content content-value" @click="handlePriceClick">
								<text v-if="product.price4.price">{{ product.price4.price }}</text>
								<text v-else class="placeholder-text dim">点击设置</text>
							</view>
							<u-input v-else placeholder="请输入代发价" class="flex-1" v-model="product.price4.price"
								type="text"></u-input>
							<view class="action-text link-text" @click="setViewer('price4')">设置</view>
						</view>
						<view v-if="product.price4.type" class="footer">
							{{ priceViewType[product.price4.type] }}
							<template v-if="product.price4.users.length">
								：{{ formatTagNames(product.price4.users) }}
							</template>
						</view>
					</view>

					<view v-if="id && !transferId" class="mk-seckill-setting">
						<view class="mk-seckill-setting-body" @click="$refs.marketingSeckillSetting.configure()">
							<view class="mk-seckill-setting-label">秒杀价</view>
							<view class="mk-seckill-setting-value" :class="{'mk-seckill-setting-placeholder':marketingSeckill.price==null}">{{marketingSeckill.setting && marketingSeckill.setting.status==='ENDED'?'已结束':marketingSeckill.price!=null?'¥'+marketingSeckill.price:'未设置'}}</view>
							<view class="mk-seckill-config">设置</view>
						</view>
						<view v-if="marketingSeckill.error" class="mk-seckill-setting-error" @click="$refs.marketingSeckillSetting.load()">{{marketingSeckill.error}} · 点击重试</view>
					</view>
					<view class="new-form-item">
						<view class="body">
							<view class="label">库存</view>
							<view v-if="isMultiSpec" class="content content-value" @click="handlePriceClick">

								<text
									v-if="parseInt(product.remark.inventory) >= 0 && parseInt(product.remark.inventory) <= 900000">{{
										product.remark.inventory }}</text>
								<text v-else-if="parseInt(product.remark.inventory) > 900000"></text>
								<text v-else class="dim">无限</text>
							</view>
							<u-input v-else placeholder="请输入库存" class="flex-1"
								v-model="product.remark.inventory"></u-input>
						</view>
					</view>

					<view class="new-form-item">
						<view class="body">
							<view class="label">重量/kg</view>
							<view v-if="isMultiSpec" class="content content-value" @click="handlePriceClick">
								<text v-if="parseFloat(product.remark.weight) > 0">{{ product.remark.weight }}</text>
								<text v-else></text>
							</view>
							<u-input v-else placeholder="请输入重量" class="flex-1"
								v-model="product.remark.weight"></u-input>
						</view>
					</view>

					<view class="new-form-item">
						<view class="body">
							<view class="label">备注</view>
							<u-input placeholder="请输入备注" class="flex-1" v-model="product.remark.remark"></u-input>
							<view class="action-text link-text" @click="setViewer('remark')">设置</view>
						</view>
						<view v-if="product.remark.type" class="footer">
							{{ priceViewType[product.remark.type] }}
							<template v-if="product.remark.users.length">
								：{{ formatTagNames(product.remark.users) }}
							</template>
						</view>
					</view>

				</template>
			</view>
		</scroll-view>

		<view class="page-footer">
			<template v-if="transferId">
				<view class="footer-buttons two">
					<button class="footer-btn secondary">转存</button>
					<button class="footer-btn primary">转存并分享</button>
				</view>
			</template>
			<template v-else>
				<button class="publish-btn" :class="{ disabled: isPublishDisabled }" :disabled="isPublishDisabled"
					@click="submit">发布</button>
			</template>
			<view class="safe-area-inset-bottom"></view>
		</view>

		<MarketingSeckillSetting v-if="id && !transferId" ref="marketingSeckillSetting" :product-id="id" @change="marketingSeckill = $event"/>
        <ViewerUsersDialog ref="viewerUsersDialog" />
		<!-- 保存中遮罩：点右上角微信图标会先保存/发布商品，这里给出明确反馈。
		     不用 uni.showLoading，是因为 performSubmit 内部会 showToast（成功/失败），
		     两者互相顶掉会让提示一闪而过；页面内遮罩不受影响。 -->
		<view v-if="shareSaving" class="share-saving-mask">
			<view class="share-saving-box">
				<u-loading mode="circle" size="36" color="#ffffff"></u-loading>
				<text class="share-saving-text">保存中…</text>
			</view>
		</view>

		<EditSpecDialog ref="editSpecDialog"></EditSpecDialog>
		<EditSpecDetailDialog ref="editSpecDetailDialog" :before-choose="checkStorageQuota"
			:show-price="showPriceField"
			:on-quota-exceeded="showStorageQuotaModal"></EditSpecDetailDialog>
		<EditPriceMarkupDialog ref="editPriceMarkupDialog"></EditPriceMarkupDialog>
		<EditDeliveryMethodDialog ref="editDeliveryMethodDialog"></EditDeliveryMethodDialog>

		<!-- 商品分享弹窗 -->
		<!-- 需求5 扩展：before-share 让面板里的「微信好友」（App 端小分享）在分享前先保存/发布商品，
		     避免未保存商品分享出 productDetail?id= 的无效卡片；其它页面不传该钩子，行为不变。 -->
		<ProductSharePanel ref="productSharePanel" :product="product" :images="product.imageList"
			:before-share="ensureProductSavedBeforeShare" />

		<SelectCategoryDialog ref="selectCategoryDialog" :dataList="dataList"></SelectCategoryDialog>
		<SelectSourceDialog ref="selectSourceDialog" :followingList="followingList"></SelectSourceDialog>

		<u-select v-model="showViewerPicker" :list="viewers" @confirm="confirmViewerPicker"></u-select>
			<!-- 运费模板选择：展示每个模板的完整内容（类型/默认运费/区域明细）-->
			<u-popup v-model="showDeliveryTemplatePicker" mode="bottom" border-radius="24" :safe-area-inset-bottom="true">
				<view class="delivery-template-picker">
					<view class="dtp-head">
						<text class="dtp-title">选择运费模板</text>
						<text class="dtp-close" @click="showDeliveryTemplatePicker = false">✕</text>
					</view>
					<scroll-view scroll-y class="dtp-list">
						<view class="dtp-default" @click="confirmDeliveryTemplatePicker(null)">
							<view class="dtp-name">使用店铺默认模板</view>
							<view class="dtp-desc">该商品将沿用店铺设置的默认运费</view>
						</view>
						<view v-for="template in deliveryTemplates" :key="template.id" class="dtp-item"
							:class="{ 'dtp-item--selected': String(product.deliveryTemplateId) === String(template.id) }"
							@click="confirmDeliveryTemplatePicker({ value: String(template.id) })">
							<view class="dtp-head-row">
								<text class="dtp-name">{{ template.name || ('运费模板#' + template.id) }}</text>
								<text v-if="template.isDefault == 1" class="dtp-tag">默认</text>
							</view>
							<view class="dtp-row">
								<text class="dtp-label">计费方式</text>
								<text class="dtp-value">{{ getTemplateTypeLabel(template) }}</text>
							</view>
							<view class="dtp-row">
								<text class="dtp-label">默认运费</text>
								<text class="dtp-value dtp-value--fee">{{ getTemplateFee(template) }}</text>
							</view>
							<view class="dtp-row">
								<text class="dtp-label">配送方式</text>
								<text class="dtp-value">{{ getDeliverySupportText(template) }}</text>
							</view>
							<view v-if="template.expressOrderTip" class="dtp-row">
								<text class="dtp-label">快递提示</text>
								<text class="dtp-value dtp-tip">{{ template.expressOrderTip }}</text>
							</view>
							<view v-if="template.pickupOrderTip" class="dtp-row">
								<text class="dtp-label">自提提示</text>
								<text class="dtp-value dtp-tip">{{ template.pickupOrderTip }}</text>
							</view>
							<view v-if="template.detailAreas && template.detailAreas.length" class="dtp-areas">
								<view class="dtp-row" v-for="(area, ai) in template.detailAreas" :key="ai">
									<text class="dtp-label">{{ area.name || ('区域' + (ai + 1)) }}</text>
									<text class="dtp-value">{{ getAreaFee(area) }}</text>
								</view>
							</view>
							<view v-else-if="template.type === 'free'" class="dtp-row">
								<text class="dtp-label">配送区域</text>
								<text class="dtp-value">全国包邮</text>
							</view>
							<view v-else class="dtp-row">
								<text class="dtp-label">配送区域</text>
								<text class="dtp-value dtp-value--loading">区域明细加载中...</text>
							</view>
						</view>
						<view v-if="!deliveryTemplates || deliveryTemplates.length === 0" class="dtp-empty">
							<text class="dtp-empty-text">暂无运费模板，请前往“我的-设置-运费模板”创建</text>
						</view>
					</scroll-view>
				</view>
			</u-popup>

		<!-- Vip发布 -->
		<VipRelease ref="vip_release" />
	</view>
</template>

<script>
	import EditSpecDialog from "./components/EditSpecDialog.vue";
	import EditSpecDetailDialog from "./components/EditSpecDetailDialog.vue";
	import EditDeliveryMethodDialog from "./components/EditDeliveryMethodDialog.vue";
	import SelectCategoryDialog from "./components/SelectCategoryDialog/SelectCategoryDialog.vue";
	import EditPriceMarkupDialog from "./components/EditPriceMarkupDialog/EditPriceMarkupDialog.vue";
	import SelectSourceDialog from "./components/SelectSourceDialog/SelectSourceDialog.vue";
	import CustomUploader from './components/CustomUploader/CustomUploader.vue';
	import FormCell from './components/FormCell.vue';
	import QuickTagBar from './components/QuickTagBar.vue';
	import VipRelease from "@/components/Vip/release";
	import { uploadUrl } from '@/utils/BaseUrl';
	import { reportProductShare } from '@/api/share.js';
	// 需求5（发布商品小分享先保存）：appendFxUserId / buildShareShopUrl / appendFxUserIdToQuery
	// 分别用于「给已保存商品的分享路径补推荐人参数」「按当前店铺分享会话拼分享路径」「朋友圈纯 query 串补参」。
	// 【2026-10-30 合并冲突解决｜兼容双方】theirs(9.10websock) 的价签可见性工具（loadPriceVisibility 等）
	// 与本分支的分享封面工具（imageUrl / shareShopSession）都要保留，缺任一侧都会导致功能缺失。
	import { shareMiniProgramToWeChatFriend, resolveShareImageUrl, appendFxUserId, appendFxUserIdToQuery } from '@/utils/shareUtil.js';
	// 【2026-10-26 / 2026-10-30 分享封面修复】normalizeImageUrl 补全相对路径；
	// getMediaType / getVideoPosterUrl 判定视频并按抽帧规则推导封面（与店铺商品卡片同一套口径）。
	import { normalizeImageUrl, getMediaType, getVideoPosterUrl } from '@/utils/imageUrl.js';
	import { buildShareShopUrl } from '@/utils/shareShopSession.js';
	import { isPriceFieldVisible, loadPriceVisibility, fetchPriceVisibility, getPriceItemDefault, PRICE_ITEM_KEYS, PRICE_ITEM_PRODUCT_FIELD } from '@/utils/priceVisibility.js';

	import MarketingSeckillSetting from '@/subpages/shop/addProduct/components/MarketingSeckillSetting/MarketingSeckillSetting.vue';
	import productCoreMixin from './mixins/productCoreMixin.js';
	import productMediaMixin from './mixins/productMediaMixin.js';
	import productPriceMixin from './mixins/productPriceMixin.js';
	import productSpecMixin from './mixins/productSpecMixin.js';
	import productAiMixin from './mixins/productAiMixin.js';
	import productSubmitMixin from './mixins/productSubmitMixin.js';
	import ViewerUsersDialog from './components/ViewerUsersDialog.vue';
	import ProductTransferOptions from './components/ProductTransferOptions/ProductTransferOptions.vue';

	export default {
		components: {
            ViewerUsersDialog,
			ProductTransferOptions,
            MarketingSeckillSetting,
			EditSpecDialog,
			EditSpecDetailDialog,
			EditDeliveryMethodDialog,
			SelectCategoryDialog,
			EditPriceMarkupDialog,
			SelectSourceDialog,
			CustomUploader,
			FormCell,
			QuickTagBar,
			VipRelease
		},
		mixins: [
			productCoreMixin,
			productMediaMixin,
			productPriceMixin,
			productSpecMixin,
			productAiMixin,
			productSubmitMixin
		],
		data() {
			return {
				marketingSeckill: {setting:null,price:undefined,error:''},
                publicScheduleEnabled: false, publicScheduleChanged: false, publicAt: '',
				scheduleOptions: { scheduleOption: 'none', customTime: '' },
				scheduleChanged: false,
				scrollIntoViewId: '',
				currentSetField: '',
				showDetailEditor: false,
				// 单独上传详情区是否进入可编辑态（入口按钮控制）；编辑回填已有单独详情时自动置 true
				separateDetailEditing: false,
				product: {
					image: "",
					imageList: [],
					imageDocIds: [],
					mainImageDocId: null,
					description: "",
					location: "永利第三小区北区东门",
					name: "",
					price: {
						price: "",
						type: null,
						users: [],
					},
					price1: {
						price: "",
						type: null,
						users: [],
					},
					price2: {
						price: "",
						type: null,
						users: [],
					},
					price3: {
						price: "",
						type: null,
						users: [],
					},
					price4: {
						price: "",
						type: null,
						users: [],
					},
					remark: {
						remark: "",
						weight: "0.5",
						inventory: "",
						type: null,
						users: [],
					},
					deliveryMethod: "a",
					fixedPrice: 0,
					deliveryTemplateId: null,
					viewer: "0", viewerUserIds: [], viewerUsers: [],
					category: 0,
					recognizeShortName: false,
					hideDescPrice: false,
					autoFillPrice: false,
					spec: 0,
					colorTypes: [],
					recognizeSpec: false,
					recognizeColor: false,
					hideContact: false,
					barcode: '',
					productCode: '',
					barcodeAiEnabled: false,
					productCodeAiEnabled: false,
					priceMarkupType: "fixed",
					priceMarkupFixed: 50,
					priceMarkupRatio: 10,
					detailList: [],
					detailDocIds: [],
					detailSourceList: [],
					separateDetailDescription: '',
					separateDetailList: [],
					separateDetailDocIds: [],
					sourceList: [],
					categoryList: [],
				// 来源存储字段：数组结构，存储用户的 id 和 nickname
				sourceUserId: [],
					specList: [],
					specDetailList: [],
					searchCode: '',
					hasMatch: false,
				},
				showViewerPicker: false,
				showDeliveryTemplatePicker: false,
				deliveryTemplates: [],
				transferId: null,
				id: null,
				fromPage: '',
				// 需求5：小程序端「点小分享 → 先保存发布 → 再打开分享面板」期间的重入标记。
				// performSubmit 的 isSubmitting 要等 VIP/空间校验通过后才置 true，
				// 这段等待窗口内连点绿色微信图标会重复提交，产生重复商品，故单独加锁。
				weixinSharePublishing: false,
				// 点右上角微信图标时的“保存中”遮罩开关（小程序/App 端保存商品期间显示）。
				shareSaving: false,
				// 分享封面的本地文件路径（小程序端在打开面板前由 prepareLocalShareCover 写入）。
				// onShareAppMessage 优先用它，避免分享卡片拉取网络图失败导致裂图。
				shareCoverLocalPath: '',

				viewers: [{ label:"指定用户可见", value:"2" }, {
					label: "所有人可见",
					value: "所有人可见",
				},
				{
					label: "仅自己可见",
					value: "仅自己可见",
				},
				],

				priceViewType: {
					1: "公开（所有人可见）",
					2: "私密（仅自己可见）",
					3: "部分可见（指定用户）",
					4: "不给谁看（指定用户不可见）",
					5: "隐藏",
				},
				isExpand: false,
				emptyButtonText: '添加图片\n更吸引人',
				// 价格管理的店铺级配置：决定哪些价格项在发布页展示、以及默认可见性
				priceVisibilitySettings: loadPriceVisibility(),
			};
		},
		computed: {
			uploadUrl() {
				return uploadUrl;
			},
			form() {
				return this.product;
			},
			deliveryTemplateOptions() {
				return [{ label: '使用店铺默认模板', value: '' }].concat(
					(this.deliveryTemplates || []).map(template => ({
						label: template.name || `运费模板#${template.id}`,
						value: String(template.id)
					}))
				);
			},
			deliveryTemplateText() {
				if (!this.product.deliveryTemplateId) return '使用店铺默认模板';
				const template = (this.deliveryTemplates || []).find(item =>
					String(item.id) === String(this.product.deliveryTemplateId));
				return template ? template.name : '模板已失效，请重新选择';
			},
			showPriceField() {
				const settings = this.priceVisibilitySettings;
				return {
					price: isPriceFieldVisible('price', settings),
					take: isPriceFieldVisible('take', settings),
					wholesale: isPriceFieldVisible('wholesale', settings),
					myPackage: isPriceFieldVisible('myPackage', settings),
					offer: isPriceFieldVisible('offer', settings)
				}
			}
		},
		methods: {
			// ===== 【2026-10-26 新增｜需求 一-5-3「小程序支持微信小分享、大微信分享」】 =====
			/**
			 * 控制小程序右上角菜单里的分享入口。
			 *
			 * <p><b>为什么需要动态控制</b>：本页是「发布/编辑商品」页，未保存时商品没有 ID。
			 * 此时若允许「分享到朋友圈」，onShareTimeline 只能把当前页（编辑页）带给访客，
			 * 访客点开既看不到商品、也没有编辑权限。所以保存成功前只开放「发送给朋友」，
			 * 拿到商品 ID 后再放开「分享到朋友圈」（见 watch.id）。</p>
			 *
			 * <p><b>为什么失败要静默</b>：menus 参数需要基础库 2.11.3+，
			 * 低版本调用会走 fail；此时保持微信默认的菜单行为即可，不能因为这个报错影响发布流程。</p>
			 *
			 * @param {boolean} enableTimeline true=开放朋友圈入口；false=只留发送给朋友
			 */
			updateShareMenu(enableTimeline) {
				// 只有小程序端存在这套菜单 API，其它端直接跳过（App/H5 无此概念）
				// #ifdef MP-WEIXIN
				const menus = enableTimeline ? ['shareAppMessage', 'shareTimeline'] : ['shareAppMessage'];
				uni.showShareMenu({
					withShareTicket: false,
					menus,
					fail: () => {
						// 基础库过低或平台不支持时要静默降级，不打断用户操作
					}
				});
				// #endif
			},
			toggleDetailEditor() {
				this.showDetailEditor = !this.showDetailEditor;
			},
			/**
			 * 新建商品时复用价格管理的店铺级配置：
			 * 已启用的价格项展示出来，并带入配置的默认可见性
			 */
			async applyPriceItemDefaults() {
				const settings = await fetchPriceVisibility();
				this.priceVisibilitySettings = settings;
				PRICE_ITEM_KEYS.forEach((itemKey) => {
					const target = this.product[PRICE_ITEM_PRODUCT_FIELD[itemKey]];
					const preset = getPriceItemDefault(itemKey, settings);
					if (!target || !preset) {
						return;
					}
					const isEmptyType = target.type === null || target.type === undefined || target.type === '';
					if (isEmptyType) {
						target.type = preset.type;
					}
					const emptyUsers = !target.users || target.users.length === 0;
					if (emptyUsers && preset.users.length) {
						target.users = preset.users;
					}
				});
			},
			/**
			 * 编辑 / 转存场景：只把「哪些价格项在发布页展示」同步成店铺最新配置，
			 * 不覆盖商品已有的价格可见性（老商品的价格类型以商品自身为准）。
			 */
			async refreshPriceVisibilitySettings() {
				const settings = await fetchPriceVisibility();
				this.priceVisibilitySettings = settings;
			},
			handleNavRightClick() {
				this.$refs.productSharePanel && this.$refs.productSharePanel.open();
			},
			/**
			 * 微信好友分享（导航栏绿色微信图标，即需求中的「微信小分享」/小程序卡片分享）：
			 * - App 端：先由 performSubmit 完成 VIP 校验 + 发布，发布成功后用 uni.share 分享微信小程序卡片
			 *   （非 VIP 时 performSubmit 内部会弹出 VIP 弹窗并终止）
			 * - 小程序端（需求5「发布商品点击小微信分享，需要同步执行商品保存发布」）：
			 *   改动前只打开分享面板、不保存商品；商品没有 ID，面板里点「微信好友」时
			 *   onShareAppMessage 只能回落到 addProduct 编辑页，接收方打开的是空白「添加图文」页。
			 *   改动后先走与底部「发布」按钮完全相同的 performSubmit（VIP/空间校验 + 保存 + 回填 ID），
			 *   保存成功后再打开分享面板。原因：微信只允许 button open-type="share" 触发转发，
			 *   且 onShareAppMessage 是同步返回的，无法在转发回调里 await 保存接口，
			 *   所以只能「先保存、再让用户点微信好友」。
			 * - H5 端：无微信小程序转发能力，保持原逻辑，只打开分享面板
			 *   （面板里的「微信好友」降级为复制文案 + 保存图片）。
			 */
			async handleWeixinShare() {
				// weixinSharePublishing 与 isSubmitting 双重判断：前者覆盖 VIP/空间校验的等待窗口，
				// 避免连点绿色图标重复提交生成重复商品。
				if (this.isSubmitting || this.weixinSharePublishing) {
					return;
				}
				// 所有端先校验内容：图片必须录入
				if (!this.hasProductPublishContent()) {
					uni.showToast({
						title: '图片必须录入',
						icon: 'none',
						duration: 2000
					});
					return;
				}
				// #ifdef APP-PLUS
				// App 端：发布（含 VIP 校验）成功后分享微信小程序卡片。
				// 保存期间显示「保存中」遮罩（原先静默保存，用户以为点了没反应）。
				this.shareSaving = true;
				try {
					await this.performSubmit(() => {
						// 先关遮罩再拉起分享，避免遮罩盖在分享面板上
						this.shareSaving = false;
						this.shareProductToWechatFriend();
					});
				} finally {
					// 被 VIP/空间校验拦截或保存失败时也要关掉，不能一直挡着页面
					this.shareSaving = false;
				}
				// #endif
				// #ifdef MP-WEIXIN
				// 需求5：小程序端点「小分享」= 保存发布 + 分享，保存成功后才打开面板。
				// 副作用（预期行为）：点小分享即视为发布（与 App 端口径一致）；
				// 被 VIP 拦截、图片仍在上传、接口报错时不打开面板，提示沿用 performSubmit 内既有文案。
				this.weixinSharePublishing = true;
				this.shareSaving = true;
				let published = false;
				try {
					await this.performSubmit(() => {
						published = true;
					});
					if (published) {
						// 接口未回商品 ID 时不打开面板：否则分享出去的卡片没有商品 ID，仍是无效内容。
						if (!this.id) {
							uni.showToast({
								title: '商品已保存，分享链接生成失败，请稍后重试',
								icon: 'none',
								duration: 2000
							});
						} else {
							// 需求（无图默认封面）：先把封面落成本地文件，再打开面板；
							// 这样用户点「微信好友」时 onShareAppMessage 能直接拿到本地路径，
							// 不依赖分享卡片自己去拉网络图（拉取失败就是裂图）。
							await this.prepareLocalShareCover();
							this.$refs.productSharePanel && this.$refs.productSharePanel.open();
						}
					}
				} finally {
					// 无论保存成功、失败还是被拦截，都复位标记，避免绿色图标从此点不动。
					this.weixinSharePublishing = false;
					this.shareSaving = false;
				}
				// #endif
				// #ifdef H5
				// H5：无微信小程序转发能力，保持原逻辑，只打开分享面板
				this.$refs.productSharePanel && this.$refs.productSharePanel.open();
				// #endif
			},
			/**
			 * 分享前置保存（需求5 扩展）：由 ProductSharePanel 在渠道分发前调用。
			 *
			 * 背景：发布商品页的商品可能还没保存，product.id 为空：
			 * - App 端「微信好友」是小分享（小程序卡片），未保存时卡片路径变成 productDetail?id=，
			 *   接收方看到「商品不存在」；
			 * - H5 端的分享文案/短链/海报都指向商品，未保存时短链与海报二维码只能回落成店铺，
			 *   接收方打不开该商品。
			 *
			 * 保存策略按端区分（避免拖慢需求6要求的大分享速度）：
			 * - App：只有「微信好友」(friend) 需要保存，朋友圈/海报/保存等大分享不保存；
			 * - H5：除「保存至手机」(savePhone，纯素材下载、不带商品信息) 外，其余渠道都先保存；
			 * - 小程序：面板打开前已保存，不走这里。
			 *
			 * 实现：复用 performSubmit（VIP/空间校验 + 新增或更新 + 回填 this.id），
			 * 与绿色微信图标、底部「发布」按钮同一套保存逻辑，不另起一套口径。
			 * 注意：这里不打开分享面板（面板已经打开），保存成功后原地继续分享。
			 *
			 * @param {Object} [context] 面板传入的渠道信息 { key, label, product }
			 * @returns {Promise<boolean>} true=可以继续分享；false=被拦截或保存失败，面板应中止本次分享
			 */
			async ensureProductSavedBeforeShare(context) {
				const channelKey = (context && context.key) || '';
				// #ifdef APP-PLUS
				// App：只有小分享（微信好友）需要先保存；其余渠道属大分享，保持秒级响应。
				if (channelKey !== 'friend') return true;
				// #endif
				// #ifdef H5
				// H5：除「保存至手机」外都先保存，保证分享出去的短链/海报二维码指向该商品。
				if (channelKey === 'savePhone') return true;
				// #endif
				// #ifdef MP-WEIXIN
				// 小程序：面板打开前已保存，这里直接放行，避免重复提交（面板端也已排除调用）。
				return true;
				// #endif
				// 与绿色图标共用 weixinSharePublishing 锁，避免面板分享与图标分享并发重复提交。
				if (this.isSubmitting || this.weixinSharePublishing) return false;
				if (!this.hasProductPublishContent()) {
					uni.showToast({
						title: '图片必须录入',
						icon: 'none',
						duration: 2000
					});
					return false;
				}
				this.weixinSharePublishing = true;
				let published = false;
				try {
					await this.performSubmit(() => {
						published = true;
					});
				} finally {
					this.weixinSharePublishing = false;
				}
				// 保存成功但接口未回商品 ID：继续分享会得到没有商品 ID 的无效卡片/链接，直接中止。
				if (published && !this.id) {
					uni.showToast({
						title: '商品已保存，分享链接生成失败，请稍后重试',
						icon: 'none',
						duration: 2000
					});
					return false;
				}
				return published;
			},
			/**
			 * 解析分享卡片封面（需求：有图必须用商品封面图；商品没有图片时才用默认图片，且不能裂图）。
			 *
			 * 改动背景：
			 * - 最早 onShareAppMessage 直接取 imageList[0]/product.image 交给 resolveShareImageUrl，
			 *   该函数只做“取值 + 兜底非空”，不判断地址是否真能加载。实际会取到
			 *   `http://tmp/...`、`wxfile://...`、`blob:`、视频 mp4、已失效的缩略图地址，
			 *   微信分享卡片里就显示成裂图（甲方截图现象）。
			 * - 无图时回落的 /static/share.jpg 是 112×96 的小图标，也不适合当分享卡片封面。
			 *
			 * 【2026-10-26 修复：有图也永远用默认图】
			 * 上一版把 `localhost` / `127.0.0.1` 也算成“不可用地址”，而 dev / 联调环境
			 * （config/env.js development：baseURL、uploadURL 均为 http://127.0.0.1:9999/api/files/）
			 * 里商品图 URL 全部是 127.0.0.1 —— 结果每个商品都被判成“没有可用图”，
			 * 分享卡片封面永远回落到 /static/logo.jpg，即甲方反馈的「有没有图片都是默认图」。
			 * 现在只排除“确定不可能当封面或确定加载不到”的地址，本地回环地址交给微信自己判断；
			 * 另外新增「缩略图不可用 → 回落原图」的二次尝试，避免缩略图接口异常时又掉回默认图。
			 *
			 * 现在的取值规则（按优先级，命中即返回）：
			 * 1) 商品主图列表：跳过视频文件（视频取封面图）；
			 * 2) 商品 image 字段（编辑回显的兜底图）；
			 * 3) /static/logo.jpg（360×360 品牌 logo，包内资源，不依赖网络）——真的没图时的默认封面。
			 *    刻意不用 112×96 的 /static/share.jpg，也不用店铺头像（第三方域名可能加载不出来）。
			 *
			 * @returns {String} 可直接用于分享卡片的封面地址（保证非空）
			 */
			resolveShareCover() {
				// 微信/浏览器的临时文件地址：这类地址在分享卡片里加载不出来，必须排除。
				// 注意 `http://tmp/...` 是微信开发者工具的临时图地址，不是真实网络图片。
				// 【2026-10-26】localhost / 127.0.0.1 已从排除名单移除（见方法注释），
				// 否则本地后端联调时商品图会被全部丢弃，导致分享封面永远用默认图。
				const isUnusableAddress = (url) => {
					const s = String(url || '').trim();
					if (!s) return true;
					if (/^(wxfile|blob|data|file):/i.test(s)) return true;
					if (/^_(doc|www|downloads)\//i.test(s)) return true;
					if (/^https?:\/\/(tmp|usr)([:/]|$)/i.test(s)) return true;
					// 视频文件不能当卡片封面
					if (/\.(mp4|mov|m4v|webm|avi|mkv|flv|3gp|mpeg)(\?|#|$)/i.test(s)) return true;
					return false;
				};
				/**
				 * 【2026-10-30 修复｜「有图片时却用回默认图」】本地临时文件判定。
				 *
				 * 为什么单独判：微信卡片**可以**直接吃本地临时文件（wxfile:// 等），
				 * 但绝不能被 normalizeImageUrl 拼上传域名——拼完就变成
				 * `https://上传域名/wxfile://tmp_xxx.jpg`，必然 404 → 卡片裂图。
				 * 因此这类地址一律原样返回，由 prepareLocalShareCover / 微信自行读取。
				 */
				const isLocalMediaPath = (url) => {
					const s = String(url || '').trim();
					return /^(wxfile|file|blob|data):/i.test(s) || /^_(doc|www|downloads)\//i.test(s);
				};
				// 取出候选值的原始字符串（字符串或 {filePath,url,fileUrl} 对象）
				const pickRaw = (value) => {
					if (!value) return '';
					if (typeof value === 'string') return value.trim();
					if (typeof value === 'object') {
						return String(
							value.url || value.filePath || value.fileUrl || value.src || value.path || value.image || ''
						).trim();
					}
					return '';
				};
				// 统一走 resolveShareImageUrl（会做压缩/补全域名/保留 /static/ 路径），再校验可用性；
				// 压缩/缩略图地址不可用时，回落成「补全域名后的原图」再判一次
				// （缩略图接口异常、CDN 压缩参数不被支持时仍能用商品图，而不是掉回默认图）。
				const pickUsable = (value) => {
					if (!value) return '';
					const raw = pickRaw(value);
					if (!raw) return '';
					// 本地临时文件：原样返回（拼域名必裂图，见 isLocalMediaPath 说明）
					if (isLocalMediaPath(raw)) return raw;
					// 包内静态图：保留包内路径，不拼上传域名
					if (/^\/?static\//i.test(raw)) return raw.startsWith('/') ? raw : `/${raw}`;
					const resolved = resolveShareImageUrl(raw, '');
					if (resolved && !isUnusableAddress(resolved)) return resolved;
					const absolute = normalizeImageUrl(raw, this.uploadUrl);
					if (absolute && !isUnusableAddress(absolute)) return absolute;
					return '';
				};

				const list = Array.isArray(this.product && this.product.imageList) ? this.product.imageList : [];
				let cover = '';
				// 【2026-10-30 修复】两轮扫描，口径与后端「主图优先取图片」一致：
				// 第一轮只看图片项（视频如果排在图库第一位，如转存商品，也不会被拿去当封面）；
				// 第二轮在没有图片项时才用视频封面（显式封面字段优先，其次按服务端抽帧规则推导）。
				// 原实现只扫一轮，且只认 `item.url / item.filePath / item.fileUrl`：于是
				// ①「imageList 是纯字符串数组」（后端老数据、一键转存返回纯 URL 字符串）整条被跳过，
				// ②「视频项只有 mp4、没有封面字段」也被跳过 → 两种情况都会直接掉到默认图，
				// 这就是甲方反馈「明明有图片，分享卡片却用了默认图」的原因。
				if (!cover) {
					for (let i = 0; i < list.length; i++) {
						const item = list[i];
						if (!item) continue;
						const mediaUrl = pickRaw(item);
						const fileType = item && typeof item === 'object' ? item.fileType : '';
						const isVideo = fileType === 'video' || getMediaType(mediaUrl, this.uploadUrl) === 'video';
						if (isVideo) continue;
						cover = pickUsable(mediaUrl);
						if (cover) break;
					}
				}
				if (!cover) {
					for (let i = 0; i < list.length; i++) {
						const item = list[i];
						if (!item) continue;
						const mediaUrl = pickRaw(item);
						const fileType = item && typeof item === 'object' ? item.fileType : '';
						const isVideo = fileType === 'video' || getMediaType(mediaUrl, this.uploadUrl) === 'video';
						if (!isVideo) continue;
						// 视频封面：优先用后端下发的封面字段；没有就按「服务端抽帧同名 jpeg / COS / OSS」推导
						// （utils/imageUrl.getVideoPosterUrl 与店铺商品列表同一套口径）。
						const explicitCover = item && typeof item === 'object'
							? (item.coverUrl || item.thumbUrl || '')
							: '';
						if (isLocalMediaPath(mediaUrl)) {
							// 本地视频（刚录/刚选、还没上传）：抽帧规则推不出可用封面，
							// 直接跳到下一项，避免拼出一个带 OSS 参数的本地假地址。
							cover = pickUsable(explicitCover);
						} else {
							cover = pickUsable(explicitCover) || pickUsable(getVideoPosterUrl(mediaUrl, this.uploadUrl));
						}
						if (cover) break;
					}
				}

				if (!cover) {
					cover = pickUsable(this.product && this.product.image);
				}

				if (!cover) {
					// 无图（或图不可用）时的默认封面：包内品牌 logo（360×360，不依赖网络/域名）。
					// 这是需求“没有图片时用一张默认图片”的落点。
					cover = '/static/logo.jpg';
				}

				// 诊断日志：真机/开发者工具复现封面问题时，可直接看到「有几张图、命中了哪张」。
				console.log('[share-cover] 商品媒体数=', list.length, '命中封面=', cover);
				return cover;
			},
			/**
			 * 【2026-10-26 分享封面修复】防抖调度「封面本地化」。
			 *
			 * 使用场景：主图总览变化（watch: product.imageList）、页面 onShow 兜底。
			 * 上传/排序过程中 imageList 会连续变化，若每次都立刻 downloadFile，
			 * 会反复占用网络并互相覆盖 shareCoverLocalPath（后完成的请求可能来自于上一份列表），
			 * 因此统一延迟 400ms，只保留最后一次。
			 *
			 * 仅小程序需要（分享卡片封面只在小程序端由 onShareAppMessage 使用），
			 * 其它端直接返回，避免无意义的下载与内存占用。
			 */
			schedulePrepareLocalShareCover() {
				// #ifdef MP-WEIXIN
				if (this._shareCoverTimer) {
					clearTimeout(this._shareCoverTimer);
				}
				this._shareCoverTimer = setTimeout(() => {
					this._shareCoverTimer = null;
					this.prepareLocalShareCover();
				}, 400);
				// #endif
			},
			/**
			 * 分享前把封面「本地化」（需求：无图时默认图必须真的显示出来）。
			 *
			 * 背景：微信分享卡片的封面如果给的是网络地址，卡片需要自己去拉取；
			 * 在开发者工具/部分环境下这一步会失败，卡片就显示成裂图（即使图片本身可访问）。
			 * 微信明确支持把「本地文件路径」作为分享封面，所以这里在打开分享面板前先落成本地文件：
			 * - 网络图（http/https）：uni.downloadFile 下载到本地临时文件；
			 * - 包内图（/static/...）：读成 base64 后写入 USER_DATA_PATH（包内路径在部分环境同样不渲染）。
			 * 失败时保持空值，onShareAppMessage 会回落到 resolveShareCover() 的原地址，不影响分享。
			 *
			 * @returns {Promise<void>} 结果写入 this.shareCoverLocalPath
			 */
			async prepareLocalShareCover() {
				// #ifdef MP-WEIXIN
				this.shareCoverLocalPath = '';
				const cover = this.resolveShareCover();
				if (!cover) return;
				try {
					if (/^https?:\/\//i.test(cover)) {
						const res = await new Promise((resolve) => {
							uni.downloadFile({
								url: cover,
								success: resolve,
								fail: () => resolve(null)
							});
						});
						if (res && res.statusCode === 200 && res.tempFilePath) {
							this.shareCoverLocalPath = res.tempFilePath;
						}
						return;
					}
					// 包内静态图：读取后写入用户目录，得到 wxfile:// 本地路径
					if (/^\/?static\//i.test(cover)) {
						const filePath = cover.startsWith('/') ? cover : `/${cover}`;
						const fs = uni.getFileSystemManager();
						const base64 = await new Promise((resolve) => {
							fs.readFile({
								filePath,
								encoding: 'base64',
								success: (r) => resolve(r && r.data ? r.data : ''),
								fail: () => resolve('')
							});
						});
						if (!base64) return;
						const userDataPath = (typeof wx !== 'undefined' && wx.env && wx.env.USER_DATA_PATH) || '';
						if (!userDataPath) return;
						const target = `${userDataPath}/share-cover-${Date.now()}.jpg`;
						await new Promise((resolve) => {
							fs.writeFile({
								filePath: target,
								data: base64,
								encoding: 'base64',
								success: resolve,
								fail: resolve
							});
						});
						this.shareCoverLocalPath = target;
					}
				} catch (e) {
					// 本地化失败不阻断分享：onShareAppMessage 会回落到 resolveShareCover() 的原地址。
				}
				// #endif
			},
			/**
			 * App 端发布成功后，分享微信小程序卡片给好友
			 */
			shareProductToWechatFriend() {
				// #ifdef APP-PLUS
				const title = this.product.name || this.product.description || '分享商品';
				const summary = this.product.description || '';
				// 封面统一走 resolveShareCover：商品无图/图不可用时用默认封面，避免分享出裂图。
				const imageUrl = this.resolveShareCover();
				const path = `/subpages/shop/productDetail/productDetail?id=${this.id || ''}`;
				shareMiniProgramToWeChatFriend({
					title,
					summary,
					imageUrl,
					path,
					onSuccess: () => {
						if (this.id) {
							reportProductShare(this.id, 'WECHAT');
						}
					}
				});
				// #endif
			}
		},
		async onLoad(query) {
			// ===== 【2026-10-26 新增｜需求 一-5-3「小程序支持微信小分享、大微信分享」】 =====
			// 需求背景：本页原来只实现了「微信小分享」（微信好友/小程序卡片，走 onShareAppMessage），
			// 缺「大微信分享」= 微信「分享到朋友圈」（走 onShareTimeline）。
			//
			// 这里处理两个只有小程序端才有的约束：
			// ① onShareTimeline **不支持自定义 path**，只能分享「当前页面」。而本页是商品编辑页，
			//    朋友圈访客点开看到编辑界面是错误的落地页。因此 onShareTimeline 在 query 里带
			//    timelineEntry=1，这里识别到就转到商品详情页（带与 onShareAppMessage 同一套分享参数）。
			//    注意微信朋友圈首次打开是「单页模式」，该模式下路由跳转不生效；用户点「前往小程序」
			//    进入正常模式后会再次带同样 query 进入，此时跳转才生效 —— 所以跳转失败不弹错误，
			//    保持页面本身可用即可，不能因为 fail 就把用户卡住。
			// ② 未保存的商品不能分享朋友圈：商品没有 ID，朋友圈卡片打开后无内容可看。
			//    因此进入页面时先只放开「发送给朋友」，等保存成功拿到 ID 后再放开朋友圈入口
			//    （见 watch.id → updateShareMenu(true)）。
			// #ifdef MP-WEIXIN
			if (query && String(query.timelineEntry) === '1') {
				const timelineProductId = query.id ? String(query.id) : '';
				if (timelineProductId) {
					uni.redirectTo({
						url: appendFxUserId(buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
							id: timelineProductId,
							userId: query.userId || '',
							shopUserId: query.shopUserId || query.userId || '',
							shopLink: query.shopLink || '',
							from: 'share'
						})),
						// 单页模式下会失败（属预期），静默处理即可
						fail: () => {}
					});
					return;
				}
				// 没带商品 ID：说明是在未保存状态下分享了朋友圈。
				// 这里不留编辑页（访客没有编辑权限），提示后回首页，避免白屏或误操作。
				uni.showToast({
					title: '商品尚未发布，无法查看',
					icon: 'none',
					duration: 2000
				});
				setTimeout(() => {
					uni.reLaunch({ url: '/pages/index/index' });
				}, 1200);
				return;
			}
			// 默认只开放「发送给朋友」；保存成功后由 watch.id 打开「分享到朋友圈」
			this.updateShareMenu(false);
			// #endif

			// 从本地存储恢复"更多设置"的展开状态
			const savedExpandState = uni.getStorageSync('addProduct_isExpand');
			this.isExpand = savedExpandState === true || savedExpandState === 'true';
			uni.$on('audienceSettingChange', this.handleAudienceSettingChange);
			// 初始化同步状态
			this.detailImageSyncStatus = 'idle';
			this.fromPage = query && query.from ? String(query.from) : '';
			// 分类、关注列表和客户标签不依赖商品详情，改为并行加载，避免首屏被辅助数据阻塞。
			this._referenceDataPromise = Promise.all([
				this.loadFollowData(),
				this.infoData(),
				this.loadCustomerTagMap(),
				this.loadDeliveryTemplates(),
			]);

			if (query.transferId) {
				this.transferId = query.transferId;
				uni.setNavigationBarTitle({
					title: "一键转存"
				});
				// 转存沿用源商品价格，仅按店铺配置决定哪些价格框展示（不 await，别拖慢首屏）
				this.refreshPriceVisibilitySettings();
				// ✅ 只有一键转存时才获取用户加价规则
				await this.loadUserPriceMarkupRule();
			} else if (query.id) {
				this.id = query.id;
				uni.setNavigationBarTitle({
					title: "编辑商品"
				});
				// 编辑场景不改商品已有可见性，只把「哪些价格项该展示」同步成店铺最新配置（不 await，别拖慢首屏）
				this.refreshPriceVisibilitySettings();
				// 商品详情优先回显；分类、来源等辅助数据完成后再补齐显示名称。
				await this.queryIdInfo();
				this._referenceDataPromise.then(() => this.syncEditReferenceData());
			} else {
				uni.setNavigationBarTitle({
					title: "添加图文"
				});
				// 新建商品复用价格管理的店铺级配置
				await this.applyPriceItemDefaults();
			}
		},
		onShow(){
			// #ifdef APP-PLUS
			['mainMediaUploader', 'separateDetailUploader'].forEach(key => {
				const uploader = this.$refs[key];
				if (uploader && uploader.resumeAppPreviewTasks) uploader.resumeAppPreviewTasks();
			});
			// #endif
			if(this.$refs.marketingSeckillSetting)this.$refs.marketingSeckillSetting.load();
			// 【2026-10-26 分享封面修复】回到页面时（含编辑回显、从相册返回）预热一次分享封面，
			// 保证用户随时点右上角菜单「转发 / 分享到朋友圈」都有本地封面可用（仅 MP-WEIXIN 生效）。
			this.schedulePrepareLocalShareCover();
		},
		onHide() {
			['mainMediaUploader', 'separateDetailUploader'].forEach(key => {
				const uploader = this.$refs[key];
				if (uploader && uploader.closePreview) uploader.closePreview();
				// #ifdef APP-PLUS
				if (uploader && uploader.stopAppPreviewTasks) uploader.stopAppPreviewTasks();
				// #endif
			});
		},
		onUnload() {
			// #ifdef APP-PLUS
			['mainMediaUploader', 'separateDetailUploader'].forEach(key => {
				const uploader = this.$refs[key];
				if (uploader && uploader.stopAppPreviewTasks) uploader.stopAppPreviewTasks(true);
			});
			// #endif
			// 移除监听，避免内存泄漏
			uni.$off('audienceSettingChange', this.handleAudienceSettingChange);
			// 【2026-10-26 分享封面修复】清掉待执行的封面预热定时器，避免页面销毁后回调仍执行。
			if (this._shareCoverTimer) {
				clearTimeout(this._shareCoverTimer);
				this._shareCoverTimer = null;
			}
		},
		onShareAppMessage() {
			const title = this.product.name || this.product.description || '分享商品';			// 封面统一走 resolveShareCover（需求：商品没有图片时要用默认图片，不能裂图）：
			// - 有图：取第一个“可加载”的商品图（视频取封面），跳过临时路径/视频文件；
			// - 无图或图不可用：店铺头像 → /static/logo.jpg。
			// 改动前直接用 imageList[0]/product.image，取到临时路径或 112×96 的 share.jpg 时，
			// 微信分享卡片就显示成裂图（甲方截图现象）。
			// 优先用「分享前已本地化」的封面（本地文件路径，微信卡片一定能读到）；
			// 没有本地化结果时再按 resolveShareCover() 的原地址兜底。
			const imageUrl = this.shareCoverLocalPath || this.resolveShareCover();
			// 需求5：小分享前已由 handleWeixinShare 的 performSubmit 完成保存/发布，
			// 这里必须分享「已发布商品」的详情页，而不是编辑页。
			// 改动前固定返回 addProduct 页（商品未保存时连 ID 都没有），接收方打开的是空白
			// 「添加图文」页，等于分享了一张无效卡片。
			// 已保存：与商品详情页/店铺页分享口径一致，带 id、店主 userId、店铺 shopLink、
			//        from=share（未登录访客按访客身份浏览并自动关注分享者），并追加 fx_user_id 推荐关系；
			// 未保存（如微信右上角原生菜单转发、转存页分享）：保留原编辑页兜底，
			//        避免生成 id 为空的商品详情链接，导致接收方看到「商品不存在」。
			let path = `/subpages/shop/addProduct/addProduct`;
			if (this.id) {
				const userId = uni.getStorageSync('id') || '';
				// shopLink 取当前登录用户缓存的店铺后缀；读取失败不影响分享，按空值处理。
				let shopLink = '';
				try {
					const stored = uni.getStorageSync('userInfo');
					const userInfo = typeof stored === 'string' ? JSON.parse(stored) : stored;
					shopLink = (userInfo && userInfo.shopLink) || '';
				} catch (e) {
					shopLink = '';
				}
				path = appendFxUserId(buildShareShopUrl('/subpages/shop/productDetail/productDetail', {
					id: this.id,
					userId,
					shopUserId: userId,
					shopLink,
					from: 'share'
				}));
			}
			return {
				title,
				path,
				imageUrl
			};
		},
		// ===== 【2026-10-26 新增｜需求 一-5-3「小程序支持微信小分享、大微信分享」】 =====
		/**
		 * 微信「分享到朋友圈」= 需求里的「大微信分享」。
		 *
		 * 为什么必须单独实现：微信把「转发给好友」和「分享到朋友圈」分成两个回调，
		 * 前者是 onShareAppMessage（可指定 path），后者是 onShareTimeline（**只能分享当前页面**）。
		 * 本页原来只有前者，所以小程序右上角菜单里没有「分享到朋友圈」这一项。
		 *
		 * 与 onShareAppMessage 的差异与对齐方式：
		 * - 只支持 title / query / imageUrl 三个字段，**没有 path**：query 会被拼到当前页
		 *   （addProduct）上，因此这里带上 timelineEntry=1，由 onLoad 识别后转到商品详情页；
		 * - 分享参数（id / userId / shopUserId / shopLink / from=share / fx_user_id）与
		 *   onShareAppMessage 已保存分支保持同一口径，访客打开后按访客身份浏览并记录推荐关系；
		 * - 封面复用 shareCoverLocalPath（分享前已本地化的图片），拿不到时再走 resolveShareCover()
		 *   兜底，避免朋友圈卡片裂图（与小分享同一条修复）。
		 *
		 * 未保存时的行为：query 只带 timelineEntry=1。这种卡片打开后无商品可看，
		 * 前端已在 onLoad 里做了提示 + 回首页的兜底；同时在入口侧用 updateShareMenu(false)
		 * 隐藏朋友圈菜单项，正常情况下用户点不到这一步。
		 */
		onShareTimeline() {
			const title = this.product.name || this.product.description || '分享商品';
			const imageUrl = this.shareCoverLocalPath || this.resolveShareCover();
			let query = 'timelineEntry=1';
			if (this.id) {
				const userId = uni.getStorageSync('id') || '';
				// shopLink 取当前登录用户缓存的店铺后缀；读取失败按空值处理，不影响分享
				let shopLink = '';
				try {
					const stored = uni.getStorageSync('userInfo');
					const userInfo = typeof stored === 'string' ? JSON.parse(stored) : stored;
					shopLink = (userInfo && userInfo.shopLink) || '';
				} catch (e) {
					shopLink = '';
				}
				query = appendFxUserIdToQuery(
					`id=${encodeURIComponent(this.id)}&from=share` +
					`&userId=${encodeURIComponent(userId)}` +
					`&shopUserId=${encodeURIComponent(userId)}` +
					`&shopLink=${encodeURIComponent(shopLink)}` +
					`&timelineEntry=1`
				);
			}
			return {
				title,
				query,
				imageUrl
			};
		},
		// ===== 【2026-10-26 新增｜需求 一-5-3「小程序支持微信小分享、大微信分享」】 =====
		/**
		 * 商品保存成功后放开「分享到朋友圈」入口。
		 *
		 * <p><b>为什么用 watch 而不是改提交流程</b>：商品 ID 的回填点在
		 * mixins/productSubmitMixin.js（新增成功分支 this.id = productId；编辑页由 onLoad 赋值），
		 * 发布、点绿色微信图标、面板内渠道转发三条路径都会经过它。
		 * 在这里统一监听 this.id，比在每个调用点各插一次 updateShareMenu 更不容易漏，
		 * 也不会给提交逻辑增加耦合。</p>
		 *
		 * <p><b>边界</b>：id 只会从空变为有值（不存在清空场景），因此不需要处理 false 分支；
		 * 非小程序端 updateShareMenu 内部自带条件编译，调用了也无副作用。</p>
		 */
		watch: {
			id(newVal) {
				if (newVal) {
					this.updateShareMenu(true);
				}
			},
			/**
			 * 【2026-10-26 分享封面修复】主图列表变化后自动预热分享封面。
			 *
			 * 为什么需要：`onShareAppMessage` 是同步回调，不能在里面 await 下载图片，
			 * 所以「本地化的封面」必须提前准备好。原来只在「导航栏绿色微信图标」入口
			 * （handleWeixinShare → prepareLocalShareCover）准备过一次，用户从右上角菜单
			 * 「转发」或「分享到朋友圈」时 shareCoverLocalPath 仍是空值，只能回落到网络地址，
			 * 在弱网/域名未加白名单时会裂图。
			 *
			 * 这里改为：主图列表有任何变化（上传完成、删除、拖拽排序）后防抖 400ms 预热一次，
			 * 与 onShow 的兜底互补；方法内部已用条件编译限定 MP-WEIXIN，其它端无副作用。
			 * deep:true 是因为 imageList 是对象数组，删除/排序不会替换整个数组引用。
			 */
			'product.imageList': {
				deep: true,
				handler() {
					this.schedulePrepareLocalShareCover();
				}
			}
		},
		provide() {
			return {
				root: this,
			};
		},
	};
</script>

<style lang="scss" scoped>
.mk-seckill-setting{padding:6px 0;border-bottom:1rpx solid #f0f0f0}
.mk-seckill-setting-body{display:flex;align-items:center;gap:12rpx;min-height:80rpx;font-size:26rpx}
.mk-seckill-setting-label{width:156rpx;flex-shrink:0;color:#1a1a1a;font-size:28rpx}
.mk-seckill-setting-value{flex:1;min-width:0;min-height:40rpx;line-height:40rpx;padding:6rpx 0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.mk-seckill-setting-placeholder{color:#999;opacity:.5}
.mk-seckill-config{flex-shrink:0;white-space:nowrap;color:#2979ff}
.mk-seckill-setting-error{color:#d83232;font-size:24rpx;margin-top:10rpx}

	/* 全局样式 */
	page {
		font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, 'Open Sans', 'Helvetica Neue', sans-serif;
	}
	.add-product-page {
		width: 100%;
		height: 100vh;
		overflow: hidden;

		.page-body {
			// background-color: #F7F8FA;
			// 固定导航和底部发布栏不参与普通文档流；scroll-view 必须有确定高度。
			// --status-bar-height 在部分端不存在，缺省值可避免整条 height 规则失效。
			// padding-bottom: calc(140rpx + env(safe-area-inset-bottom));
			// #ifdef MP-WEIXIN
			padding-bottom: 112rpx;
			// #endif
			box-sizing: border-box;
			width: 100%;
			height: calc(100vh - 210rpx - var(--status-bar-height, 0px));
		}

		.nav-right-wrap {
			display: flex;
			align-items: center;
			gap: 30rpx;
			padding: 12rpx 32rpx;
		}

		.nav-weixin-btn{
			width: 44rpx;
			height: 44rpx;
			border-radius: 50%;
			background: #19be6b;
			display: flex;
			align-items: center;
			justify-content: center;
			position: relative;

			&::before{
				content: '';
				position: absolute;
				width: 60rpx;
				height: 60rpx;
				border-radius: 50%;
				border: 1rpx solid #f5f5f5;
				background: transparent;
				z-index: -1;
			}

			&:active {
				opacity: 0.5;
			}
		}

		.nav-share-btn {
			padding: 20rpx 32rpx;
			background: #007AFF;
			color: #fff;
			font-size: 24rpx;
			border-radius: 56rpx;
			line-height: 1;

			&.disabled {
				background: #007AFF;
				opacity: 0.5;
			}
		}

		.card-section {
			background-color: #fff;
			padding: 16rpx 32rpx;
			// border-radius: 24rpx;
			// margin-bottom: 16rpx;
		}

		.publish-textarea {
			width: 100%;
			min-height: 160rpx;
			font-size: 32rpx;
			line-height: 1.6;
			color: #1A1A1A;
		}

		.publish-placeholder {
			font-size: 32rpx;
			color: #999999;
		}

		.media-upload-wrap {
			margin-top: 24rpx;
			width: 100%;
		}

		.detail-editor-card {
			.detail-textarea {
				width: 100%;
				min-height: 120rpx;
				font-size: 30rpx;
				line-height: 1.6;
				color: #1A1A1A;
				margin-bottom: 16rpx;
			}

			.detail-placeholder {
				font-size: 30rpx;
				color: #999999;
			}
		}

		.separate-detail-card {
			margin: 10rpx 0;
			border-top: 1rpx solid #F0F0F0;

			.separate-detail-head {
				display: flex;
				flex-direction: column;
				margin-bottom: 16rpx;

				.separate-detail-title {
					font-size: 30rpx;
					font-weight: 600;
					color: #1A1A1A;
				}

				.separate-detail-tip {
					font-size: 24rpx;
					color: #999999;
					margin-top: 4rpx;
				}
			}

			.detail-textarea {
				width: 100%;
				min-height: 120rpx;
				font-size: 30rpx;
				line-height: 1.6;
				color: #1A1A1A;
				margin-bottom: 16rpx;
			}

			.detail-placeholder {
				font-size: 30rpx;
				color: #999999;
			}

			/* 单独上传详情：统一入口按钮（点击后进入可编辑态） */
			.separate-detail-entry {
				display: flex;
				align-items: center;
				justify-content: center;
				min-height: 88rpx;
				padding: 20rpx 24rpx;
				border: 2rpx dashed #CCD5E0;
				border-radius: 12rpx;
				background: #FAFBFC;

				.separate-detail-entry-text {
					font-size: 28rpx;
					color: #3475F5;
				}
			}
		}

		.form-divider {
			height: 1rpx;
			background: #F0F0F0;
			margin-left: 56rpx;
		}

		.section-header-wrap {
			text-align: center;
			padding-bottom: 30rpx;
		}

		.section-header {
			display: inline-flex;
			align-items: center;
			justify-content: center;
			height: auto;
			padding: 14rpx 32rpx;
			background: #F7F8FA;
			border-radius: 32rpx;
		}

		.section-title {
			font-size: 28rpx;
			color: #666666;
			font-weight: 400;
			margin-right: 8rpx;
		}

		.page-footer {
			position: fixed;
			left: 0;
			right: 0;
			bottom: 0;
			padding: 16rpx 40rpx;
			background: #fff;
			box-shadow: 0 -4rpx 20rpx rgba(0, 0, 0, 0.04);
			box-sizing: border-box;
			z-index: 999;
		}

		.publish-btn {
			width: 100%;
			height: 80rpx;
			line-height: 80rpx;
			background: #007AFF;
			color: #fff;
			font-size: 28rpx;
			font-weight: 600;
			border-radius: 48rpx;
			text-align: center;
			border: none;

			&.disabled {
				background: #007AFF;
				color: #FFF;
				opacity: 0.5;
			}

			&:active {
				opacity: 0.5;
			}
		}

		/* 点右上角微信图标保存商品时的遮罩（保存中提示）。
		   用页面内遮罩而不是 uni.showLoading：performSubmit 成功后会 showToast，
		   两者互相顶掉会让提示一闪而过；遮罩不受 toast 影响。 */
		.share-saving-mask {
			position: fixed;
			left: 0;
			top: 0;
			right: 0;
			bottom: 0;
			background: rgba(0, 0, 0, 0.2);
			display: flex;
			align-items: center;
			justify-content: center;
			z-index: 99999;
		}

		.share-saving-box {
			min-width: 200rpx;
			padding: 36rpx 44rpx;
			border-radius: 20rpx;
			background: rgba(0, 0, 0, 0.72);
			display: flex;
			flex-direction: column;
			align-items: center;
			box-sizing: border-box;
		}

		.share-saving-text {
			margin-top: 16rpx;
			color: #ffffff;
			font-size: 26rpx;
		}

		.footer-buttons {
			display: flex;
			gap: 20rpx;

			&.two {
				.footer-btn {
					flex: 1;
				}
			}
		}

		.footer-btn {
			height: 80rpx;
			line-height: 80rpx;
			font-size: 28rpx;
			font-weight: 600;
			border-radius: 48rpx;
			text-align: center;
			border: none;

			&.primary {
				background: #007AFF;
				color: #fff;
			}

			&.secondary {
				background: #F2F2F2;
				color: #333;
			}
		}

		.header {
			display: flex;
			align-items: center;
			justify-content: center;
			position: relative;

			.close {
				position: absolute;
				left: 0;
				font-size: 40rpx;
				color: #333;
				padding: 0 24rpx;
			}

			.title {
				font-size: 32rpx;
				font-weight: bold;
			}

			.publish {
				position: absolute;
				right: 0;
				top: 50%;
				transform: translateY(-50%);
				background: #2a7cff;
				color: #fff;
				border-radius: 32rpx;
				padding: 4rpx 24rpx;
				font-size: 24rpx;
				height: 48rpx;
				line-height: 48rpx;
				min-width: 80rpx;
				box-shadow: none;
				border: none;
			}
		}

		.image-upload-wrapper {
			display: flex;
			justify-content: left;
			margin: 24rpx 0 12rpx 0;
		}

		.image-upload {
			display: flex;
			align-items: center;
			justify-content: left;

			.product-image {
				width: 180rpx;
				height: 180rpx;
				border-radius: 16rpx;
			}

			.add-image {
				width: 180rpx;
				height: 180rpx;
				background: #f0f0f0;
				color: #bbb;
				display: flex;
				align-items: center;
				justify-content: center;
				border-radius: 16rpx;
				font-size: 28rpx;
				text-align: center;
				line-height: 36rpx;
				flex-direction: column;
			}
		}

		.desc {
			width: 100%;
			min-height: 160rpx;
			background: #fff;
			border-radius: 10rpx;
			padding: 12rpx;
			margin-bottom: 12rpx;
			font-size: 26rpx;
			box-sizing: border-box;
			line-height: 1.5;
		}

		.desc ::v-deep .uni-textarea-textarea {
			min-height: 120rpx !important;
			line-height: 1.5 !important;
		}

		.form-list {
			background: #fff;
			border-radius: 10rpx;
		}

		.location-bar {
			display: flex;
			align-items: center;
			color: #aaa;
			font-size: 22rpx;
			margin-top: 0;
			margin-bottom: 6rpx;
			padding: 10rpx 0 0 0;

			.location-icon {
				margin-right: 6rpx;
				font-size: 24rpx;
			}

			.location-text {
				color: #aaa;
			}
		}

		.color-popup {
			background: #fff;
			padding: 24rpx;
			border-radius: 20rpx 20rpx 0 0;

			.popup-btn {
				margin-top: 24rpx;
				width: 100%;
				background: #2a7cff;
				color: #fff;
				border-radius: 24rpx;
				font-size: 26rpx;
				padding: 14rpx 0;
			}

			label {
				display: flex;
				align-items: center;
				margin-bottom: 12rpx;
				font-size: 26rpx;

				.uni-checkbox-input {
					margin-right: 12rpx;
				}
			}
		}

		.footer {
			margin-top: 16rpx;
			display: flex;
			gap: 16rpx;

			.button {
				flex: 1;
			}
		}
	}

	.new-form-item {
		border-bottom: 1rpx solid #f0f0f0;
		padding: 6px 0;

		>.body {
			display: flex;
			align-items: center;
			font-size: 26rpx;
			gap: 12rpx;
			min-height: 80rpx;

			.label {
				width: 156rpx;
				flex-shrink: 0;
				color: #1A1A1A;
				font-size: 28rpx;
			}

			.flex-1 {
				flex: 1;
			}

			.content {
				flex: 1;
				overflow: hidden;
			}

			.text-right {
				text-align: right;
				justify-content: flex-end;
			}

			.content-value {
				flex: 1;
				display: flex;
				align-items: center;
				min-height: 40rpx;
				padding: 6rpx 0;
			}

			.content-natural {
				flex: 1;
			}

			.placeholder-text {
				color: #999;
			}

			.dim {
				opacity: 0.5;
			}

			.action-text {
				white-space: nowrap;
				flex-shrink: 0;
			}

			.link-text {
				color: #2979ff;
			}

			.ai-btn {
				min-width: 92rpx;
				min-height: 60rpx;
				padding: 0 20rpx;
				box-sizing: border-box;
				display: flex;
				align-items: center;
				justify-content: center;
				background: #eef4ff;
				color: #3475f5;
				border-radius: 12rpx;
				font-size: 25rpx;
				font-weight: 500;
				white-space: nowrap;
				flex-shrink: 0;
			}

			.arrow-right {
				color: #888;
				font-size: 20rpx;
				margin-left: 8rpx;
			}
		}

		>.footer {
			margin-top: 8rpx;
			color: #999;
			font-size: 22rpx;
			display: flex;
			justify-content: space-between;
		}
	}

	.detail-img-tip {
		margin-bottom: 8rpx;
		font-size: 22rpx;

		.sync-tip {
			color: #2979ff;
		}

		.sync-error {
			color: #fa3534;
		}
	}

	/* 运费模板选择弹层 */
	.delivery-template-picker {
		display: flex;
		flex-direction: column;
		max-height: 70vh;
		padding: 24rpx 0 40rpx;
	}

	.dtp-head {
		display: flex;
		align-items: center;
		justify-content: space-between;
		padding: 0 32rpx 20rpx;
	}

	.dtp-title {
		font-size: 32rpx;
		font-weight: 600;
		color: #303030;
	}

	.dtp-close {
		padding: 8rpx;
		font-size: 34rpx;
		color: #999;
	}

	.dtp-list {
		max-height: 56vh;
	}

	.dtp-default,
	.dtp-item {
		margin: 0 24rpx 20rpx;
		padding: 24rpx;
		border: 2rpx solid #f0f0f0;
		border-radius: 14rpx;
		background: #fff;
	}

	.dtp-item--selected {
		border-color: #3576f5;
		background: rgba(53, 118, 245, 0.04);
	}

	.dtp-head-row {
		display: flex;
		align-items: center;
		margin-bottom: 14rpx;
	}

	.dtp-name {
		flex: 1;
		min-width: 0;
		overflow: hidden;
		font-size: 29rpx;
		font-weight: 600;
		text-overflow: ellipsis;
		white-space: nowrap;
		color: #303030;
	}

	.dtp-tag {
		flex-shrink: 0;
		margin-left: 16rpx;
		padding: 4rpx 12rpx;
		border-radius: 6rpx;
		background: rgba(53, 118, 245, 0.1);
		font-size: 20rpx;
		color: #3576f5;
	}

	.dtp-desc {
		margin-top: 8rpx;
		font-size: 23rpx;
		color: #999;
	}

	.dtp-row {
		display: flex;
		align-items: center;
		margin-top: 10rpx;
	}

	.dtp-label {
		width: 140rpx;
		flex-shrink: 0;
		font-size: 23rpx;
		color: #999;
	}

	.dtp-value {
		flex: 1;
		min-width: 0;
		font-size: 24rpx;
		color: #555;
	}

	.dtp-value--fee {
		font-weight: 600;
		color: #3576f5;
	}

	.dtp-tip {
		flex: none;
		max-width: 60%;
		word-break: break-all;
		text-align: right;
		color: #888;
	}

	.dtp-value--loading {
		color: #b5b5b5;
	}

	.dtp-areas {
		margin-top: 8rpx;
		padding-top: 8rpx;
		border-top: 1rpx solid #f5f5f5;
	}

	.dtp-empty {
		padding: 60rpx 32rpx;
		text-align: center;
	}

	.dtp-empty-text {
		font-size: 24rpx;
		color: #999;
	}
</style>

<style scoped>
.public-schedule{padding:20rpx 26rpx}.public-schedule-row{display:flex;align-items:center;justify-content:space-between;min-height:76rpx;font-size:28rpx}.public-schedule-note{display:block;padding:12rpx 26rpx;color:#8792a2;font-size:24rpx}
</style>
