<template>
	<div class="official-website">
		<div class="top">
			<div class="logo">
				<img src="https://yxcapp.cn/static/img/_slices/nav_logo.png@2x.png" alt="" class="logo-image" />
			</div>
			<div class="menu-bar">
				<img src="../../assets/菜单.png" alt="" />
			</div>
		</div>
		<div class="content-1">
			<div class="left">
				<div class="img">
					<img src="https://yxcapp.cn/static/img/_slices/phoneBg@2x.png" alt="" />
				</div>
			</div>
			<div class="right">
				<div class="text">
					<h1 class="big-text">云相册APP</h1>
					<div class="small-text">告别微商工具付费时代，云端存储，多端展示，简约而不简单</div>
				</div>
				<div class="download">
					<div class="button">
						<div class="ios">
							<img src="https://yxcapp.cn/static/img/_slices/icon_ios.png" class="phone-logo"
								style="width: 25px;height: 25px;">
								IOS
						</div>
						<div class="android">
							<img src="https://yxcapp.cn/static/img/_slices/icon_android.png" class="phone-logo" style="width: 25px;height: 25px;" alt="" />
							Android
						</div>
					</div>
					<div class="qr-code">二维码放置处</div>
				</div>
			</div>
		</div>
		<div class="content-2">
			<div class="left">
				<div class="big">团队素材 轻松转发</div>
				<div class="line"></div>
				<div class="small">代理/员工都能一键分享/批量分享/全自动分享</div>
			</div>
			<div class="right">
				<img src="https://yxcapp.cn/static/img/_slices/tuceng2@2x.png" alt="" />
			</div>
		</div>
		<div class="content-3">

		</div>
		<div class="content-4">

		</div>
	</div>
</template>
<script setup>
	
</script>
<style lang="scss" scoped>
	.official-website {
		.top {
			width: 100%;
			height: 80px;
			background-color: black;
			position: fixed;
			display: flex;
			justify-content: space-between;
			align-items: center;
		}

		.logo {
			width: 140px;
			height: 40px;
			margin: 10px 0 0 10px;

			.logo-image {
				width: 100%;
				height: 100%;
			}
		}

		.menu-bar {
			width: 40px;
			height: 40px;

			img {
				width: 100%;
				height: 100%;
			}
		}

		.content-1 {
			width: 100%;
			height: 830px;
			background: url("https://yxcapp.cn/static/img/_slices/home_banner.png.png") 100% 100%;
			background-color: rgba(38, 38, 38, 0.9);
			display: flex;
			justify-content: center;
			align-items: center;
			color: white;
			.left {
				.img {
					width: 472px;
				}
			}
			.right {
				.big-text {
					font-size: 58px;
				}

				.small-text {
					width: 435px;
					font-size: 20px;
					padding-top: 10px;
					letter-spacing: 6px;
				}

				.download {
					height: 380px;
					position: relative;
					.button {
						height: 140px;
						display: flex;
						flex-direction: column;
						justify-content: space-between;
						padding-top: 165px;
						.ios {
							width: 178px;
							height: 55px;
							line-height: 55px;
							font-size: 20px;
							text-align: center;
							border: 1px solid white;
							margin-bottom: 26px;
							position: relative;
							.phone-logo {
								position: absolute;
								bottom: 16px;
								left: 40px
							}
						}
						.android {
							width: 178px;
							height: 55px;
							line-height: 55px;
							font-size: 20px;
							text-align: center;
							border: 1px solid white;
							position: relative;
							.phone-logo {
								position: absolute;
								bottom: 16px;
								left: 24px
							}
						}
					}
					.qr-code {
						width: 140px;
						height: 140px;
						position: absolute;
						right: 0;
						background-color: #fff;
						color: black;
					}
				}
			}
		}
		.content-2 {
			width: 100%;
			height: 640px;
			background-color: #fff;
			display: flex;
			justify-content: center;
			align-items: center;
			border: 1px solid;
			.left {
				width: 520px;
				display: flex;
				flex-direction: column;
				align-items: center;
				.big {
					width: 335px;
					font-size: 44px;
					line-height: 65px;
					letter-spacing: 19px;
					white-space: wrap;
				}
				.line {
					width: 27px;
					border-bottom: 4px solid rgba(204, 204, 204, 1);
					margin: 40px 118px 60px 20px;
				}
				.small {
					width: 520px;
					font-size: 30px;
					text-align: center;
					letter-spacing: 12px;
					line-height: 60px;
					margin-right: 66px;
				}
			}
			.right {
				width: 540px;
				height: 533px;
				margin-top: 100px;
				img {
					width: 100%;
					height: 100%;
				}
			}
		}
	}
</style>