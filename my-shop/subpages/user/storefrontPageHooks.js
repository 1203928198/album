// uni-app 的页面钩子不会自动下发给子组件；包含 mixin 合并后的钩子一并转交。
export function forwardShopPageHook(shop, name, value) {
  if (!shop) return;
  // 小程序对子组件也会自动调用 onReady；业务初始化只由页面转交一次。
  const hooks = name === 'onReady' ? shop.$options.onShopPageReady : shop.$options[name];
  let result;
  (Array.isArray(hooks) ? hooks : [hooks]).forEach(hook => {
    if (typeof hook === 'function') {
      const current = hook.call(shop, value);
      if (current !== undefined) result = current;
    }
  });
  return result;
}
