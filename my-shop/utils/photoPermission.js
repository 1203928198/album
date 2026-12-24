// 相册"部分访问权限"检测与引导（iOS 14+ 受限照片访问 / Android 13+ 已选择照片访问）
// 系统在这两种模式下，再次打开相册选择器时会对已授权过的照片打勾/变暗标记，
// 这是系统原生 UI，代码无法去除，只能引导用户切换为完全访问。

// #ifdef APP-PLUS
const IOS_AUTH_STATUS_MAP = {
	0: 'notDetermined',
	1: 'restricted',
	2: 'denied',
	3: 'authorized',
	4: 'limited'
};

function checkIOSPhotoPermission() {
	try {
		const PHPhotoLibrary = plus.ios.import('PHPhotoLibrary');
		let status;
		if (PHPhotoLibrary.authorizationStatusForAccessLevel) {
			// PHAccessLevelReadWrite = 2
			status = PHPhotoLibrary.authorizationStatusForAccessLevel(2);
		} else {
			status = PHPhotoLibrary.authorizationStatus();
		}
		plus.ios.deleteObject(PHPhotoLibrary);
		const key = IOS_AUTH_STATUS_MAP[status] || 'unknown';
		if (key === 'limited') return 'limited';
		if (key === 'authorized') return 'authorized';
		if (key === 'denied' || key === 'restricted') return 'denied';
		return 'unknown';
	} catch (e) {
		console.error('检测 iOS 相册权限失败:', e);
		return 'unknown';
	}
}

function checkAndroidPhotoPermission() {
	try {
		const Build = plus.android.importClass('android.os.Build');
		const apiLevel = Build.VERSION.SDK_INT;
		if (apiLevel < 23) {
			// Android 6 以下没有运行时权限。
			return 'authorized';
		}
		const mainActivity = plus.android.runtimeMainActivity();
		const PERMISSION_GRANTED = 0;
		if (apiLevel < 33) {
			return mainActivity.checkSelfPermission('android.permission.READ_EXTERNAL_STORAGE') === PERMISSION_GRANTED
				? 'authorized'
				: 'denied';
		}
		const imageGranted = mainActivity.checkSelfPermission('android.permission.READ_MEDIA_IMAGES') === PERMISSION_GRANTED;
		const videoGranted = mainActivity.checkSelfPermission('android.permission.READ_MEDIA_VIDEO') === PERMISSION_GRANTED;
		if (imageGranted && videoGranted) return 'authorized';
		const selectedGranted = mainActivity.checkSelfPermission('android.permission.READ_MEDIA_VISUAL_USER_SELECTED') === PERMISSION_GRANTED;
		return selectedGranted ? 'limited' : 'denied';
	} catch (e) {
		console.error('检测 Android 相册权限失败:', e);
		return 'unknown';
	}
}

function getAndroidPhotoPermissions(filter) {
	const Build = plus.android.importClass('android.os.Build');
	const apiLevel = Number(Build.VERSION.SDK_INT) || 0;
	if (apiLevel < 23) return [];
	if (apiLevel < 33) return ['android.permission.READ_EXTERNAL_STORAGE'];

	const permissions = [];
	if (filter !== 'video') permissions.push('android.permission.READ_MEDIA_IMAGES');
	if (filter !== 'image') permissions.push('android.permission.READ_MEDIA_VIDEO');
	return permissions;
}

function hasAndroidPermissions(permissions) {
	if (!permissions.length) return true;
	const mainActivity = plus.android.runtimeMainActivity();
	const PERMISSION_GRANTED = 0;
	return permissions.every(permission => mainActivity.checkSelfPermission(permission) === PERMISSION_GRANTED);
}

function requestAndroidPhotoPermissions(filter) {
	return new Promise((resolve) => {
		try {
			const permissions = getAndroidPhotoPermissions(filter);
			if (hasAndroidPermissions(permissions)) {
				resolve(true);
				return;
			}
			plus.android.requestPermissions(permissions, (result) => {
				const denied = (result && result.deniedPresent || []).concat(result && result.deniedAlways || []);
				resolve(denied.length === 0 && hasAndroidPermissions(permissions));
			}, () => resolve(false));
		} catch (e) {
			console.error('请求 Android 相册权限失败:', e);
			resolve(false);
		}
	});
}

function openIOSAppSettings() {
	const UIApplication = plus.ios.import('UIApplication');
	const application = UIApplication.sharedApplication();
	const NSURL = plus.ios.import('NSURL');
	const settingUrl = NSURL.URLWithString('app-settings:');
	application.openURL(settingUrl);
	plus.ios.deleteObject(settingUrl);
	plus.ios.deleteObject(NSURL);
	plus.ios.deleteObject(application);
}

function openAndroidAppSettings() {
	const Intent = plus.android.importClass('android.content.Intent');
	const Settings = plus.android.importClass('android.provider.Settings');
	const Uri = plus.android.importClass('android.net.Uri');
	const mainActivity = plus.android.runtimeMainActivity();
	const intent = new Intent();
	intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
	const uri = Uri.fromParts('package', mainActivity.getPackageName(), null);
	intent.setData(uri);
	mainActivity.startActivity(intent);
}
// #endif

const PROMPTED_KEY = '__limited_photo_access_prompted__';

/**
 * 检测相册访问权限状态
 * @returns {'authorized'|'limited'|'denied'|'unknown'|'unsupported'}
 */
export function checkPhotoPermission() {
	// #ifdef APP-PLUS
	if (typeof plus === 'undefined') return 'unsupported';
	const platform = uni.getSystemInfoSync().platform;
	return platform === 'ios' ? checkIOSPhotoPermission() : checkAndroidPhotoPermission();
	// #endif
	// #ifndef APP-PLUS
	return 'unsupported';
	// #endif
}

/** 跳转到本 App 的系统设置详情页 */
export function openAppPermissionSettings() {
	// #ifdef APP-PLUS
	const platform = uni.getSystemInfoSync().platform;
	if (platform === 'ios') {
		openIOSAppSettings();
	} else {
		openAndroidAppSettings();
	}
	// #endif
}

/**
 * 在打开 App 原生相册前确认具有读取权限。
 * Android 的 plus.gallery.pick 不会自行弹出权限申请，因此需要显式请求；
 * iOS 则交给 picker 触发系统授权框（permissionAlert: true）。
 */
export async function ensurePhotoPickerPermission(filter = 'none') {
	// #ifdef APP-PLUS
	if (typeof plus === 'undefined') return false;
	const platform = uni.getSystemInfoSync().platform;
	if (platform !== 'ios') {
		return requestAndroidPhotoPermissions(filter);
	}
	try {
		const galleryPermission = plus.navigator && plus.navigator.PermissionNames
			? plus.navigator.PermissionNames.GALLERY
			: 'GALLERY';
		return plus.navigator.checkPermission(galleryPermission) !== 'denied';
	} catch (e) {
		// 无法读取状态时仍尝试打开 picker，由系统请求权限。
		return true;
	}
	// #endif
	// #ifndef APP-PLUS
	return false;
	// #endif
}

/**
 * 当检测到相册为"部分访问"权限时，引导用户切换为完全访问（每次安装只提示一次）。
 * 非阻塞：无论用户是否前往设置，都不影响继续选择图片。
 */
export function guardLimitedPhotoAccess() {
	// #ifdef APP-PLUS
	const status = checkPhotoPermission();
	if (status !== 'limited') return;
	if (uni.getStorageSync(PROMPTED_KEY)) return;
	uni.setStorageSync(PROMPTED_KEY, true);
	uni.showModal({
		title: '相册访问受限',
		content: '你当前只授权了部分照片，相册里已授权过的照片会被系统标记变暗。前往设置可改为允许访问所有照片。',
		confirmText: '前往设置',
		cancelText: '继续使用',
		success: (res) => {
			if (res.confirm) {
				openAppPermissionSettings();
			}
		}
	});
	// #endif
}
