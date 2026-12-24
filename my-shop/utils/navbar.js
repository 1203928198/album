const { statusBarHeight, windowWidth } = uni.getSystemInfoSync();

let hasCapsule = false;

// #ifdef MP-WEIXIN
const capsuleInfo = uni.getMenuButtonBoundingClientRect();
hasCapsule = true;
// #endif

let navbarPaddingX = 7;
let navbarPaddingY = 4;
let capsuleWidth = 0;
let capsuleHeight = 32;

// #ifdef MP-WEIXIN
navbarPaddingX = windowWidth - capsuleInfo.right;
navbarPaddingY = capsuleInfo.top - statusBarHeight;
capsuleWidth = capsuleInfo.width;
capsuleHeight = capsuleInfo.height;

// #endif

// navbar默认高度(不包括状态栏)
// const navbarNavbarHeight = capsuleHeight + (capsuleInfo.top - statusBarHeight) * 2
const navbarNavbarHeight = capsuleHeight + navbarPaddingY * 2;

// navbar默认高度(包括状态栏)
const navbarHeight = navbarNavbarHeight + statusBarHeight;

const navbarCenterWidth = windowWidth - (capsuleWidth + navbarPaddingX) * 2;

export {
  capsuleWidth,
  capsuleHeight,
  navbarHeight,
  navbarPaddingY,
  navbarPaddingX,
  statusBarHeight,
  navbarNavbarHeight,
  navbarCenterWidth,
  hasCapsule,
};
