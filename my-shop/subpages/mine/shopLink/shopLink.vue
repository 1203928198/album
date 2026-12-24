<template>
	<view class="shop-link-page">
		<view class="current-link-section">
			<view class="section-heading">
				<text class="section-title">当前相册网址</text>
				<text class="section-desc">复制后可直接分享给客户访问</text>
			</view>
			<view class="current-link-row">
				<text class="current-link-text">{{ shopLinkDisplay || '正在获取链接...' }}</text>
				<button class="copy-link-btn" :disabled="!shopLink" @click="copyLink">
					<u-icon name="file-text" size="28" color="#ffffff"></u-icon>
					<text>复制链接</text>
				</button>
			</view>
		</view>

		<!-- 切换风格（与设置页 商品详情页排版 同偏好） -->
		<view class="page-section style-section">
			<view class="section-heading">
				<text class="section-title">切换风格</text>
				<text class="section-desc">动态风格采用朋友圈式图文布局</text>
			</view>
			<view class="detail-style-switch">
				<view class="detail-style-option"
					:class="{ 'detail-style-option--active': productDetailStyle === 'style1' }"
					@tap="setProductDetailStyle('style1')">
					<u-icon name="photo" :size="30"
						:color="productDetailStyle === 'style1' ? '#2563eb' : '#8b919a'"></u-icon>
					<text>经典</text>
				</view>
				<view class="detail-style-option"
					:class="{ 'detail-style-option--active': productDetailStyle === 'style2' }"
					@tap="setProductDetailStyle('style2')">
					<u-icon name="list-dot" :size="30"
						:color="productDetailStyle === 'style2' ? '#2563eb' : '#8b919a'"></u-icon>
					<text>动态</text>
				</view>
			</view>
		</view>

		<!-- 需求11.1：客户访问首页风格（档口批发 / 经典），独立于上面“商品详情页排版”偏好 -->
		<view class="page-section style-section">
			<view class="section-heading">
				<text class="section-title">客户访问首页风格</text>
				<text class="section-desc">档口批发：货号/尺码行式看货，适合批发客户；选择后客户打开本链接即生效</text>
			</view>
			<view class="detail-style-switch">
				<view class="detail-style-option"
					:class="{ 'detail-style-option--active': shopViewStyle === 'classic' }"
					:style="shopViewStyleSyncing ? 'opacity: 0.6;' : ''"
					@tap="setShopViewStyle('classic')">
					<u-icon name="grid" :size="30"
						:color="shopViewStyle === 'classic' ? '#2563eb' : '#8b919a'"></u-icon>
					<text>经典</text>
				</view>
				<view class="detail-style-option"
					:class="{ 'detail-style-option--active': shopViewStyle === 'stall' }"
					:style="shopViewStyleSyncing ? 'opacity: 0.6;' : ''"
					@tap="setShopViewStyle('stall')">
					<u-icon name="list-dot" :size="30"
						:color="shopViewStyle === 'stall' ? '#2563eb' : '#8b919a'"></u-icon>
					<text>档口</text>
				</view>
			</view>
			<text class="section-desc shop-view-tip">选“档口”会保存为相册网址首页档口模式；选“经典”恢复进入档口前的展示方式</text>
		</view>

		<!-- 需求 8：访客按钮登录模式按每个店铺独立保存；第一档是“跟随平台默认”，
		     后两档才写入本店铺的 shop_info.button_login_mode。 -->
		<view class="page-section style-section">
			<view class="section-heading">
				<text class="section-title">访客按钮登录模式</text>
				<text class="section-desc">客户（未登录访客）打开相册网址时，点「关注 / 取消关注」等需要登录的按钮，走哪种处理</text>
			</view>
			<view class="protocol-switch">
				<view class="protocol-option" :class="{ active: buttonLoginSwitch === 0 }"
					:style="buttonLoginSwitchSyncing ? 'opacity: 0.6;' : ''"
					@click="setButtonLoginSwitch(0)">跟随平台默认</view>
				<view class="protocol-option" :class="{ active: buttonLoginSwitch === 1 }"
					:style="buttonLoginSwitchSyncing ? 'opacity: 0.6;' : ''"
					@click="setButtonLoginSwitch(1)">1 需要登录</view>
				<view class="protocol-option" :class="{ active: buttonLoginSwitch === 2 }"
					:style="buttonLoginSwitchSyncing ? 'opacity: 0.6;' : ''"
					@click="setButtonLoginSwitch(2)">2 跳小程序</view>
			</view>
			<text class="section-desc shop-view-tip">{{ buttonLoginSwitchTip }}</text>
		</view>

		<view class="page-section">
			<view class="section-heading">
				<text class="section-title">链接设置</text>
				<text class="section-desc">修改链接后缀以及浏览器中显示的标题、图标和页面信息</text>
			</view>

			<view class="field-block">
				<text class="field-label">相册网址后缀</text>
				<view class="suffix-row">
					<view class="suffix-input-wrap">
						<view class="domain-prefix-wrap">
							<text class="domain-prefix">{{ shopLinkDomainPrefix }}</text>
						</view>
						<view class="suffix-edit-wrap">
							<input v-model.trim="customLink" class="suffix-input" maxlength="12"
								placeholder="输入3-12位字母或数字" confirm-type="done" />
						</view>
					</view>
					<button class="secondary-btn random-btn" @click="generateRandomLink">随机生成</button>
				</view>
				<text class="field-tip">仅支持字母和数字，修改后历史链接仍可继续访问</text>
			</view>

			<view class="field-block">
				<text class="field-label">链接标题</text>
				<input v-model="linkTitle" class="text-input" maxlength="60"
					:placeholder="linkTitlePlaceholder" confirm-type="done" />
			</view>

			<view class="field-block">
				<view class="field-label-row">
					<text class="field-label">链接图标</text>
					<text v-if="linkIcon" class="icon-reset" @click="resetLinkIcon">恢复默认</text>
				</view>
				<view class="icon-picker" @click="chooseLinkIcon">
					<image v-if="linkIconPreview" :src="linkIconPreview" class="link-icon-preview"
						mode="aspectFill"></image>
					<view v-else class="link-icon-empty">
						<u-icon name="photo" size="38" color="#697386"></u-icon>
					</view>
					<view class="icon-picker-copy">
						<text class="icon-picker-title">{{ linkIconActionText }}</text>
						<text class="icon-picker-desc">{{ linkIconDescText }}</text>
					</view>
					<u-icon name="arrow-right" size="24" color="#9aa3b2"></u-icon>
				</view>
			</view>

			<view class="field-block">
				<view class="field-label-row">
					<text class="field-label">关键词 KeyWords</text>
					<text class="field-count">{{ linkKeywords.length }}/100</text>
				</view>
				<input v-model="linkKeywords" class="text-input" maxlength="100"
					:placeholder="linkKeywordsPlaceholder" confirm-type="done" />
			</view>

			<view class="field-block">
				<view class="field-label-row">
					<text class="field-label">描述 Description</text>
					<text class="field-count">{{ linkDescription.length }}/200</text>
				</view>
				<textarea v-model="linkDescription" class="desc-input" maxlength="200"
					:placeholder="linkDescriptionPlaceholder" />
			</view>

			<button class="primary-btn" @click="saveShopLink">保存设置</button>
		</view>

		<view class="page-section domain-section">
			<view class="section-heading">
				<text class="section-title">自有域名绑定</text>
				<text class="section-desc">提交域名后根据管理端审核方式自动或人工审核</text>
			</view>

			<view class="field-block">
				<text class="field-label">自有域名</text>
				<view class="protocol-switch">
					<view class="protocol-option" :class="{ active: customDomainProtocol === 'https' }"
						@click="setDomainProtocol('https')">HTTPS</view>
					<view class="protocol-option" :class="{ active: customDomainProtocol === 'http' }"
						@click="setDomainProtocol('http')">HTTP</view>
				</view>
				<view class="domain-input-wrap">
					<text class="protocol-prefix">{{ customDomainProtocol }}://</text>
					<input v-model.trim="customDomain" class="domain-input"
						placeholder="例如 mystore.com" confirm-type="done" />
				</view>
			</view>

			<view v-if="customDomainProtocol === 'https'" class="field-block https-cert-block">
				<text class="field-label">HTTPS 证书</text>
				<view v-if="customDomainCertDocId" class="cert-status-row">
					<text class="cert-status-text">已上传证书（可重新粘贴替换）</text>
				</view>
				<textarea v-model="certText" class="cert-text-input" auto-height :maxlength="-1"
					placeholder="粘贴 PEM 证书文本，需包含 -----BEGIN ... ----- 与 -----END ... -----" />
				<view class="cert-text-actions">
					<button class="cert-use-btn" @click="submitCertText">使用该文本</button>
					<text class="cert-file-alt" @click="chooseDomainCertificate">或选择证书文件上传</text>
				</view>

				<view class="cert-key-block">
					<text class="field-label">HTTPS 私钥</text>
					<view v-if="customDomainPrivateKeyDocId" class="cert-status-row">
						<text class="cert-status-text">已上传私钥（可重新粘贴替换）</text>
					</view>
					<textarea v-model="keyText" class="cert-text-input" auto-height :maxlength="-1"
						placeholder="粘贴 PEM 私钥文本，需包含 -----BEGIN ... ----- 与 -----END ... -----" />
					<view class="cert-text-actions">
						<button class="cert-use-btn" @click="submitKeyText">使用该文本</button>
						<text class="cert-file-alt" @click="chooseDomainPrivateKey">或选择私钥文件上传</text>
					</view>
				</view>
				<text class="field-tip">HTTPS 模式必须同时配置证书和私钥（粘贴 PEM 文本或选择文件上传），审核通过后由部署器自动启用。</text>
			</view>

			<view class="dns-panel">
				<view class="dns-row">
					<text class="dns-label">解析地址</text>
					<text class="dns-value">{{ dnsRecord || '请联系管理员配置' }}</text>
				</view>
				<text class="dns-tip">请将域名解析到以上地址，解析生效后再提交审核。</text>
			</view>

			<!-- 甲方需求第 1 条：绑定成功后「不应替换店铺原有链接」，并**新增一条「自有域名绑定」的显示与复制**。
			     上面「当前相册网址」永远是平台相册链接（后端 fullUrl 已改为不随自有域名切换）；
			     自有域名的访问地址单独在这里展示 + 复制。 -->
			<view v-if="boundCustomDomain && customDomainUrl" class="domain-address-panel">
				<view class="field-label-row">
					<text class="field-label">自有域名绑定</text>
					<text class="audit-status"
						:class="customDomainEffective ? 'audit-status--approved' : 'audit-status--pending'">
						{{ customDomainEffective ? '已生效' : '未生效' }}
					</text>
				</view>
				<view class="current-link-row">
					<text class="current-link-text">{{ customDomainUrlDisplay }}</text>
					<button class="copy-link-btn" :disabled="!customDomainEffective" @click="copyCustomDomain">
						<u-icon name="file-text" size="28" color="#ffffff"></u-icon>
						<text>复制域名地址</text>
					</button>
				</view>
				<text class="dns-tip">{{ customDomainAddressTip }}</text>
			</view>

			<!-- 甲方需求第 5 条：解析检测可重新触发（原来"未解析"提示一旦写入就永不更新）。
			     点击后重新跑 DNS/可达性检测；解析成功后提示消失、转为正常审核状态。 -->
			<view v-if="boundCustomDomain" class="domain-recheck-row">
				<button class="secondary-btn domain-recheck-btn" :disabled="domainRechecking"
					@click="recheckCustomDomain">
					{{ domainRechecking ? '检测中...' : '重新检测解析' }}
				</button>
				<text class="dns-tip">{{ domainDnsTip }}</text>
			</view>

			<!-- 图三：审核/部署状态只在「已保存的域名」且输入框内容与它一致时才显示。
			     原实现用 customDomain（输入框 v-model）做条件，商家刚敲进域名、还没保存
			     就先看到「待审核/等待部署」，属于假状态。 -->
			<view v-if="showDomainAuditPanel" class="audit-panel">
				<view class="audit-heading">
					<text class="audit-label">审核状态</text>
					<text class="audit-status" :class="'audit-status--' + customDomainAuditStatus.toLowerCase()">
						{{ customDomainAuditStatusText }}
					</text>
				</view>
				<!-- 图四：审核状态加时间 -->
				<text v-if="customDomainAuditTimeText" class="audit-time">{{ customDomainAuditTimeText }}</text>
				<!-- 图二：驳回时后端返回的驳回原因必须展示；后端未给原因时给一句兜底文案，不留空白 -->
				<text v-if="customDomainAuditReasonText" class="audit-reason"
					:class="{ 'audit-reason--rejected': isCustomDomainRejected }">{{ customDomainAuditReasonText }}</text>
				<view class="audit-heading">
					<text class="audit-label">部署状态</text>
					<text class="audit-status" :class="'audit-status--' + customDomainDeployStatus.toLowerCase()">
						{{ customDomainDeployStatusText }}
					</text>
				</view>
				<!-- 图四：部署状态加时间 -->
				<text v-if="customDomainDeployTimeText" class="audit-time">{{ customDomainDeployTimeText }}</text>
				<text v-if="customDomainDeployReason" class="audit-reason">{{ customDomainDeployReason }}</text>
			</view>

			<view class="domain-actions">
				<button class="primary-btn domain-save-btn" @click="saveCustomDomain">
					{{ boundCustomDomain ? '更新域名' : '绑定域名' }}
				</button>
				<button v-if="boundCustomDomain" class="danger-btn" @click="removeCustomDomain">解绑域名</button>
			</view>
		</view>

		<!-- #ifdef H5 -->
		<!-- 需求「http↔https 域名协议变更，保存并展示变更历史记录」：商家端也能查自己的域名变更史。
		     甲方口径（2026-10-30）：**此区块只在 Web 端（H5）展示，小程序 / APP 不展示、也不请求该接口**
		     ——所以整块用条件编译 #ifdef H5 包起来，顺便避免小程序端多一次无谓请求、多占包体/流量。
		     背景：变更记录一直有落库，但此前只有管理端「自定义域名 → 操作历史」可见，
		     商家在 Web 端无法确认"我的域名什么时候从 http 改成 https、之后审核/部署结果如何"。
		     数据来自只读接口 GET /shop/my-shop/custom-domain/logs（只返回本店记录）。
		     展示形态：固定高度区域 + 每页 5 条本地分页，翻页不改变页面整体高度；
		     接口失败按"暂无记录"降级，不影响绑定/解绑主流程。 -->
		<view class="page-section domain-log-section">
			<view class="section-heading">
				<text class="section-title">域名变更记录</text>
				<text class="section-desc">绑定、解绑、更换域名、http↔https 协议变更、证书变更都会留痕</text>
			</view>
			<!-- 固定高度容器：高度固定为 5 条卡片的高度（见样式 .domain-log-list），
			     最后一页不足 5 条时也保持同样高度，避免翻页时页面上下跳动。 -->
			<view class="domain-log-list" :class="{ 'domain-log-list--empty': !domainLogs.length }">
				<template v-if="domainLogs.length">
					<view v-for="log in domainLogs" :key="log.id" class="domain-log-item">
						<view class="domain-log-head">
							<text class="domain-log-type">{{ log.changeTypeText || '域名变更' }}</text>
							<text class="domain-log-time">{{ formatDomainTime(log.createTime) }}</text>
						</view>
						<!-- 变更前后都用「含协议」的完整地址，只换协议时也能看出 http://x → https://x -->
						<text class="domain-log-address">{{ formatDomainLogAddress(log) }}</text>
						<view v-if="log.auditStatusText || log.deployStatusText" class="domain-log-status">
							<text v-if="log.auditStatusText" class="domain-log-status-item">审核：{{ log.auditStatusText }}</text>
							<text v-if="log.deployStatusText" class="domain-log-status-item">部署：{{ log.deployStatusText }}</text>
						</view>
					</view>
				</template>
				<text v-else class="domain-log-empty">
					{{ domainLogsLoading ? '加载中...' : (domainLogTotal > 0 ? '本页暂无记录，可翻页查看' : '暂无变更记录') }}
				</text>
			</view>
			<!-- 分页条：只要"总条数 > 0"就显示 —— 不能拿"当前页列表是否为空"来判，
			     否则万一某页取回来是空的，分页条会跟着消失，用户就没法翻回去了。
			     加载中按钮置灰防连点；总条数用后端返回的 total，历史再多数字也准确 -->
			<view v-if="domainLogTotal > 0" class="domain-log-pager">
				<button class="domain-log-page-btn" :disabled="domainLogsFetching || domainLogPage <= 1"
					@click="changeDomainLogPage(-1)">上一页</button>
				<text class="domain-log-page-info">
					第 {{ domainLogPage }} / {{ domainLogTotalPages }} 页 · 共 {{ domainLogTotal }} 条
				</text>
				<button class="domain-log-page-btn" :disabled="domainLogsFetching || domainLogPage >= domainLogTotalPages"
					@click="changeDomainLogPage(1)">下一页</button>
			</view>
		</view>
		<!-- #endif -->
	</view>
</template>

<script>
import baseURL from '@/utils/BaseUrl';
import { getCurrentUserId } from '@/utils/contact.js';
import {
	normalizeProductDetailStyle,
	readProductDetailStyle,
	saveProductDetailStyle
} from '@/utils/productDetailStyle.js';
import {
	normalizeShopViewStyle,
	readShopViewStyle,
	saveShopViewStyle,
	savePrevShopTheme,
	readPrevShopTheme,
	extractThemeBase,
	themeBaseIsStall
} from '@/utils/shopViewStyle.js';
// 需求（甲方 2026-09-22 口径确认）：显示的访问地址默认 http
import { formatShopAddressForDisplay } from '@/utils/shopAddress.js';

// 需求11.1「修复链接店铺更新域名状态没有改变」：仅在域名待审核/待部署时启动短时轮询
const DOMAIN_STATUS_POLL_INTERVAL = 10000;
// 【2026-10-30 需求「先绑定域名、后做DNS解析，页面持续提示未解析」】
// 原实现轮询每次只调 GET link-info「重读旧结论」，并不会让后端重新检测一遍，
// 所以商家先绑定（那一刻还没解析，结论被写成"未解析"）→ 之后才去域名商做解析 →
// 页面不管刷新多少次、轮询多久，拿到的还是那条旧结论，提示永远不会自愈。
// 现在轮询同时承担「定期触发复检」的职责：
//   每 DOMAIN_RECHECK_EVERY_TICKS 次轮询（约 30 秒）真正调一次
//   POST /shop/my-shop/custom-domain/recheck，让后端重跑 DNS 检测并回写结论。
// 【2026-10-30 二次调整（按甲方要求）】不再设"最多几次 / 多少分钟"的上限：
// 只要商家还停在本页，就一直轮询并定期复检，直到
//   ① 离开本页（onHide / onUnload 停止定时器），或
//   ② 解析接口返回"已解析"（checkPassed=true → dnsStatus 变 RESOLVED）——
//      此时轮询立即停止（见 domainPollingNeeded），不再继续跟踪部署状态。
// 保留节拍常量是为了避免每个 10 秒节拍都打一次阻塞式 DNS 查询（recheck 内部是同步 DNS 解析）。
const DOMAIN_RECHECK_EVERY_TICKS = 3;
// onShow 复检限频：商家在页面之间来回切换会反复触发 onShow，
// 这里限制同一页面实例 60 秒内最多自动复检一次，避免把后端 DNS 查询打爆。
const DOMAIN_RECHECK_MIN_INTERVAL_MS = 60000;
// 【2026-10-30 需求「http↔https 域名协议变更，保存并展示变更历史记录」——仅 Web 端】
// 甲方口径：变更记录只在 H5（Web）展示，小程序 / APP 不展示也不请求该接口，
// 因此这些常量用条件编译包起来，小程序构建时会被整体剔除，不占包体、不产生无用代码。
// #ifdef H5
// 商家端「域名变更记录」的展示规则：
//   · 固定高度区域（高度见样式 .domain-log-list，恰好放下 5 条），一屏不滚动、页面不抖动；
//   · 一页 5 条，底部「上一页 / 第 x / y 页 / 下一页」翻页；
//   · 【2026-10-31 改为服务端分页】原来一次性取（最多 200 条）再本地切片，
//     "共 n 条"其实是"已取到的条数"，历史多了数字不准、也翻不到更早的记录；
//     现在每次只按 page/size 取 5 条，总条数用后端返回的 total，页数由 total 计算。
const DOMAIN_LOG_PAGE_SIZE = 5;
// #endif

export default {
	data() {
		return {
			productDetailStyle: readProductDetailStyle(),
			productDetailStyleRequestVersion: 0,
			// 需求11.1 档口批发：客户访问首页风格 'classic' | 'stall'
			shopViewStyle: readShopViewStyle(),
			shopViewStyleSyncing: false,
			// 需求 8：访客按钮登录模式开关。0=跟随平台默认（shop_info 列存 NULL）、
			// 1=点击需要登录（弹登录）、2=跳转对应小程序界面。每个店铺独立保存，
			// 由 /public/shop/{shopLink} 合并后下发给访客。
			buttonLoginSwitch: 0,
			buttonLoginSwitchLoaded: false,
			buttonLoginSwitchSyncing: false,
			// 后端返回的合并后实际模式，用于“跟随平台默认”时把当前生效值告诉商家。
			buttonLoginEffectiveMode: 1,
			shopLink: '',
			customLink: '',
			linkTitle: '',
			// 后端返回的管理端默认值（可能为 null）：仅作为未填写时的 placeholder/预览提示
			defaultLinkTitle: '',
			defaultLinkKeywords: '',
			defaultLinkDescription: '',
			defaultLinkIcon: '',
			linkIcon: '',
			linkKeywords: '',
			linkDescription: '',
			customDomain: '',
			// 图三：服务端已保存的域名（与输入框的 customDomain 区分开），
			// 审核/部署状态只对"已保存的域名"展示，避免刚输入还没保存就显示假状态
			boundCustomDomain: '',
			// 甲方第 1 条：自有域名的访问地址（后端 /shop/my-shop/link-info 新增下发），
			// 与「当前相册网址」（平台相册链接，不再被替换）分开显示/复制。
			customDomainUrl: '',
			customDomainEffective: false,
			// 甲方第 5 条：解析状态（RESOLVED/UNRESOLVED/UNKNOWN）+ 最后一次检测时间戳
			customDomainDnsStatus: 'UNKNOWN',
			customDomainCheckTime: '',
			domainRechecking: false,
			// 【2026-10-30 需求「先绑定域名、后做DNS解析，页面持续提示未解析」】
			// 自动复检的次数预算与限频时间戳：
			//   domainRecheckTimes  —— 本次页面生命周期内已经真正发起过的 recheck 次数，
			//                          只用于排查问题/日志，不再作为"上限"（2026-10-30 二次调整已取消上限）；
			//                          重新绑定域名（saveCustomDomain 成功）时清零重新计数；
			//   lastAutoDomainRecheckAt —— onShow 场景最后一次自动复检的时间戳，用于 60 秒限频。
			domainRecheckTimes: 0,
			lastAutoDomainRecheckAt: 0,
			// 【2026-10-30】平台当前的审核模式（AUTO/MANUAL），由 /shop/my-shop/link-info 下发。
			// 自动复检时要靠它区分「系统检测未通过」与「管理员人工驳回」——两者状态都是 REJECTED，
			// 但只有前者允许被自动复检刷新。拿不到时按最保守的 MANUAL 处理。
			customDomainAuditMode: 'MANUAL',
			// #ifdef H5
			// 【2026-10-30 需求「http↔https 域名协议变更，保存并展示变更历史记录」——仅 Web 端】
			// 商家端「域名变更记录」列表（绑定/解绑/更换域名/协议变更/证书变更），
			// 数据来自只读接口 GET /shop/my-shop/custom-domain/logs（只返回本店记录）。
			// domainLogsLoading 只用于"加载中"占位与防重复请求，不用全屏 loading（避免和其它请求抢弹窗）。
			// 初值为 true：首帧先显示"加载中..."，避免接口回来前闪一下"暂无变更记录"。
			domainLogs: [],
			// 首帧骨架：初值 true，让"加载中..."先出现，避免接口回来前闪一下"暂无变更记录"。
			// 只在**首次**响应结束后变 false，之后翻页不再用它（翻页保留旧列表，不闪空态）。
			domainLogsLoading: true,
			// 请求进行中标记（防连点/防并发）：与上面的骨架态分开，否则初值 true 会把首次请求也挡掉。
			domainLogsFetching: false,
			// 分页状态（2026-10-31 起为服务端分页）：
			//   domainLogPage  —— 当前页码（从 1 开始），翻页时带 page 参数重新请求 5 条；
			//   domainLogTotal —— 后端返回的总条数，用于算总页数与"共 n 条"文案。
			domainLogPage: 1,
			domainLogTotal: 0,
			// #endif
			// 需求「链接店铺域名默认 http 界面」：界面默认 HTTP（原为 https）。
			// 已绑定域名的店铺在 applyLinkInfo 里会回填后端保存的协议，不受这里影响。
			customDomainProtocol: 'http',
			customDomainCertDocId: null,
			customDomainCertName: '',
			customDomainCertUrl: '',
			customDomainPrivateKeyDocId: null,
			customDomainPrivateKeyName: '',
			// 需求11.1：切到 HTTP 时被清掉的证书/私钥凭据快照，切回 HTTPS 时还原（仅存页面内已知值，不凭空造 docId）
			previousHttpsCredential: null,
			// 需求11.1.1：证书/私钥改为粘贴 PEM 文本输入
			certText: '',
			keyText: '',
			dnsRecord: '',
			customDomainAuditStatus: 'PENDING',
			customDomainAuditReason: '',
			// 图四：审核/部署时间（后端 /shop/my-shop/link-info 已下发，原先前端没接）
			customDomainAuditTime: '',
			customDomainDeployStatus: 'PENDING_DEPLOY',
			customDomainDeployReason: '',
			customDomainDeployTime: '',
			// 需求11.1：域名状态短时轮询（停止条件见 syncDomainStatusPolling / stopDomainStatusPolling）
			domainStatusPollTimer: null,
			domainStatusPollTicks: 0,
			// onLoad 已拉过一次，跳过紧随 onLoad 的首次 onShow，避免重复请求
			pageReadyForShowRefresh: false
		};
	},
	computed: {
		/**
		 * 需求（甲方 2026-09-22 口径确认）：**显示的访问地址默认 http**。
		 * - H5 / 链接店铺场景：展示值协议默认 http（不因为实际是 https 就把展示值改成 https）；
		 * - 小程序端展示行为保持不变（原样展示后端下发的地址）。
		 * 口径实现集中在 utils/shopAddress.js，复制/跳转走另一套"实际可用协议"规则（见 copyLink）。
		 */
		shopLinkDisplay() {
			// #ifdef H5
			return formatShopAddressForDisplay(this.shopLink);
			// #endif
			// #ifndef H5
			return this.shopLink;
			// #endif
		},
		shopLinkDomainPrefix() {
			const link = String(this.shopLink || '').trim();
			const match = link.match(/^(https?:\/\/[^/]+)\/?/i);
			// #ifdef H5
			// 链接店铺（H5）场景：前缀也是"显示的访问地址"，默认 http
			return match ? `${formatShopAddressForDisplay(match[1])}/` : 'http://';
			// #endif
			// #ifndef H5
			// 小程序端展示行为保持不变
			return match ? `${match[1]}/` : 'https://';
			// #endif
		},
		/** 未填写时展示管理端默认值提示（无默认值时退回原有提示） */
		linkTitlePlaceholder() {
			return this.formatDefaultPlaceholder(this.defaultLinkTitle, '未设置时使用现有相册网址标题');
		},
		linkKeywordsPlaceholder() {
			return this.formatDefaultPlaceholder(this.defaultLinkKeywords, '用于H5页面关键词，多个关键词可用逗号分隔');
		},
		linkDescriptionPlaceholder() {
			return this.formatDefaultPlaceholder(this.defaultLinkDescription, '用于H5页面描述，一般不超过200个字符');
		},
		/** 图标是选图控件，用「默认图预览 + 文案」代替 placeholder */
		linkIconPreview() {
			return this.linkIcon || this.defaultLinkIcon || '';
		},
		linkIconActionText() {
			if (this.linkIcon) return '更换图片';
			return this.defaultLinkIcon ? '使用管理端默认图标' : '选择图片';
		},
		linkIconDescText() {
			return this.defaultLinkIcon && !this.linkIcon ? '未上传时使用管理端默认图标' : '用于浏览器标签页图标';
		},
		customDomainAuditStatusText() {
			return {
				PENDING: '待审核',
				APPROVED: '审核通过',
				REJECTED: '审核不通过'
			}[this.customDomainAuditStatus] || '待审核';
		},
		customDomainDeployStatusText() {
			return {
				PENDING_DEPLOY: '等待部署',
				ACTIVE: '已生效',
				DEPLOY_FAILED: '部署失败',
				// 甲方第 2 条：审核驳回/商家解绑后，部署状态被置为「已取消」（不再留 ACTIVE 假状态）
				CANCELLED: '已取消'
			}[this.customDomainDeployStatus] || '未部署';
		},
		isCustomDomainRejected() {
			return String(this.customDomainAuditStatus || '').toUpperCase() === 'REJECTED';
		},
		/** 甲方第 1 条：自有域名地址的展示值（默认 http 口径与相册地址一致，见 utils/shopAddress.js） */
		customDomainUrlDisplay() {
			// #ifdef H5
			return formatShopAddressForDisplay(this.customDomainUrl);
			// #endif
			// #ifndef H5
			return this.customDomainUrl;
			// #endif
		},
		/** 甲方第 1 条：自有域名那一行的说明（是否已生效 + 未生效原因） */
		customDomainAddressTip() {
			if (this.customDomainEffective) {
				return '该域名已审核通过并部署生效，可直接复制分享给客户；原有相册链接继续可用';
			}
			const audit = String(this.customDomainAuditStatus || '').toUpperCase();
			if (audit === 'REJECTED') {
				return '该域名审核未通过，暂不可作为访问入口（原相册链接不受影响）';
			}
			if (audit === 'APPROVED') {
				return '审核已通过，等待部署生效后可复制分享（原相册链接不受影响）';
			}
			return '等待管理端审核通过并部署生效后才可用，当前不影响原有相册链接';
		},
		/**
		 * 甲方第 5 条：解析状态提示。
		 * 解析结论写在后端「审核说明」里（带时间戳），这里按后端下发的
		 * customDomainDnsStatus 显示"已解析/未解析"，并提示可重新检测。
		 */
		domainDnsTip() {
			const time = this.formatDomainTime(this.customDomainCheckTime);
			const suffix = time ? `（上次检测：${time}）` : '';
			const status = String(this.customDomainDnsStatus || 'UNKNOWN').toUpperCase();
			if (status === 'RESOLVED') {
				return `解析已检测通过${suffix}；若已更换域名或解析记录，可再次点击检测`;
			}
			if (status === 'UNRESOLVED') {
				return `检测未通过${suffix}；常见原因是域名尚未解析到上面这个地址（或服务器端口不可达），`
					+ '按上面「审核说明」里的原因处理后，再点「重新检测解析」即可刷新';
			}
			return '点「重新检测解析」检查域名是否已解析到上面的地址';
		},
		/**
		 * 图二：管理端驳回后，驳回原因必须展示在小程序上。
		 * 后端 /shop/my-shop/link-info 会下发 customDomainAuditReason；若历史数据/异常情况下为空，
		 * 驳回态也要给一句可读兜底文案，不能整行空白（甲方反馈「小程序没返回驳回文字」）。
		 */
		customDomainAuditReasonText() {
			const reason = String(this.customDomainAuditReason || '').trim();
			if (reason) return reason;
			return this.isCustomDomainRejected ? '审核未通过，请按管理端要求调整域名后重新提交' : '';
		},
		/** 图四：审核状态要带时间 */
		customDomainAuditTimeText() {
			const time = this.formatDomainTime(this.customDomainAuditTime);
			return time ? `审核时间：${time}` : '';
		},
		/** 图四：部署状态要带时间 */
		customDomainDeployTimeText() {
			const time = this.formatDomainTime(this.customDomainDeployTime);
			return time ? `部署时间：${time}` : '';
		},
		/**
		 * 图三：只有「已保存的域名」且输入框内容与它一致时才展示审核/部署状态。
		 * 原实现的条件是 customDomain（输入框 v-model），商家刚敲进域名、还没点保存
		 * 就先看到「待审核/等待部署」，是假状态。
		 */
		showDomainAuditPanel() {
			const bound = this.normalizeDomainValue(this.boundCustomDomain);
			if (!bound) return false;
			return this.normalizeDomainValue(this.customDomain) === bound;
		},
		/** 有已保存域名且审核/部署未结束时才算"待更新状态"，此时才需要轮询 */
		domainStatusPending() {
			if (!String(this.boundCustomDomain || '').trim()) return false;
			const audit = String(this.customDomainAuditStatus || '').toUpperCase();
			const deploy = String(this.customDomainDeployStatus || '').toUpperCase();
			// 甲方第 5 条：解析尚未通过（UNRESOLVED）也要继续短时轮询，
			// 否则"域名解析好了"这件事没有任何机会自动刷新（原来只在 PENDING/PENDING_DEPLOY 时轮询）。
			const dnsUnresolved = String(this.customDomainDnsStatus || '').toUpperCase() === 'UNRESOLVED';
			return audit === 'PENDING' || deploy === 'PENDING_DEPLOY' || dnsUnresolved;
		},
		/**
		 * 【2026-10-30 二次调整（按甲方要求）】是否还需要「轮询跟踪」域名状态。
		 *
		 * 在 domainStatusPending 的基础上再排除「解析已通过」：
		 * 甲方要求"解析接口一返回已解析就把轮询彻底停掉"，不再继续跟踪随后的部署状态
		 * （部署结果由商家下次进入本页的 onShow / 下拉刷新，或管理端后台查看）。
		 *
		 * 语义拆开而不直接改 domainStatusPending，是为了让"待跟踪状态"与"是否继续轮询"
		 * 两个概念各自清晰，避免以后有人复用 domainStatusPending 时语义被悄悄改掉。
		 */
		domainPollingNeeded() {
			if (!this.domainStatusPending) return false;
			return String(this.customDomainDnsStatus || 'UNKNOWN').toUpperCase() !== 'RESOLVED';
		},
		/**
		 * 【2026-10-30 需求「先绑定域名、后做DNS解析，页面持续提示未解析」】是否允许「自动复检解析」。
		 *
		 * 背景：原来只有商家手动点「重新检测解析」才会真的重跑 DNS 检测，
		 * onShow / 轮询都只重读 GET link-info 里的旧结论，于是"先绑定、后解析"时
		 * 页面会永远停在"未解析"（那条结论是绑定时那一刻写死的）。
		 *
		 * 触发自动复检必须同时满足（任何一条不满足都只读状态、不发请求）：
		 *   1. 服务端已保存过域名（boundCustomDomain 非空）——没绑定就没有可检测的对象；
		 *   2. 尚未生效（customDomainEffective=false 且部署状态不是 ACTIVE）——已生效的不去打扰，
		 *      也避免 DNS 抖动时反复检测误判线上入口；
		 *   3. 解析结论是"未解析/未检测过"（UNRESOLVED/UNKNOWN）——已经通过的不需要再检测；
		 *   4. 管理端已经配置了解析地址（dnsRecord 非空）——配置为空时后端每次都会写
		 *      "管理端未配置解析IP地址"，这类复检纯属无效请求，还会把审核说明刷成噪音；
		 *   5. 不是"管理员人工驳回"——人工驳回（例如域名违规）绝不能被自动复检翻回来。
		 *      库里没有独立的人工驳回字段，只能按审核模式 + 审核说明判断：
		 *      人工审核模式下系统检测结论恒以「【检测结果 」开头（见后端 buildCheckReason），
		 *      不以它开头的 REJECTED 一律视为管理员人工裁定，不自动复检；
		 *      自动审核模式下的 REJECTED 是系统检测写出来的，允许复检。
		 *      ⚠️ 已知边界（本次只改前端无法消除）：自动审核模式下若管理员用「驳回」按钮人工驳回，
		 *      前端区分不出来，仍可能被自动复检拉回通过；要彻底解决需后端加独立标记字段。
		 */
		canAutoRecheckDomain() {
			if (!this.normalizeDomainValue(this.boundCustomDomain)) return false;
			if (this.customDomainEffective) return false;
			if (String(this.customDomainDeployStatus || '').toUpperCase() === 'ACTIVE') return false;
			const dnsStatus = String(this.customDomainDnsStatus || 'UNKNOWN').toUpperCase();
			if (dnsStatus !== 'UNRESOLVED' && dnsStatus !== 'UNKNOWN') return false;
			if (!String(this.dnsRecord || '').trim()) return false;
			if (String(this.customDomainAuditStatus || '').toUpperCase() === 'REJECTED'
				&& String(this.customDomainAuditMode || 'MANUAL').toUpperCase() !== 'AUTO') {
				const reason = String(this.customDomainAuditReason || '').trim();
				// 人工审核模式：只有"系统写进去的检测结论"才允许自动复检
				if (reason.indexOf('【检测结果') !== 0) return false;
			}
			return true;
		},
		// #ifdef H5
		/**
		 * 【2026-10-30 需求「http↔https 域名协议变更，保存并展示变更历史记录」——仅 Web 端】
		 * 变更记录总页数（每页 DOMAIN_LOG_PAGE_SIZE=5 条）。
		 *
		 * 【2026-10-31】改用**后端返回的 total** 计算（不再用"已取到的条数"）：
		 * 原来本地切片时 domainLogs 是整份数据，现在 domainLogs 只是当前页 5 条，
		 * 总条数必须来自服务端，否则页数永远是 1。
		 * 至少返回 1，保证模板里"第 1 / 1 页"文案不出现 0。
		 */
		domainLogTotalPages() {
			return Math.max(1, Math.ceil(this.domainLogTotal / DOMAIN_LOG_PAGE_SIZE));
		},
		// #endif
		/** 需求 8：开关当前说明，区分店铺覆盖与平台默认，并说明 H5 的实际能力。 */
		buttonLoginSwitchTip() {
			if (this.buttonLoginSwitch === 2) {
				return '模式2：客户点订单/关注/一键转存/批量转存/自动转存/购物车/商品详情/加购/时间组会直接跳转小程序对应界面；手机 H5 会尝试唤起微信小程序，桌面 H5 或唤起失败时回退登录引导';
			}
			if (this.buttonLoginSwitch === 1) {
				return '模式1：客户点上述按钮会弹出登录引导，登录后继续操作';
			}
			return `跟随平台默认：本店铺不单独覆盖，当前实际生效为「${this.buttonLoginEffectiveMode === 2 ? '跳转对应小程序界面' : '点击需要登录'}」；只影响本店铺`;
		}
	},
	onLoad() {
		this.loadLinkInfo();
		this.loadProductDetailStyleFromServer();
		this.loadShopViewStyleFromServer();
		this.loadButtonLoginSwitch();
		// #ifdef H5
		// 【2026-10-30】域名变更记录：进页面拉一次（只读、失败静默，不影响上面的主流程）。
		// 仅 Web 端调用：小程序 / APP 不展示该区块，也不发这个请求（甲方口径）。
		this.loadDomainLogs();
		// #endif
	},
	/** 需求11.1：从管理端/其它页返回本页时重新拉一次域名审核与部署状态 */
	onShow() {
		if (!this.pageReadyForShowRefresh) {
			this.pageReadyForShowRefresh = true;
			return;
		}
		// 【2026-10-30 需求「先绑定域名、后做DNS解析，页面持续提示未解析」】
		// 原来 onShow 只调 loadLinkInfo（只重读旧结论），商家做完解析再回到本页仍然显示「未解析」。
		// 现在先拉一次最新状态（拿到最新的 boundCustomDomain/dnsRecord/解析结论），
		// 再按条件静默复检一次解析（条件见 canAutoRecheckDomain，限频见 DOMAIN_RECHECK_MIN_INTERVAL_MS）。
		// 副作用：条件满足时会多发一次 POST custom-domain/recheck（静默执行，不占 loading 遮罩）。
		Promise.resolve(this.loadLinkInfo(false, true, true))
			.then(() => this.maybeAutoRecheckDomain())
			.catch(() => {});
	},
	/** 离开页面即停掉轮询，不保留常驻定时器 */
	onHide() {
		this.stopDomainStatusPolling();
	},
	onUnload() {
		this.stopDomainStatusPolling();
	},
	/**
	 * 需求11.1：下拉刷新状态入口（pages.json 已开 enablePullDownRefresh）。
	 *
	 * 【2026-10-31 自查修复】原来这里传的是 loadLinkInfo(false, true)，第三个参数
	 * domainStatusOnly 缺省为 false，等于"以服务端为准回填" —— 商家在 HTTPS 模式粘贴好证书、
	 * 还没点「绑定域名」时下拉刷新一次，刚上传的证书/私钥引用就被服务端旧值覆盖掉，
	 * 又回到"点绑定提示请先上传证书"的死循环（用真实源码 + 真实接口实测复现过：
	 * 下拉刷新后 certDocId 从 99999999 被覆盖成服务端的 10601105）。
	 * 下拉刷新与 onShow/轮询同属"只看状态、不许动商家待提交内容"，因此改为 true。
	 */
	onPullDownRefresh() {
		Promise.resolve(this.loadLinkInfo(false, true, true))
			.then((ok) => {
				if (ok) uni.showToast({ title: '状态已刷新', icon: 'none' });
			})
			.finally(() => {
				uni.stopPullDownRefresh();
			});
	},
	methods: {
		// 店主自己的 userId（本地偏好按店主隔离，读取时带目标店主）
		prefOwnerId() {
			const token = uni.getStorageSync('token');
			if (!token) return '';
			try {
				return getCurrentUserId() || '';
			} catch (e) {
				return '';
			}
		},
		setShopViewStyle(style) {
			const next = normalizeShopViewStyle(style);
			if (next === this.shopViewStyle) return;
			const ownerId = this.prefOwnerId();
			this.shopViewStyle = saveShopViewStyle(ownerId, next);
			this.syncShopViewStyleToServer(next);
		},
		// 进入页面时读取服务端 shop.theme：档口主题由其他设备/入口设置时同步 UI
		async loadShopViewStyleFromServer() {
			try {
				const res = await this.$get('/shop', { shopId: 'mine' }, { showLoading: false });
				const theme = res && res.data ? res.data.theme : '';
				const base = extractThemeBase(theme);
				if (themeBaseIsStall(base)) {
					this.shopViewStyle = saveShopViewStyle(this.prefOwnerId(), 'stall');
				} else {
					this.shopViewStyle = readShopViewStyle(this.prefOwnerId());
				}
			} catch (error) {
				// 接口不可用时保留本地偏好
				this.shopViewStyle = readShopViewStyle(this.prefOwnerId());
			}
		},
		// 尽力同步到服务端：走既有 /shop/update { theme }（后端 theme 自由字符串，客户经 shopHome.theme 读取）
		async syncShopViewStyleToServer(next) {
			if (this.shopViewStyleSyncing) return;
			this.shopViewStyleSyncing = true;
			try {
				let themeValue = 'default';
				const ownerId = this.prefOwnerId();
				if (next === 'stall') {
					// 记录进入档口前的主题，便于“经典”还原原展示方式
					try {
						const mine = await this.$get('/shop', { shopId: 'mine' }, { showLoading: false });
						const curBase = extractThemeBase(mine && mine.data ? mine.data.theme : '');
						if (curBase && !themeBaseIsStall(curBase)) {
							savePrevShopTheme(ownerId, curBase);
						}
					} catch (e) {
						/* ignore：读不到时退回 default 兜底 */
					}
					themeValue = 'stall';
				} else {
					const prevTheme = readPrevShopTheme(ownerId);
					themeValue = prevTheme && !themeBaseIsStall(prevTheme) ? prevTheme : 'default';
				}
				const res = await this.$post('/shop/update', { theme: themeValue });
				if (!res || res.success === false || res.code >= 400) {
					throw new Error((res && (res.message || res.msg)) || '保存失败');
				}
				uni.showToast({
					title: next === 'stall' ? '档口风格已同步，客户打开链接即生效' : '已恢复原展示方式并同步',
					icon: 'none'
				});
			} catch (error) {
				console.warn('同步档口风格到服务端失败:', error);
				uni.showToast({
					title: '本机已生效，云端同步失败，客户访问可能仍显示旧风格',
					icon: 'none',
					duration: 2500
				});
			} finally {
				this.shopViewStyleSyncing = false;
			}
		},
		setProductDetailStyle(style) {
			if (style === this.productDetailStyle) return;
			this.productDetailStyle = saveProductDetailStyle(style);
			this.saveProductDetailStyleToServer(style);
			uni.showToast({
				title: this.productDetailStyle === 'style2' ? '已切换为动态风格' : '已切换为经典风格',
				icon: 'none'
			});
		},
		// ===== 需求11.1-26（甲方后补）：访客按钮登录模式开关（关 / 1 / 2）=====
		/** 0/1/2 之外的取值一律按「关」处理（与后端 parseMode 口径一致） */
		normalizeButtonLoginSwitch(value) {
			const num = Number(value);
			return num === 1 || num === 2 ? num : 0;
		},
		/** 读取本店铺开关（GET /shop/link-button-login/setting）；失败保持默认「跟随平台默认」不打扰商家 */
		async loadButtonLoginSwitch() {
			try {
				const res = await this.$get('/shop/link-button-login/setting', {}, {
					showLoading: false,
					showError: false
				});
				if (res && res.success && res.data) {
					this.buttonLoginSwitch = this.normalizeButtonLoginSwitch(res.data.mode);
					this.buttonLoginEffectiveMode = this.normalizeButtonLoginSwitch(res.data.buttonLoginMode);
					this.buttonLoginSwitchLoaded = true;
				}
			} catch (error) {
				console.warn('读取访客按钮登录模式失败，按默认（跟随平台默认）显示:', error);
			}
		},
		/**
		 * 切换开关：先乐观更新界面，再写本店铺配置（POST /shop/link-button-login/setting）；
		 * 写失败回滚并提示，避免界面显示的和实际生效的不一致。
		 */
		async setButtonLoginSwitch(mode) {
			const next = this.normalizeButtonLoginSwitch(mode);
			if (this.buttonLoginSwitchSyncing) return;
			if (this.buttonLoginSwitchLoaded && next === this.buttonLoginSwitch) return;
			const previous = this.buttonLoginSwitch;
			this.buttonLoginSwitch = next;
			this.buttonLoginSwitchSyncing = true;
			try {
				const res = await this.$post('/shop/link-button-login/setting', { mode: next });
				if (!res || res.success === false) {
					throw new Error((res && (res.message || res.msg)) || '保存失败');
				}
				if (res.data) {
					this.buttonLoginSwitch = this.normalizeButtonLoginSwitch(res.data.mode);
					this.buttonLoginEffectiveMode = this.normalizeButtonLoginSwitch(res.data.buttonLoginMode);
				}
				this.buttonLoginSwitchLoaded = true;
				uni.showToast({
					title: next === 2 ? '已设为：跳转对应小程序界面'
						: (next === 1 ? '已设为：点击需要登录' : '已设为：跟随平台默认'),
					icon: 'none',
					duration: 2000
				});
			} catch (error) {
				this.buttonLoginSwitch = previous;
				console.warn('保存访客按钮登录模式失败:', error);
				uni.showToast({
					title: (error && error.message) || '保存失败，请稍后重试',
					icon: 'none',
					duration: 2500
				});
			} finally {
				this.buttonLoginSwitchSyncing = false;
			}
		},
		async loadProductDetailStyleFromServer() {
			const requestVersion = ++this.productDetailStyleRequestVersion;
			try {
				const res = await this.$get('/user/good-detail-style', {}, { showLoading: false });
				if (requestVersion !== this.productDetailStyleRequestVersion) return;
				if (!res || res.success === false || res.code >= 400) {
					throw new Error((res && res.message) || '获取商品详情风格失败');
				}
				if (requestVersion === this.productDetailStyleRequestVersion) {
					this.productDetailStyle = saveProductDetailStyle(normalizeProductDetailStyle(res.data));
				}
			} catch (error) {
				if (requestVersion === this.productDetailStyleRequestVersion) {
					console.warn('获取商品详情风格失败，使用本地缓存:', error);
				}
			}
		},
		async saveProductDetailStyleToServer(style) {
			++this.productDetailStyleRequestVersion;
			try {
				const res = await this.$post('/user/good-detail-style', {
					style: normalizeProductDetailStyle(style)
				});
				if (!res || res.success === false || res.code >= 400) {
					throw new Error((res && res.message) || '保存商品详情风格失败');
				}
			} catch (error) {
				console.warn('保存商品详情风格失败:', error);
			}
		},
		/** 管理端默认值 → placeholder 文案（过长截断；字段缺失/为 null 时返回原提示） */
		formatDefaultPlaceholder(value, fallbackText, label = '默认') {
			const text = value === undefined || value === null ? '' : String(value).trim();
			if (!text) return fallbackText;
			const brief = text.length > 30 ? `${text.slice(0, 30)}…` : text;
			return `${label}：${brief}`;
		},
		/** 域名归一化：去协议、去路径、去空格、转小写，用于比较"输入框内容 == 已保存域名" */
		normalizeDomainValue(value) {
			return String(value === undefined || value === null ? '' : value)
				.replace(/^https?:\/\//i, '')
				.replace(/\/.*$/, '')
				.trim()
				.toLowerCase();
		},
		/** 图四：后端 LocalDateTime 序列化可能是 "2026-09-17T04:21:45" 或 "2026-09-17 04:21:45"，统一成 "2026-09-17 04:21" */
		formatDomainTime(value) {
			const raw = String(value === undefined || value === null ? '' : value).trim();
			if (!raw) return '';
			const normalized = raw.replace('T', ' ');
			const match = normalized.match(/^(\d{4}-\d{2}-\d{2})\s+(\d{2}:\d{2})/);
			return match ? `${match[1]} ${match[2]}` : normalized;
		},
		/**
		 * @param {object} data 接口返回体
		 * @param {boolean} domainStatusOnly 仅回填域名相关的状态字段。
		 *   修复甲方反馈 11.1-4「图标/关键字/描述/标题来回跳默认值」：onShow 与域名状态 10s 轮询
		 *   复用同一个接口，原先无条件用服务端值覆盖这 4 个商家可编辑字段；商家填了还没保存时
		 *   服务端返回 null，输入框被清空、placeholder 显示「默认：xxx」，观感就是"自己跳回默认值"。
		 *   轮询/返回页面这类非用户触发的刷新只更新域名状态，不再碰这 4 个字段。
		 */
		applyLinkInfo(data = {}, domainStatusOnly = false) {
			// 甲方第 1 条：fullUrl 现在恒为"平台相册链接"（后端不再用自有域名替换），
			// 自有域名地址单独走 customDomainUrl，两者互不覆盖。
			this.shopLink = data.fullUrl || '';
			this.customLink = data.shopLink || '';
			if (!domainStatusOnly) {
				this.linkTitle = data.linkTitle || '';
				// 字段缺失或为 null 时留空字符串，不报错、不阻塞页面
				this.defaultLinkTitle = data.defaultLinkTitle || '';
				this.defaultLinkKeywords = data.defaultLinkKeywords || '';
				this.defaultLinkDescription = data.defaultLinkDescription || '';
				this.defaultLinkIcon = data.defaultLinkIcon || '';
				this.linkIcon = data.linkIcon || '';
				this.linkKeywords = data.linkKeywords || '';
				this.linkDescription = data.linkDescription || '';
			}
			// 图三：boundCustomDomain = 服务端已保存的域名，审核/部署状态面板只认它；
			// customDomain = 输入框的值，只在用户触发的加载里回填。
			// 轮询/onShow 回填（domainStatusOnly=true）不再覆盖商家正在输入的内容——原先会被冲回已保存域名。
			this.boundCustomDomain = data.cleanDomain || '';
			if (!domainStatusOnly) {
				this.customDomain = data.cleanDomain || '';
			}
			// 需求「链接店铺域名默认 http 界面」：界面默认值是 http，不再默认 https。
			// 但要保护存量店铺：只要服务端已经保存了域名（cleanDomain 非空），就沿用后端保存的协议，
			// 不把已经生效的 https 访问地址悄悄改成 http。
			// 未绑定域名（首次绑定 / 已解绑）时界面默认选中 HTTP，商家不额外选择即以 http 提交。
			//
			// 【2026-10-31 自查修复】协议只在「用户触发的加载」时回填。
			// 原来还有一条 `else if (hasSavedDomain) { 用服务端协议回填 }`，让 onShow / 10 秒轮询
			// 也去改协议 —— 于是已绑 http 且未生效的店铺上：商家点 HTTPS、贴好证书，下一次轮询
			// 就把协议刷回 http，`v-if="customDomainProtocol === 'https'"` 的证书区跟着消失，
			// 商家点绑定按 http 提交，表现为"怎么都绑不成 https"（已用真实源码 + 构造报文实测复现：
			// 切到 https 后一次轮询 protocol 被刷回 http）。
			// 协议和证书同属"商家正在编辑的输入"，后台刷新一律不许动；其它设备改了协议的话，
			// 离开重进本页（走 !domainStatusOnly 分支）即可看到最新值。
			const hasSavedDomain = !!this.normalizeDomainValue(this.boundCustomDomain);
			if (!domainStatusOnly) {
				this.customDomainProtocol = hasSavedDomain
					? (data.customDomainProtocol === 'http' ? 'http' : 'https')
					: 'http';
			}
			// 注：这里**故意没有** else 分支 —— 后台刷新（domainStatusOnly=true）不再回填协议，
			// 理由见上方 2026-10-31 自查修复注释（轮询会把商家选的 HTTPS 刷回 http，证书区随之消失）。
			// ================== 【2026-10-31 需求「开发账号绑定https域名会卡住」根因修复】 ==================
			// 原来做什么：下面 5 个证书/私钥字段无条件用服务端值覆盖，onShow 和每 10 秒一次的域名状态轮询
			//   （domainStatusOnly=true）也照覆盖。`data.customDomainCertDocId || null` 在服务端没有证书时
			//   直接写成 null。
			// 为什么要改（已实测复现，不是推测）：商家在 HTTPS 模式下「粘贴 PEM → 使用该文本」后，
			//   证书只以 docId 存在前端（不点「绑定域名」不会写库）。等 10 秒轮询一回来就把刚传的引用
			//   覆盖成服务端旧值：服务端没有该店证书时被清成 null → 点「绑定域名」被
			//   saveCustomDomain 的前置校验拦下（提示「HTTPS模式请先上传证书」），一个请求都不发；
			//   服务端有旧证书时被覆盖回旧 docId → 提交的是旧证书，商家刚传的那份白传。
			//   商家看到的现象就是「https 域名怎么绑都绑不上 / 一直卡住」。
			//   实测（店铺 738 / 18.100xc.top，真实后端 link-info + 本文件真实源码跑轮询 1 个 tick）：
			//   上传后 certDocId=99999999 → 一次轮询后 =10601105，私钥同理由 88888888 → 10601106。
			// 改成什么：
			//   · 用户触发的加载（!domainStatusOnly：进页面、保存后刷新）→ 以服务端为准，
			//     服务端有 docId 就回填、没有就清空（这样换设备/重进页面能看到已上传状态，也不留脏状态）；
			//   · 后台刷新（domainStatusOnly=true：onShow / 10 秒轮询）→ 只做「补空」：
			//     本地为空且服务端有值时才回填；本地已有值（商家刚上传、还没点绑定）一律保留、不覆盖。
			// 预期行为：上传/更换证书后等多久都不会丢，点「绑定域名」提交的一定是商家最后上传的那份。
			// 副作用：轮询期间界面的「已上传证书」提示可能与服务端暂时不同（本地是新传的、尚未落库），
			//   离开页面重进或保存成功后的全量刷新会以服务端为准，不影响落库结果。
			const hasDocId = (value) => value !== null && value !== undefined && String(value).trim() !== '';
			if (!domainStatusOnly) {
				// 用户触发：完全以服务端为准
				const serverCertId = hasDocId(data.customDomainCertDocId) ? data.customDomainCertDocId : null;
				this.customDomainCertDocId = serverCertId;
				this.customDomainCertName = serverCertId ? (data.customDomainCertName || '') : '';
				this.customDomainCertUrl = serverCertId ? (data.customDomainCertUrl || '') : '';
				const serverKeyId = hasDocId(data.customDomainPrivateKeyDocId) ? data.customDomainPrivateKeyDocId : null;
				this.customDomainPrivateKeyDocId = serverKeyId;
				this.customDomainPrivateKeyName = serverKeyId ? (data.customDomainPrivateKeyName || '') : '';
			} else {
				// 后台刷新：只补空，绝不覆盖本地待提交的引用（否则商家刚上传的证书会被冲掉）
				if (!hasDocId(this.customDomainCertDocId) && hasDocId(data.customDomainCertDocId)) {
					this.customDomainCertDocId = data.customDomainCertDocId;
					this.customDomainCertName = data.customDomainCertName || '';
					this.customDomainCertUrl = data.customDomainCertUrl || '';
				}
				if (!hasDocId(this.customDomainPrivateKeyDocId) && hasDocId(data.customDomainPrivateKeyDocId)) {
					this.customDomainPrivateKeyDocId = data.customDomainPrivateKeyDocId;
					this.customDomainPrivateKeyName = data.customDomainPrivateKeyName || '';
				}
			}
			this.customDomainDeployStatus = data.customDomainDeployStatus || 'PENDING_DEPLOY';
			this.customDomainDeployReason = data.customDomainDeployReason || '';
			this.dnsRecord = data.dnsRecord || '';
			this.customDomainAuditStatus = data.customDomainAuditStatus || 'PENDING';
			this.customDomainAuditReason = data.customDomainAuditReason || '';
			// 图四：审核/部署时间（后端已下发，原先前端没接）
			this.customDomainAuditTime = data.customDomainAuditTime || '';
			this.customDomainDeployTime = data.customDomainDeployTime || '';
			// 甲方第 1 条：自有域名访问地址 / 是否已生效（后端新增字段）
			this.customDomainUrl = data.customDomainUrl || '';
			this.customDomainEffective = data.customDomainEffective === true
				&& String(data.customDomainAuditStatus || '').toUpperCase() === 'APPROVED';
			// 甲方第 5 条：解析状态 + 最后一次检测时间戳（后端从审核说明里解析下发）
			this.customDomainDnsStatus = data.customDomainDnsStatus || 'UNKNOWN';
			this.customDomainCheckTime = data.customDomainCheckTime || '';
			// 【2026-10-30】记录审核模式（后端 /shop/my-shop/link-info 已下发 auditMode:AUTO/MANUAL）。
			// 自动复检用它判断 REJECTED 是"系统检测未通过"（可复检）还是"管理员人工驳回"（不可复检）。
			this.customDomainAuditMode = String(data.auditMode || 'MANUAL').toUpperCase();
		},
		// 需求11.1：切换协议不再把已上传的证书/私钥凭据丢掉，切回 HTTPS 时还原（避免绿条消失、被拦“请先上传证书”）
		setDomainProtocol(protocol) {
			const next = protocol === 'http' ? 'http' : 'https';
			if (next === this.customDomainProtocol) return;
			this.customDomainProtocol = next;
			if (next === 'https') {
				this.restoreHttpsCredential();
				return;
			}
			this.snapshotHttpsCredential();
			this.customDomainCertDocId = null;
			this.customDomainCertName = '';
			this.customDomainCertUrl = '';
			this.customDomainPrivateKeyDocId = null;
			this.customDomainPrivateKeyName = '';
		},
		/** 切到 HTTP 前把已上传的凭据存一份快照；没有已知 docId 时不写，避免用空值覆盖上一份有效快照 */
		snapshotHttpsCredential() {
			const certDocId = this.customDomainCertDocId || null;
			const keyDocId = this.customDomainPrivateKeyDocId || null;
			if (!certDocId && !keyDocId) return;
			this.previousHttpsCredential = {
				certDocId,
				certName: this.customDomainCertName || '',
				certUrl: this.customDomainCertUrl || '',
				keyDocId,
				keyName: this.customDomainPrivateKeyName || ''
			};
		},
		/** 切回 HTTPS：只用快照补回“当前为空”的引用；后端 link-info 拉到的值优先，不被快照覆盖 */
		restoreHttpsCredential() {
			const snapshot = this.previousHttpsCredential;
			if (!snapshot) return;
			if (!this.customDomainCertDocId && snapshot.certDocId) {
				this.customDomainCertDocId = snapshot.certDocId;
				this.customDomainCertName = snapshot.certName || '';
				this.customDomainCertUrl = snapshot.certUrl || '';
			}
			if (!this.customDomainPrivateKeyDocId && snapshot.keyDocId) {
				this.customDomainPrivateKeyDocId = snapshot.keyDocId;
				this.customDomainPrivateKeyName = snapshot.keyName || '';
			}
		},
		/**
		 * @param {boolean} showLoading 是否显示全屏 loading
		 * @param {boolean} silent 静默模式（后台轮询/下拉刷新用）：失败不弹 toast
		 * @param {boolean} domainStatusOnly 仅回填域名状态（onShow / 域名轮询用），不回填可编辑的标题/图标/关键词/描述
		 * @returns {Promise<boolean>} 本次是否取到最新状态
		 */
		async loadLinkInfo(showLoading = true, silent = false, domainStatusOnly = false) {
			if (showLoading) uni.showLoading({ title: '加载中...', mask: true });
			try {
				const res = await this.$get('/shop/my-shop/link-info', {}, { showLoading: false });
				if (res && res.success) {
					this.applyLinkInfo(res.data, domainStatusOnly);
					return true;
				}
				if (!silent) uni.showToast({ title: (res && res.message) || '获取链接失败', icon: 'none' });
				return false;
			} catch (error) {
				console.error('获取店铺链接失败:', error);
				if (!silent) uni.showToast({ title: '获取链接失败', icon: 'none' });
				return false;
			} finally {
				if (showLoading) uni.hideLoading();
				// 状态拉回来之后再决定要不要挂/停轮询，避免在无待处理状态时空转
				this.syncDomainStatusPolling();
			}
		},
		// ===== 需求11.1：域名状态自动刷新（onShow / 下拉刷新 / 待审核·待部署时的短时轮询）=====
		/**
		 * 仅「有域名且还需要跟踪」时挂 10s 轮询；已在跑则不重复挂。
		 * 【2026-10-30 二次调整】判定改用 domainPollingNeeded：解析一通过（RESOLVED）就不再挂轮询。
		 */
		syncDomainStatusPolling() {
			if (!this.domainPollingNeeded) {
				this.stopDomainStatusPolling();
				return;
			}
			if (this.domainStatusPollTimer) return;
			this.domainStatusPollTicks = 0;
			this.domainStatusPollTimer = setInterval(async () => {
				this.domainStatusPollTicks += 1;
				// 【2026-10-30 需求「先绑定域名、后做DNS解析，页面持续提示未解析」】
				// 原实现每次轮询都只调 loadLinkInfo：读回来的永远是绑定那一刻写下的旧结论，
				// 解析在绑定之后才做的话"未解析"提示不会自愈，60 秒后连轮询都停了。
				// 现在按节拍把"只读状态"换成"真的复检一次"：
				//   · 每 DOMAIN_RECHECK_EVERY_TICKS 次轮询（约 30 秒）触发一次 recheck；
				//   · 只在 canAutoRecheckDomain 为真时触发（已绑定、未生效、解析未通过、
				//     管理端已配解析地址、且不是管理员人工驳回）；
				//   · 【2026-10-30 二次调整】不再限制复检次数：只要页面还停在这里、解析还没通过，
				//     就一直按节拍复检；解析一通过，canAutoRecheckDomain 自动失效，后续轮询退化为只读状态。
				const shouldRecheck = this.canAutoRecheckDomain
					&& this.domainStatusPollTicks % DOMAIN_RECHECK_EVERY_TICKS === 0;
				if (shouldRecheck) {
					const recheckOk = await this.runDomainRecheck(true);
					// 复检请求本身失败（网络/后端异常）时退回读状态，保证界面至少刷新一次
					if (!recheckOk) await this.loadLinkInfo(false, true, true);
				} else {
					await this.loadLinkInfo(false, true, true);
				}
				// 【2026-10-30 二次调整】去掉"轮询满 N 次（约 X 分钟）就停"的上限：
				// 只要状态还需要跟踪（待审核 / 待部署 / 未解析）就一直轮询；
				// 离开本页由 onHide / onUnload 停表（不保留后台常驻定时器）。
				// 停止条件（二选一）：
				//   ① 已不需要跟踪（已生效，或已无待处理状态）；
				//   ② 解析已通过（dnsStatus=RESOLVED）——按甲方要求，解析一通过就彻底停表，
				//      不再继续跟踪随后的部署状态（部署结果由下次进入本页 / 管理端查看）。
				if (!this.domainPollingNeeded) {
					this.stopDomainStatusPolling();
				}
			}, DOMAIN_STATUS_POLL_INTERVAL);
		},
		stopDomainStatusPolling() {
			if (this.domainStatusPollTimer) {
				clearInterval(this.domainStatusPollTimer);
				this.domainStatusPollTimer = null;
			}
			this.domainStatusPollTicks = 0;
		},
		copyLink() {
			if (!this.shopLink) return;
			// 甲方口径：**展示默认 http，但复制/跳转按实际可用协议**。
			// 这里复制的仍是后端下发的地址（协议＝平台/自有域名实际配置的协议，
			// 未绑定域名时＝平台主域名协议），避免"展示 http、复制出去的链接打不开"
			// （80 端口不通 / 只监听 443 / HSTS 都会让粘出去的 http 链接失效）。
			// 若甲方要求"复制也强制 http"，需先确认服务器 80 端口可用（见报告「需确认」）。
			uni.setClipboardData({
				data: this.shopLink,
				success: () => uni.showToast({ title: '链接已复制', icon: 'success' }),
				fail: () => uni.showToast({ title: '复制失败', icon: 'none' })
			});
		},
		/**
		 * 甲方第 1 条：复制「自有域名访问地址」（与相册链接分开的那一条）。
		 * 只在已生效时可用（未生效的域名复制出去打不开）；协议仍按"实际可用协议"口径。
		 */
		copyCustomDomain() {
			if (!this.customDomainUrl || !this.customDomainEffective) {
				uni.showToast({ title: '域名尚未审核通过/部署生效，暂不可复制', icon: 'none' });
				return;
			}
			// 复制值用后端下发的"实际绑定协议"地址（http 域名给 http、https 域名给 https），
			// 与 copyLink() 的口径一致：展示可默认 http，但复制出去的一定要能打开。
			uni.setClipboardData({
				data: this.customDomainUrl,
				success: () => uni.showToast({ title: '域名地址已复制', icon: 'success' }),
				fail: () => uni.showToast({ title: '复制失败', icon: 'none' })
			});
		},
		/**
		 * 甲方第 5 条：重新检测解析（接口 + 前端按钮）。
		 * 后端 POST /shop/my-shop/custom-domain/recheck 会重新跑 DNS/可达性检测，
		 * 把带时间戳的结论写回「审核说明」，并按审核模式决定状态：
		 * 人工模式检测通过后回到「待审核」（不是直接生效）；自动模式检测通过即通过并部署。
		 */
		recheckCustomDomain() {
			// 【2026-10-30】本方法保留为「商家手动点按钮」的入口，交互与原来完全一致
			// （全屏 loading + 成功/失败都弹 toast）；真正的请求逻辑抽到 runDomainRecheck，
			// 以便轮询/onShow 的自动复检复用同一套实现但保持静默。
			return this.runDomainRecheck(false);
		},
		/**
		 * 【2026-10-30】复检解析的统一实现（手动按钮 + 自动复检共用）。
		 * @param {boolean} auto true=自动复检（轮询 / onShow 触发）：
		 *   · 不弹全屏 loading（不遮挡页面，也不会和用户操作抢弹窗）；
		 *   · 请求失败不 toast（否则每 30 秒弹一次「检测失败」，属于骚扰）；
		 *   · 只有"本次检测通过"才给一句轻提示，未通过则完全静默，靠页面上的解析状态文案表达。
		 * @returns {Promise<boolean>} 是否拿到有效结果；返回 false 时调用方应退回"只读状态"（loadLinkInfo）
		 */
		async runDomainRecheck(auto = false) {
			if (this.domainRechecking) return false;
			this.domainRechecking = true;
			// 成功发起即计入次数预算（无论后端结论是否通过），用于给自动复检封顶
			this.domainRecheckTimes += 1;
			if (!auto) uni.showLoading({ title: '检测中...', mask: true });
			try {
				const res = await this.$post('/shop/my-shop/custom-domain/recheck', {}, {
					showLoading: false,
					showError: false,
					resolveOnBusinessError: true
				});
				const data = (res && res.data) || null;
				if (!res || res.success === false || res.code !== 200 || !data) {
					if (!auto) {
						uni.showToast({
							title: (res && (res.message || res.msg)) || '检测失败，请稍后重试',
							icon: 'none',
							duration: 3000
						});
					}
					return false;
				}
				// 用最新状态刷新界面（解析成功后"未解析"提示会消失、转为正常审核状态）
				await this.loadLinkInfo(false, true, true);
				if (data.checkPassed === true) {
					// 自动复检时也提示一次：这是"解析终于生效"的关键时刻，值得让商家看到
					uni.showToast({
						title: this.customDomainAuditStatus === 'APPROVED'
							? '检测通过：解析已生效'
							: '检测通过：解析已完成，等待管理端审核',
						icon: 'none',
						duration: 3000
					});
				} else if (!auto) {
					uni.showToast({
						title: (data.customDomainAuditReason || '检测未通过：域名还未解析到服务器')
							.replace(/^【检测结果[^】]*】/, ''),
						icon: 'none',
						duration: 4000
					});
				}
				return true;
			} catch (error) {
				console.error('重新检测域名解析失败:', error);
				if (!auto) uni.showToast({ title: '检测失败，请稍后重试', icon: 'none' });
				return false;
			} finally {
				if (!auto) uni.hideLoading();
				this.domainRechecking = false;
			}
		},
		/**
		 * 【2026-10-30 需求「先绑定域名、后做DNS解析，页面持续提示未解析」】
		 * onShow 场景下的静默复检：条件命中 + 未超限频才真的发一次 recheck。
		 *
		 * 说明：商家点完「绑定域名」通常就离开本页去做解析了，等他回到本页时，
		 * 这次 onShow 复检就是"把旧结论刷新成正确状态"的第一时间响应
		 * （本轮只改前端，后端没有定时复检；若商家从不回到本页，仍需后端兜底才能自动推进）。
		 * 停留期间的持续复检由轮询承担（见 syncDomainStatusPolling，无次数上限）。
		 * @returns {Promise<boolean>} 是否真的发起了复检
		 */
		async maybeAutoRecheckDomain() {
			if (!this.canAutoRecheckDomain) return false;
			if (this.domainRechecking) return false;
			const now = Date.now();
			if (now - this.lastAutoDomainRecheckAt < DOMAIN_RECHECK_MIN_INTERVAL_MS) return false;
			this.lastAutoDomainRecheckAt = now;
			return this.runDomainRecheck(true);
		},
		// #ifdef H5
		/**
		 * 【2026-10-30 需求「http↔https 域名协议变更，保存并展示变更历史记录」——仅 Web 端】
		 * 拉取本店「域名变更记录」（只读，不影响审核/部署状态）。
		 * 小程序 / APP 构建时本方法会被条件编译剔除（甲方口径：变更记录只在 Web 端展示）。
		 *
		 * 字段说明（后端已算好，前端不做二次解析）：
		 *   createTime        —— 变更时间（LocalDateTime，用 formatDomainTime 统一成 yyyy-MM-dd HH:mm）
		 *   changeTypeText    —— 变更类型中文：绑定域名 / 解绑域名 / 更换域名 / 协议变更(http↔https) / 证书变更
		 *   oldValue / newValue —— 含协议的完整地址（如 http://abc.com → https://abc.com）；
		 *                         首次绑定、解绑或历史旧文案解析不出时为 null，由 formatDomainLogAddress 回落
		 *   auditStatusText / deployStatusText —— 该次变更当时的审核、部署状态
		 *
		 * 失败降级：接口异常（例如目标库未执行历史表迁移）只 console.warn 并置空列表，
		 * 界面显示"暂无变更记录"，**绝不影响绑定/解绑/重新检测这些主流程**。
		 *
		 * @param {number} page 目标页码（从 1 开始），默认 1
		 * @param {boolean} clampRetry 是否为"页码越界自动纠正"发起的第二次请求（只允许一次，防循环）
		 * @returns {Promise<void>}
		 */
		async loadDomainLogs(page = 1, clampRetry = false) {
			// 并发保护：正在请求时忽略重复点击/重复调用，避免"后到的旧页覆盖新页"
			if (this.domainLogsFetching) return;
			const targetPage = Math.max(1, Number(page) || 1);
			this.domainLogsFetching = true;
			try {
				const res = await this.$get('/shop/my-shop/custom-domain/logs', {
					page: targetPage,
					size: DOMAIN_LOG_PAGE_SIZE
				}, {
					showLoading: false,
					showError: false
				});
				const data = res && res.success ? res.data : null;
				if (Array.isArray(data)) {
					// 兼容老后端（2026-10-31 之前直接返回数组）：整份数据本地切片，条数以数组长度为准
					this.domainLogTotal = data.length;
					const start = (targetPage - 1) * DOMAIN_LOG_PAGE_SIZE;
					this.domainLogs = data.slice(start, start + DOMAIN_LOG_PAGE_SIZE);
				} else {
					this.domainLogs = data && Array.isArray(data.list) ? data.list : [];
					this.domainLogTotal = data && data.total != null
						? Number(data.total) || 0
						: this.domainLogs.length;
				}
				this.domainLogPage = targetPage;
			} catch (error) {
				console.warn('获取域名变更记录失败（不影响绑定/检测）:', error);
				this.domainLogs = [];
				this.domainLogTotal = 0;
				this.domainLogPage = 1;
			} finally {
				this.domainLogsFetching = false;
				// 首次响应结束（无论成功失败）就退出骨架态
				this.domainLogsLoading = false;
			}
			// 【2026-10-31 越界兜底】页码越界时自动回到最后一页，避免"空白页 + 页码 3/2"这种死状态：
			//   场景：商家停在第 2 页时记录变少（例如数据被清理、或另一处操作导致总数下降），
			//   下一次翻页/刷新会取到空列表但 total > 0 —— 这里补一次纠正。
			// 注意：必须放在 finally 之后（放 try 里 return 会被 finally 先把并发标记清掉，和递归打架），
			//   并且用 clampRetry 只允许纠正一次，避免后端异常时来回请求。
			if (!clampRetry && this.domainLogs.length === 0 && this.domainLogTotal > 0
				&& this.domainLogPage > this.domainLogTotalPages) {
				return this.loadDomainLogs(this.domainLogTotalPages, true);
			}
		},
		/**
		 * 变更记录一行的「变更前 → 变更后」文案。
		 * 只换协议时域名文本没变，必须靠 oldValue/newValue 才能看出 http→https；
		 * 首次绑定/解绑或历史旧文案解析不出时回落显示 domainName，保证不留空白。
		 * @param {object} log 一条变更记录
		 * @returns {string} 展示文案
		 */
		formatDomainLogAddress(log) {
			if (!log) return '';
			const oldValue = String(log.oldValue || '').trim();
			const newValue = String(log.newValue || '').trim();
			if (oldValue && newValue) return `${oldValue} → ${newValue}`;
			if (newValue) return newValue;
			if (oldValue) return `${oldValue} → （已解绑）`;
			return String(log.domainName || '').trim();
		},
		/**
		 * 【2026-10-30 / 2026-10-31 服务端分页】变更记录翻页。
		 * @param {number} delta -1=上一页，1=下一页
		 * 现在翻页要真的向后端要下一页的 5 条（page 参数），因此：
		 *   · 越界（<1 或 >总页数）直接 return，不浪费请求；
		 *   · 正在加载中直接 return，防连点造成请求乱序（后到的旧页把新页覆盖掉）。
		 * 加载期间保留当前列表（不清空），避免翻页时闪一下空态。
		 */
		changeDomainLogPage(delta) {
			if (this.domainLogsFetching) return;
			const next = this.domainLogPage + (delta < 0 ? -1 : 1);
			if (next < 1 || next > this.domainLogTotalPages) return;
			this.loadDomainLogs(next);
		},
		// #endif
		async generateRandomLink() {
			uni.showLoading({ title: '生成中...' });
			try {
				const res = await this.$post('/shop/generate-random-link');
				if (res && res.success) {
					this.customLink = res.data || '';
					uni.showToast({ title: '链接后缀生成成功', icon: 'success' });
					return;
				}
				uni.showToast({ title: (res && res.message) || '生成失败', icon: 'none' });
			} catch (error) {
				console.error('生成链接后缀失败:', error);
				uni.showToast({ title: '生成失败，请重试', icon: 'none' });
			} finally {
				uni.hideLoading();
			}
		},
		async saveShopLink() {
			if (!/^[a-zA-Z0-9]{3,12}$/.test(this.customLink)) {
				uni.showToast({ title: '后缀仅支持3-12位字母和数字', icon: 'none' });
				return;
			}
			uni.showLoading({ title: '保存中...' });
			try {
				// 同「重复域名」问题：校验失败被 http.js 先 toast、再被本函数 catch 的
				// 「保存失败，请重试」覆盖，商家看不到「已被使用」的真实原因。
				let validateRes = null;
				try {
					validateRes = await this.$get('/shop/validate/shop-link', {
						shopLink: this.customLink
					}, {
						showLoading: false,
						showError: false,
						resolveOnBusinessError: true
					});
				} catch (validateError) {
					console.warn('校验店铺链接后缀可用性失败:', validateError);
					uni.showToast({
						title: this.buildShopLinkUnavailableText(validateError && (validateError.message || validateError.msg)),
						icon: 'none',
						duration: 3000
					});
					return;
				}
				if (!validateRes || validateRes.code !== 200) {
					const rawText = validateRes && (validateRes.message || validateRes.msg);
					console.warn('店铺链接后缀校验未通过:', validateRes);
					uni.showToast({
						title: this.buildShopLinkUnavailableText(rawText),
						icon: 'none',
						duration: 3000
					});
					return;
				}
				// 【2026-10-31 自查修复：保存设置不得再夹带域名/证书字段】
				// 原来这里会把 customDomain / customDomainProtocol / certDocId / keyDocId 一起提交。
				// 两个后果（实测：粘贴证书 → 点【保存设置】→ certDocId 99999999 被冲回服务端值）：
				//   ① 商家没填域名时 customDomain 为 null，后端 updateWithValidation 整块跳过域名分支，
				//      提交上来的证书 docId 被**静默忽略**不落库，前端却弹"保存成功"；
				//   ② 紧接着下面 loadLinkInfo 以服务端为准回填，把商家刚上传的证书引用覆盖掉
				//      → 又回到"点绑定提示请先上传证书"的死循环。
				// 口径与甲方第 1 条对称：绑域名不许顺手改相册后缀，改相册链接也不许顺手绑域名。
				// 因此本按钮只提交"相册链接"这一节的字段，域名/协议/证书一律由「绑定域名」按钮负责。
				const updateRes = await this.$post('/shop/update', {
					shopLink: this.customLink,
					linkTitle: String(this.linkTitle || '').trim(),
					linkIcon: String(this.linkIcon || '').trim(),
					linkKeywords: String(this.linkKeywords || '').trim(),
					linkDescription: String(this.linkDescription || '').trim()
				});
				if (updateRes && updateRes.success) {
					// 【2026-10-31 自查修复】原来是 loadLinkInfo(false)（以服务端为准回填全部字段）。
					// 本次保存的就是"本页正在显示的值"，没有用服务端覆盖的必要；而覆盖会把商家
					// 尚未提交的证书/私钥引用清掉。改成 domainStatusOnly=true（只补空 + 刷新域名状态），
					// 既保住待提交证书，也能把保存过程中变化的审核/部署状态带回来。
					await this.loadLinkInfo(false, true, true);
					uni.showToast({ title: '保存成功', icon: 'success' });
					return;
				}
				uni.showToast({ title: (updateRes && updateRes.message) || '保存失败', icon: 'none' });
			} catch (error) {
				console.error('保存店铺链接失败:', error);
				uni.showToast({ title: '保存失败，请重试', icon: 'none' });
			} finally {
				uni.hideLoading();
			}
		},
		chooseLinkIcon() {
			uni.chooseImage({
				count: 1,
				sizeType: ['compressed'],
				sourceType: ['album', 'camera'],
				success: (res) => {
					const filePath = res && res.tempFilePaths && res.tempFilePaths[0];
					if (filePath) this.uploadLinkIcon(filePath);
				}
			});
		},
		// 图标恢复默认：清空自定义图标，保存时后端回退默认
		resetLinkIcon() {
			this.linkIcon = '';
			uni.showToast({ title: '已恢复默认图标', icon: 'none' });
		},
		uploadLinkIcon(filePath) {
			uni.showLoading({ title: '上传中...', mask: true });
			uni.uploadFile({
				url: `${baseURL}/local-file/upload`,
				filePath,
				name: 'file',
				formData: { path: 'images/shop-link' },
				header: {
					Authorization: `Bearer ${uni.getStorageSync('token') || ''}`
				},
				success: (res) => {
					let body = null;
					try {
						body = typeof res.data === 'string' ? JSON.parse(res.data) : res.data;
					} catch (error) {
						body = null;
					}
					const data = body && body.data;
					if (res.statusCode >= 200 && res.statusCode < 300 && data && data.fileUrl) {
						this.linkIcon = data.fileUrl;
						return;
					}
					uni.showToast({ title: (body && (body.message || body.msg)) || '上传失败', icon: 'none' });
				},
				fail: () => uni.showToast({ title: '上传失败', icon: 'none' }),
				complete: () => uni.hideLoading()
			});
		},
		chooseDomainCertificate() {
			const chooseFile = uni.chooseFile;
			if (typeof chooseFile === 'function') {
				chooseFile({
					count: 1,
					type: 'file',
					extension: ['.pem', '.crt', '.cer', '.key', '.pfx', '.p12', '.zip'],
					success: (res) => {
						const file = res && res.tempFiles && res.tempFiles[0];
						const filePath = file && (file.path || file.tempFilePath);
						if (filePath) {
							this.uploadDomainCertificate(filePath, file.name || '');
						}
					}
				});
				return;
			}
			uni.chooseMessageFile({
				count: 1,
				type: 'file',
				success: (res) => {
					const file = res && res.tempFiles && res.tempFiles[0];
					const filePath = file && (file.path || file.tempFilePath);
					if (filePath) {
						this.uploadDomainCertificate(filePath, file.name || '');
					}
				}
			});
		},
		uploadDomainCertificate(filePath, fileName) {
			uni.showLoading({ title: '上传中...', mask: true });
			uni.uploadFile({
				url: `${baseURL}/local-file/upload`,
				filePath,
				name: 'file',
				formData: {
					path: 'cert/shop-domain',
					originalName: fileName || ''
				},
				header: {
					Authorization: `Bearer ${uni.getStorageSync('token') || ''}`
				},
				success: (res) => {
					let body = null;
					try {
						body = typeof res.data === 'string' ? JSON.parse(res.data) : res.data;
					} catch (error) {
						body = null;
					}
					const data = body && body.data;
					if (res.statusCode >= 200 && res.statusCode < 300 && data && data.docId) {
						this.customDomainCertDocId = data.docId;
						this.customDomainCertName = data.originalName || fileName || '证书文件';
						this.customDomainCertUrl = data.fileUrl || '';
						uni.showToast({ title: '证书上传成功', icon: 'success' });
						return;
					}
					uni.showToast({ title: (body && (body.message || body.msg)) || '上传失败', icon: 'none' });
				},
				fail: () => uni.showToast({ title: '上传失败', icon: 'none' }),
				complete: () => uni.hideLoading()
			});
		},
		chooseDomainPrivateKey() {
			const chooseFile = uni.chooseFile;
			const onSuccess = (res) => {
				const file = res && res.tempFiles && res.tempFiles[0];
				const filePath = file && (file.path || file.tempFilePath);
				if (filePath) this.uploadDomainPrivateKey(filePath, file.name || '');
			};
			if (typeof chooseFile === 'function') {
				chooseFile({ count: 1, type: 'file', extension: ['.pem', '.key'], success: onSuccess });
				return;
			}
			uni.chooseMessageFile({ count: 1, type: 'file', success: onSuccess });
		},
		uploadDomainPrivateKey(filePath, fileName) {
			uni.showLoading({ title: '上传中...', mask: true });
			uni.uploadFile({
				url: `${baseURL}/local-file/upload`,
				filePath,
				name: 'file',
				formData: { path: 'cert/shop-domain-private', originalName: fileName || '' },
				header: { Authorization: `Bearer ${uni.getStorageSync('token') || ''}` },
				success: (res) => {
					let body = null;
					try {
						body = typeof res.data === 'string' ? JSON.parse(res.data) : res.data;
					} catch (error) {
						body = null;
					}
					const data = body && body.data;
					if (res.statusCode >= 200 && res.statusCode < 300 && data && data.docId) {
						this.customDomainPrivateKeyDocId = data.docId;
						this.customDomainPrivateKeyName = data.originalName || fileName || '私钥文件';
						uni.showToast({ title: '私钥上传成功', icon: 'success' });
						return;
					}
					uni.showToast({ title: (body && (body.message || body.msg)) || '上传失败', icon: 'none' });
				},
				fail: () => uni.showToast({ title: '上传失败', icon: 'none' }),
				complete: () => uni.hideLoading()
			});
		},
		// ===== 需求11.1.1：证书/私钥改为粘贴 PEM 文本，经 /local-file/upload-text 落库取 docId =====
		submitCertText() {
			this.submitPemText('certificate', '证书');
		},
		submitKeyText() {
			this.submitPemText('private_key', '私钥');
		},
		async submitPemText(scene, label) {
			const isCert = scene === 'certificate';
			const content = String(isCert ? this.certText : this.keyText || '').trim();
			// 输入为空：清空对应 docId（视为不再选用）
			if (!content) {
				const had = isCert ? this.customDomainCertDocId : this.customDomainPrivateKeyDocId;
				if (isCert) {
					this.customDomainCertDocId = null;
					this.customDomainCertName = '';
					this.customDomainCertUrl = '';
				} else {
					this.customDomainPrivateKeyDocId = null;
					this.customDomainPrivateKeyName = '';
				}
				uni.showToast({ title: had ? `已清除${label}` : `请先粘贴${label} PEM 文本`, icon: 'none' });
				return;
			}
			// 校验 PEM 头尾标记
			if (content.indexOf('-----BEGIN ') === -1 || content.indexOf('-----END ') === -1) {
				uni.showToast({
					title: `${label}文本需包含 -----BEGIN ... ----- 与 -----END ... ----- 标记`,
					icon: 'none'
				});
				return;
			}
			// ============ 【2026-10-31 需求「开发账号绑定https域名会卡住」：贴错框就地拦下】============
			// 原来做什么：只校验有 BEGIN/END 标记，然后把文本交给后端；后端当时也只校验标记一致性，
			//   于是「证书贴进私钥框」「私钥贴进证书框」能一路通过上传→保存→审核，直到部署器用
			//   openssl 校验才失败，商家界面只看到"部署已取消"，不知道是贴错了，只能反复重传。
			// 为什么要改：测试库 15 次 https 部署里 9 次失败，全部是 openssl 读不出证书/私钥，
			//   对应的文档就是"私钥位放的是 6087 字节的证书 / 证书位放的是 1704 字节的私钥"。
			// 改成什么：提交前按 PEM 块标签判定角色 —— 证书框必须含 CERTIFICATE 且不能含 PRIVATE KEY，
			//   私钥框必须含 PRIVATE KEY 且不能含 CERTIFICATE；不合格就地提示，不再发请求。
			//   （后端 validatePemContent 同步加了同一套规则做兜底，两端口径一致。）
			// 预期行为：贴错框时立刻看到"请把证书粘贴到上面的「HTTPS 证书」框"这类明确提示。
			// 副作用：证书与私钥混在一个文本框里提交会被拦（提示分开粘贴），这是有意的，
			//   否则私钥会被写进公开可访问的证书目录。
			const pemLabels = (content.match(/-----BEGIN [A-Z0-9 ]+-----/g) || [])
				.map((block) => block.replace(/^-----BEGIN /, '').replace(/-----$/, ''));
			const hasCertBlock = pemLabels.some((name) => /CERTIFICATE$/.test(name));
			const hasKeyBlock = pemLabels.some((name) => /PRIVATE KEY$/.test(name));
			if (isCert) {
				if (hasKeyBlock) {
					uni.showToast({
						title: '这里只能放证书：检测到私钥内容，请粘贴到下面的「HTTPS 私钥」框',
						icon: 'none',
						duration: 3000
					});
					return;
				}
				if (!hasCertBlock) {
					uni.showToast({
						title: '证书内容需包含 -----BEGIN CERTIFICATE----- 块',
						icon: 'none',
						duration: 3000
					});
					return;
				}
			} else {
				if (hasCertBlock) {
					uni.showToast({
						title: '这里只能放私钥：检测到证书内容，请粘贴到上面的「HTTPS 证书」框',
						icon: 'none',
						duration: 3000
					});
					return;
				}
				if (!hasKeyBlock) {
					uni.showToast({
						title: '私钥内容需包含 -----BEGIN ... PRIVATE KEY----- 块',
						icon: 'none',
						duration: 3000
					});
					return;
				}
			}
			uni.showLoading({ title: '提交中...', mask: true });
			try {
				const res = await this.$post('/local-file/upload-text', {
					content,
					scene,
					originalName: isCert ? 'certificate.pem' : 'private_key.pem'
				});
				const data = res && res.data;
				if (res && res.success && data && data.docId) {
					if (isCert) {
						this.customDomainCertDocId = data.docId;
						this.customDomainCertName = data.originalName || '证书文本';
						this.customDomainCertUrl = data.fileUrl || '';
						this.certText = '';
					} else {
						this.customDomainPrivateKeyDocId = data.docId;
						this.customDomainPrivateKeyName = data.originalName || '私钥文本';
						this.keyText = '';
					}
					uni.showToast({ title: `${label}已提交，请点击“绑定域名”保存`, icon: 'none' });
					return;
				}
				uni.showToast({ title: (res && (res.message || res.msg)) || `${label}提交失败`, icon: 'none' });
			} catch (error) {
				console.error(`上传${label}文本失败:`, error);
				uni.showToast({ title: `${label}提交失败，请重试`, icon: 'none' });
			} finally {
				uni.hideLoading();
			}
		},
		/**
		 * 后端校验失败文案是否属于「域名被占用 / 重复」。
		 * 后端 ShopLinkValidationServiceImpl#validateDomainUniqueness 返回
		 * 「自定义域名已被使用，请选择其他域名」（错误码 DOMAIN_DUPLICATE，但 Result.error 只带文字），
		 * 所以这里按文案关键词判定；格式错误等其它原因不误判。
		 */
		isDuplicateDomainText(text) {
			return /已被使用|已被占用|已被绑定|已绑定|重复|占用/.test(String(text || ''));
		},
		/**
		 * 需求：重复域名保存时给商家一句明确的提示，不再只说「绑定失败，请重试」。
		 * @param {string} rawText 后端原始文案（可能是 null）
		 */
		buildDomainUnavailableText(rawText) {
			const raw = String(rawText === undefined || rawText === null ? '' : rawText).trim();
			if (!raw || this.isDuplicateDomainText(raw)) {
				return '该域名已被占用（重复），请更换其他域名';
			}
			return `域名不可用：${raw}`;
		},
		/** 店铺链接后缀（相册网址后缀）被占用时的明确文案，规则同 buildDomainUnavailableText */
		buildShopLinkUnavailableText(rawText) {
			const raw = String(rawText === undefined || rawText === null ? '' : rawText).trim();
			if (!raw || /已被使用|已被占用|重复|占用/.test(raw)) {
				return '该链接后缀已被占用（重复），请更换其他后缀';
			}
			return `后缀不可用：${raw}`;
		},
		async saveCustomDomain() {
			const domain = String(this.customDomain || '')
				.replace(/^https?:\/\//i, '')
				.replace(/\/.*$/, '')
				.trim();
			const domainReg = /^([a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?\.)+[a-zA-Z]{2,}$/;
			if (!domainReg.test(domain)) {
				uni.showToast({ title: '请输入有效的域名格式', icon: 'none' });
				return;
			}
			if (this.customDomainProtocol === 'https' && !this.customDomainCertDocId) {
				uni.showToast({ title: 'HTTPS模式请先上传证书：粘贴PEM后点击“使用该文本”', icon: 'none' });
				return;
			}
			if (this.customDomainProtocol === 'https' && !this.customDomainPrivateKeyDocId) {
				uni.showToast({ title: 'HTTPS模式请先上传私钥：粘贴PEM后点击“使用该文本”', icon: 'none' });
				return;
			}
			this.customDomain = domain;
			uni.showLoading({ title: '保存中...' });
			try {
				// 需求：更换链接店铺时「重复域名保存」的提示要准确（原先后端返回 400 +
				// utils/http.js 先 toast 一次、紧接着本函数 catch 又 toast「绑定失败，请重试」，
				// 后者把前者的「自定义域名已被使用」覆盖掉，商家只看到含糊的「绑定失败」）。
				// 这里改为：校验请求自行处理业务错误（不弹通用 toast、不抛），由下面的
				// isDuplicateDomainText / buildDomainUnavailableText 给出明确文案。
				let validateRes = null;
				try {
					validateRes = await this.$get('/shop/validate/custom-domain', {
						customDomain: domain
					}, {
						showLoading: false,
						showError: false,
						resolveOnBusinessError: true
					});
				} catch (validateError) {
					console.warn('校验自定义域名可用性失败:', validateError);
					uni.showToast({
						title: this.buildDomainUnavailableText(validateError && (validateError.message || validateError.msg)),
						icon: 'none',
						duration: 3000
					});
					return;
				}
				if (!validateRes || validateRes.code !== 200) {
					const rawText = validateRes && (validateRes.message || validateRes.msg);
					console.warn('自定义域名校验未通过:', validateRes);
					uni.showToast({
						title: this.buildDomainUnavailableText(rawText),
						icon: 'none',
						duration: 3000
					});
					return;
				}
				// 甲方第 1 条：绑定自有域名**不得替换/覆盖店铺原有相册链接（含短链）**。
				// 原实现把输入框里的 shopLink 一起提交，等于"绑域名"顺手改掉相册后缀
				// （商家没点「保存设置」也会生效）→ 这里不再提交 shopLink 字段，
				// 相册后缀只由上面的「保存设置」按钮（saveShopLink）负责。
				const updateRes = await this.$post('/shop/update', {
					customDomain: domain,
					customDomainProtocol: this.customDomainProtocol,
					customDomainCertDocId: this.customDomainProtocol === 'https' ? this.customDomainCertDocId : null,
					customDomainPrivateKeyDocId: this.customDomainProtocol === 'https' ? this.customDomainPrivateKeyDocId : null
				});
				if (updateRes && updateRes.success) {
					// 【2026-10-30】重新绑定 / 换协议 / 换证书后，把自动复检的计数与限频时间戳清零：
					// 让新域名的解析复检从头开始（计数只用于排查，限频清零可让 onShow 立即复检一次）。
					this.domainRecheckTimes = 0;
					this.lastAutoDomainRecheckAt = 0;
					await this.loadLinkInfo(false);
					// #ifdef H5
					// 【2026-10-30】绑定/换协议/换证书成功立刻刷新变更记录，商家能马上看到这次操作留痕。
					// 不 await：历史列表只是展示，不能因为它慢/失败耽误绑定成功的提示。
					// 仅 Web 端调用（小程序 / APP 不展示变更记录区块）。
					this.loadDomainLogs();
					// #endif
					uni.showToast({
						title: this.customDomainAuditStatus === 'APPROVED' ? '域名审核通过' : '域名已提交审核',
						icon: this.customDomainAuditStatus === 'APPROVED' ? 'success' : 'none'
					});
					return;
				}
				uni.showToast({ title: (updateRes && updateRes.message) || '绑定失败', icon: 'none' });
			} catch (error) {
				console.error('绑定域名失败:', error);
				uni.showToast({ title: '绑定失败，请重试', icon: 'none' });
			} finally {
				uni.hideLoading();
			}
		},
		removeCustomDomain() {
			uni.showModal({
				title: '确认解绑',
				content: '确定要解绑自定义域名吗？',
				success: async (modalRes) => {
					if (!modalRes.confirm) return;
					uni.showLoading({ title: '解绑中...' });
					try {
						const updateRes = await this.$post('/shop/update', {
							customDomain: '',
							shopLink: this.customLink
						});
						if (updateRes && updateRes.success) {
							await this.loadLinkInfo(false);
							// #ifdef H5
							// 【2026-10-30】解绑成功也刷新变更记录（会多出一条"解绑域名"），同样不 await；
							// 仅 Web 端调用（小程序 / APP 不展示变更记录区块）。
							this.loadDomainLogs();
							// #endif
							uni.showToast({ title: '域名解绑成功', icon: 'success' });
							return;
						}
						uni.showToast({ title: (updateRes && updateRes.message) || '解绑失败', icon: 'none' });
					} catch (error) {
						console.error('解绑域名失败:', error);
						uni.showToast({ title: '解绑失败，请重试', icon: 'none' });
					} finally {
						uni.hideLoading();
					}
				}
			});
		}
	}
};
</script>

<style lang="scss" scoped>
.shop-link-page {
	min-height: 100vh;
	padding: 24rpx 24rpx calc(48rpx + env(safe-area-inset-bottom));
	box-sizing: border-box;
	background: #f5f7fa;
	color: #172033;
}

.current-link-section,
.page-section {
	padding: 32rpx;
	background: #ffffff;
	border: 1rpx solid #e8ecf2;
	border-radius: 16rpx;
	box-sizing: border-box;
}

.page-section {
	margin-top: 24rpx;
}

.section-heading {
	display: flex;
	flex-direction: column;
	gap: 8rpx;
	margin-bottom: 28rpx;
}

.section-title {
	font-size: 32rpx;
	font-weight: 600;
	color: #172033;
}

.section-desc,
.field-tip,
.icon-picker-desc,
.dns-tip,
.audit-reason {
	font-size: 24rpx;
	line-height: 1.5;
	color: #7b8494;
}

.current-link-row {
	display: flex;
	align-items: center;
	gap: 16rpx;
}

.current-link-text {
	flex: 1;
	min-width: 0;
	padding: 22rpx 24rpx;
	background: #f7f9fc;
	border: 1rpx solid #e2e7ef;
	border-radius: 12rpx;
	font-size: 25rpx;
	line-height: 1.45;
	color: #344054;
	word-break: break-all;
}

button {
	margin: 0;
}

button::after {
	border: 0;
}

.copy-link-btn,
.primary-btn,
.secondary-btn,
.danger-btn {
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 8rpx;
	height: 76rpx;
	padding: 0 26rpx;
	border-radius: 12rpx;
	font-size: 27rpx;
	line-height: 76rpx;
	white-space: nowrap;
}

.copy-link-btn,
.primary-btn {
	background: #2563eb;
	color: #ffffff;
}

.copy-link-btn[disabled] {
	background: #a8b4c6;
	color: #ffffff;
}

.primary-btn {
	width: 100%;
	margin-top: 30rpx;
}

.field-block + .field-block {
	margin-top: 28rpx;
}

.field-label {
	display: block;
	margin-bottom: 14rpx;
	font-size: 27rpx;
	font-weight: 500;
	color: #344054;
}

.field-label-row {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 16rpx;
	margin-bottom: 14rpx;
}

.field-label-row .field-label {
	margin-bottom: 0;
}

.field-count {
	flex: none;
	font-size: 23rpx;
	color: #98a2b3;
}

.icon-reset {
	flex: none;
	font-size: 25rpx;
	color: #2563eb;
	padding: 4rpx 0;
}

.suffix-row {
	display: flex;
	align-items: stretch;
	gap: 14rpx;
}

.suffix-input-wrap,
.domain-input-wrap,
.text-input,
.desc-input {
	min-height: 82rpx;
	border: 1rpx solid #dce2eb;
	border-radius: 12rpx;
	background: #ffffff;
	box-sizing: border-box;
}

.suffix-input-wrap,
.domain-input-wrap {
	display: flex;
	align-items: center;
	overflow: hidden;
}

.suffix-input-wrap {
	flex: 1;
	min-width: 0;
}

.domain-prefix,
	.protocol-prefix {
		flex: none;
		font-size: 25rpx;
		color: #697386;
		white-space: nowrap;
	}

	.protocol-switch {
		display: flex;
		gap: 12rpx;
		margin-bottom: 14rpx;
	}

	.protocol-option {
		min-width: 128rpx;
		padding: 16rpx 20rpx;
		border: 1rpx solid #dce2eb;
		border-radius: 12rpx;
		background: #ffffff;
		font-size: 26rpx;
		text-align: center;
		color: #475467;
		box-sizing: border-box;
	}

	.protocol-option.active {
		background: #eaf2ff;
		border-color: #2563eb;
		color: #2563eb;
		font-weight: 600;
	}

.domain-prefix-wrap {
	align-self: stretch;
	display: flex;
	flex: none;
	align-items: center;
	gap: 10rpx;
	max-width: 390rpx;
	padding: 0 18rpx;
	background: #f1f4f8;
	border-right: 2rpx solid #ccd4df;
	box-sizing: border-box;
}

.domain-prefix {
	max-width: 290rpx;
	overflow: hidden;
	text-overflow: ellipsis;
	color: #475467;
}

.suffix-edit-wrap {
	display: flex;
	flex: 1;
	min-width: 0;
	align-items: center;
	padding-left: 16rpx;
	background: #ffffff;
}

.suffix-input,
.domain-input {
	flex: 1;
	min-width: 0;
	height: 80rpx;
	font-size: 27rpx;
	color: #172033;
}

.suffix-input {
	padding-right: 18rpx;
}

.domain-input {
	padding-right: 18rpx;
}

.text-input {
	width: 100%;
	height: 82rpx;
	padding: 0 22rpx;
	font-size: 27rpx;
	color: #172033;
}

.desc-input {
	width: 100%;
	height: 96rpx;
	min-height: 96rpx;
	padding: 14rpx 22rpx;
	font-size: 27rpx;
	line-height: 1.5;
	color: #172033;
}

.field-tip {
	display: block;
	margin-top: 10rpx;
}

.random-btn {
	flex: none;
	height: 82rpx;
	line-height: 82rpx;
	background: #eef4ff;
	color: #2563eb;
}

.icon-picker {
	display: flex;
	align-items: center;
	gap: 18rpx;
	min-height: 112rpx;
	padding: 16rpx 20rpx;
	border: 1rpx solid #dce2eb;
	border-radius: 12rpx;
	box-sizing: border-box;
}

.link-icon-preview,
.link-icon-empty {
	flex: none;
	width: 80rpx;
	height: 80rpx;
	border-radius: 10rpx;
}

.link-icon-preview {
	background: #f0f2f5;
}

.link-icon-empty {
	display: flex;
	align-items: center;
	justify-content: center;
	background: #f3f5f8;
}

.icon-picker-copy {
	display: flex;
	flex: 1;
	min-width: 0;
	flex-direction: column;
	gap: 6rpx;
}

.icon-picker-title {
	font-size: 27rpx;
	color: #344054;
}

.dns-panel,
.audit-panel,
/* 甲方第 1 条：新增的「自有域名绑定」地址展示块（与解析地址面板同风格） */
.domain-address-panel {
	margin-top: 24rpx;
	padding: 22rpx 24rpx;
	border-radius: 12rpx;
	background: #f7f9fc;
}

/* 甲方第 5 条：重新检测解析按钮行 */
.domain-recheck-row {
	margin-top: 20rpx;
}

.domain-recheck-btn {
	width: 100%;
	height: 76rpx;
	padding: 0 26rpx;
	border-radius: 12rpx;
	font-size: 27rpx;
	line-height: 76rpx;
	background: #eef2f9;
	color: #2563eb;
}

.domain-recheck-btn[disabled] {
	background: #f2f4f8;
	color: #9aa3b2;
}

.dns-row,
.audit-heading {
	display: flex;
	align-items: center;
	justify-content: space-between;
	gap: 20rpx;
}

.dns-label,
.audit-label {
	font-size: 26rpx;
	color: #596273;
}

.dns-value {
	font-size: 26rpx;
	font-weight: 600;
	color: #2563eb;
	word-break: break-all;
}

.dns-tip,
.audit-reason {
	display: block;
	margin-top: 12rpx;
}

/* 图四：审核/部署时间 */
.audit-time {
	display: block;
	margin-top: 10rpx;
	font-size: 23rpx;
	color: #8d97a8;
}

/* 图二：驳回原因要显眼，避免被当成普通说明略过 */
.audit-reason--rejected {
	padding: 12rpx 16rpx;
	border-radius: 8rpx;
	background: #ffe4e2;
	color: #b42318;
	font-size: 24rpx;
}

.audit-status {
	padding: 6rpx 16rpx;
	border-radius: 999rpx;
	font-size: 23rpx;
}

.audit-status--pending {
	background: #fff4d6;
	color: #9a6700;
}

.audit-status--approved {
	background: #def7e8;
	color: #18794e;
}

.audit-status--rejected {
	background: #ffe4e2;
	color: #b42318;
}

	.domain-actions {
		display: flex;
		gap: 16rpx;
		margin-top: 30rpx;
	}

	.cert-status-row {
		margin-bottom: 14rpx;
		padding: 14rpx 20rpx;
		border: 1rpx solid #bfe8d2;
		border-radius: 10rpx;
		background: #e6f7ee;
	}

	.cert-status-text {
		font-size: 25rpx;
		line-height: 1.4;
		color: #18794e;
	}

	.cert-text-input {
		width: 100%;
		min-height: 120rpx;
		padding: 18rpx 22rpx;
		border: 1rpx solid #dce2eb;
		border-radius: 12rpx;
		background: #ffffff;
		box-sizing: border-box;
		font-size: 24rpx;
		line-height: 1.5;
		color: #172033;
	}

	.cert-text-actions {
		display: flex;
		align-items: center;
		justify-content: space-between;
		gap: 20rpx;
		margin-top: 16rpx;
	}

	.cert-use-btn {
		flex: none;
		height: 68rpx;
		line-height: 68rpx;
		padding: 0 30rpx;
		border-radius: 10rpx;
		background: #2563eb;
		color: #ffffff;
		font-size: 25rpx;
	}

	.cert-file-alt {
		flex: none;
		padding: 10rpx 0;
		font-size: 24rpx;
		color: #2563eb;
	}

	.cert-key-block {
		margin-top: 30rpx;
		padding-top: 28rpx;
		border-top: 1rpx dashed #e2e7ef;
	}

/* 【2026-10-30 需求「http↔https 域名协议变更，保存并展示变更历史记录」】
   商家端「域名变更记录」：固定高度区域 + 每页 5 条本地分页。
   高度算法（务必与 SFC 里的 pagination 保持一致，改一条要一起改）：
     单条卡片高 168rpx，卡片间距 12rpx，5 条 => 168*5 + 12*4 = 888rpx。
   固定高度是为了翻页时不改变页面高度、不出现上下跳动；
   卡片内部用 overflow:hidden + 地址省略号，防止超长域名把固定高度撑破。 */
.domain-log-list {
	height: 888rpx;
	margin-top: 8rpx;
	overflow: hidden;
}

/* 无记录/加载中：不占 888rpx 的大空白（新店铺一条记录都没有时那样太占屏幕），
   压成 180rpx 只放一行文案；有记录时才启用上面的固定高度，因此不存在"翻页抖动"问题。 */
.domain-log-list--empty {
	display: flex;
	align-items: center;
	justify-content: center;
	height: 180rpx;
	border-radius: 12rpx;
	background: #f7f9fc;
}

.domain-log-item {
	box-sizing: border-box;
	height: 168rpx;
	overflow: hidden;
	padding: 18rpx 22rpx;
	border-radius: 12rpx;
	background: #f7f9fc;
}

.domain-log-item + .domain-log-item {
	margin-top: 12rpx;
}

.domain-log-head {
	display: flex;
	align-items: center;
	justify-content: space-between;
}

.domain-log-type {
	font-size: 26rpx;
	font-weight: 600;
	color: #172033;
}

.domain-log-time {
	font-size: 22rpx;
	color: #8b919a;
}

/* 变更前/后地址：固定单行 + 省略号（完整内容可在管理端「操作历史」查看），保证卡片高度恒定 */
.domain-log-address {
	display: block;
	margin-top: 6rpx;
	overflow: hidden;
	font-size: 24rpx;
	line-height: 34rpx;
	color: #344054;
	white-space: nowrap;
	text-overflow: ellipsis;
}

.domain-log-status {
	display: flex;
	flex-wrap: wrap;
	gap: 16rpx;
	margin-top: 6rpx;
	overflow: hidden;
}

.domain-log-status-item {
	font-size: 22rpx;
	color: #697386;
}

/* 分页条：上一页 / 第 x / y 页 · 共 n 条 / 下一页 */
.domain-log-pager {
	display: flex;
	align-items: center;
	justify-content: space-between;
	margin-top: 18rpx;
}

.domain-log-page-btn {
	min-width: 132rpx;
	height: 60rpx;
	padding: 0 18rpx;
	margin: 0;
	border-radius: 10rpx;
	font-size: 24rpx;
	line-height: 60rpx;
	background: #eef2f9;
	color: #2563eb;
}

.domain-log-page-btn::after {
	border: 0;
}

.domain-log-page-btn[disabled] {
	background: #f2f4f8;
	color: #9aa3b2;
}

.domain-log-page-info {
	flex: 1;
	text-align: center;
	font-size: 23rpx;
	color: #697386;
}

.domain-log-empty {
	font-size: 24rpx;
	color: #8b919a;
}

.domain-actions .primary-btn {
	flex: 1;
	margin-top: 0;
}

.danger-btn {
	flex: none;
	background: #fff1f0;
	color: #c4322b;
}

@media (max-width: 380px) {
	.current-link-row,
	.suffix-row {
		align-items: stretch;
		flex-direction: column;
	}

	.copy-link-btn,
	.random-btn {
		width: 100%;
	}

	.domain-prefix {
		max-width: 200rpx;
	}

	.domain-prefix-wrap {
		max-width: 290rpx;
	}
}

/* 切换风格（经典/动态） */
.detail-style-switch {
	display: flex;
	gap: 20rpx;
}

.detail-style-option {
	flex: 1;
	display: flex;
	align-items: center;
	justify-content: center;
	gap: 12rpx;
	height: 96rpx;
	border: 2rpx solid #dce2eb;
	border-radius: 14rpx;
	background: #ffffff;
	font-size: 27rpx;
	color: #475467;
	box-sizing: border-box;
}

.detail-style-option--active {
	background: #eaf2ff;
	border-color: #2563eb;
	color: #2563eb;
	font-weight: 600;
}

/* 客户访问首页风格提示（需求11.1 档口） */
.shop-view-tip {
	display: block;
	margin-top: 18rpx;
}
</style>
