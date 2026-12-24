<template>
	<scroll-view v-if="allFriends.length > 0" scroll-x class="list" :show-scrollbar="false"
		@touchstart="onTouchStart" @touchmove="onTouchMove">
		<view class="item" v-for="(item, index) in listWithMore" :key="item.id"
			@click="item.isMore ? goToMore() : goToUser(item)">
			<view class="avatar">
				<template v-if="item.isMore">
					<u-icon name="more-dot-fill" size="36" color="#999"></u-icon>
				</template>
				<template v-else>
					<image v-if="getFriendAvatar(item) && !avatarErrorIds.includes(item.id)"
						:src="getFriendAvatar(item)" mode="aspectFill"
						class="avatar-img" @error="onAvatarError(item.id)"></image>
					<u-icon v-else class="avatar-placeholder" name="account-fill" size="36" color="#999"></u-icon>
					<view class="dot" :class="{ 'online': isOnlineDot(item), 'offline': !isOnlineDot(item) }"></view>
				</template>
			</view>
			<view class="name">{{ item.isMore ? '查看更多' : (item.nickname || '未知用户') }}</view>
		</view>
	</scroll-view>

	<view v-else class="nav-bar">
		<view class="title-box">
			<u-icon name="account-fill" size="38"></u-icon>
			<text class="title-text">动态</text>
		</view>
	</view>
</template>

<script>
import {
	uploadUrl
} from '@/utils/BaseUrl';
import { imageUtil } from '@/utils/imageUtil.js';
export default {
	props: {
		allFriends: {
			type: Array,
			default: []
		}
	},
	data() {
		return {
			uploadsrc: uploadUrl,
			avatarErrorIds: [], // 头像加载失败时改用默认图标
			_touchStartX: 0,
			_touchStartY: 0,
		};
	},
	computed: {
		displayList() {
			// 在线状态签名：逐项记录，精确反映排序比较所需的全部信息。
			// 列表引用未变且签名相同 → 排序结果必然相同，直接返回缓存，
			// 避免 WebSocket 在线状态更新触发的重渲染反复执行全量 sort+slice。
			const list = this.allFriends || [];
			const onlineSig = list.map((f) => (this.isOnlineDot(f) ? '1' : '0')).join('');
			if (this._displayCache && this._displayCache.list === list && this._displayCache.sig === onlineSig) {
				return this._displayCache.value;
			}
			const sorted = [...list].sort((a, b) => {
				const ao = this.isOnlineDot(a);
				const bo = this.isOnlineDot(b);
				if (ao && !bo) return -1;
				if (!ao && bo) return 1;
				return 0;
			});
			const value = sorted.slice(0, 15);
			this._displayCache = { list, sig: onlineSig, value };
			return value;
		},
		// 列表末尾固定加一项「查看更多」，复用同一头像容器，仅内容为三点+文案（固定 id 避免小程序编译 key 报错）
		listWithMore() {
			return [...this.displayList, { isMore: true, id: 'friend-more' }];
		}
	},
	watch: {
		allFriends() {
			this.avatarErrorIds = [];
		}
	},
	methods: {
		isOnlineDot(item) {
			if (!item || item.isMore) return false;
			return item.isOnline === true || item.isOnline === 1 || item.isOnline === '1';
		},
		getFriendAvatar(item) {
			return imageUtil.getUserAvatar(item);
		},
		// 横向滑动时阻止父级 scroll-view 抢占触摸事件
		onTouchStart(e) {
			var touch = e.touches && e.touches[0];
			if (touch) {
				this._touchStartX = touch.clientX;
				this._touchStartY = touch.clientY;
			}
		},
		onTouchMove(e) {
			var touch = e.touches && e.touches[0];
			if (!touch) return;
			var dx = Math.abs(touch.clientX - this._touchStartX);
			var dy = Math.abs(touch.clientY - this._touchStartY);
			// 横向滑动幅度大于纵向时，阻止事件冒泡到父级 scroll-view
			if (dx > dy && dx > 10) {
				e.stopPropagation();
			}
		},
		goToUser(item) {
			console.log(item);
			uni.navigateTo({
				url: `/subpages/user/user?userId=${item.id}`,
			});
		},
		goToMore() {
			uni.switchTab({
				url: '/pages/friend/friend'
			});
		},
		onAvatarError(id) {
			if (id != null && !this.avatarErrorIds.includes(id)) {
				this.avatarErrorIds.push(id);
			}
		}
	},
};
</script>

<style scoped lang="scss">
.nav-bar {
	display: flex;
	justify-content: space-between;
	align-items: center;
	width: 100%;
	height: 80rpx;
}

.more-link {
	font-size: 26rpx;
	color: #19be6b;
	flex-shrink: 0;
}

.title-box {
	display: flex;
	align-items: center;
	font-size: 35rpx;
	gap: 10rpx;
}

.title-text {
	font-weight: 900;
	line-height: 1;
}

.list {
	white-space: nowrap;
	width: 100%;
	min-height: 80rpx;
	padding-bottom: 16rpx;

	.item {
		display: inline-flex;
		flex-direction: column;
		align-items: center;
		white-space: normal;
		vertical-align: top;
		text-align: center;
		width: 90rpx;
		flex-shrink: 0;

		.avatar {
			position: relative;
			width: 73rpx;
			height: 73rpx;
			min-height: 73rpx;
			max-height: 73rpx;
			flex-shrink: 0;
			border-radius: 50%;
			overflow: visible;
			background: transparent;
			box-sizing: border-box;
			display: flex;
			align-items: center;
			justify-content: center;

			image.avatar-img,
			.avatar-img {
				position: absolute;
				left: 0;
				top: 0;
				display: block;
				width: 73rpx;
				height: 73rpx;
				border-radius: 50%;
				overflow: hidden;
				object-fit: cover;
				background: #f0f0f0;
				vertical-align: top;
			}

			::v-deep .u-icon,
			.avatar-placeholder {
				display: block;
				line-height: 0;
			}

			.dot {
				position: absolute;
				right: -2rpx;
				bottom: -2rpx;
				width: 18rpx;
				height: 18rpx;
				border-radius: 50%;
				border: 3rpx solid #fff;
				z-index: 2;
				box-sizing: border-box;

				&.online {
					background-color: #49c167;
				}

				&.offline {
					background-color: #cccccc;
				}
			}
		}

		.name {
			width: 100%;
			margin-top: 8rpx;
			font-size: 22rpx;
			line-height: 1.4;
			text-align: center;
			overflow: hidden;
			text-overflow: ellipsis;
			white-space: nowrap;
		}
	}
}
</style>