// Shared UI rules for existing product fields and schedule APIs.
export const DOWN_SCHEDULE_OPTIONS = [
  { label: '不设置', value: 'none' },
  { label: '3天后', value: '3' },
  { label: '7天后', value: '7' },
  { label: '30天后', value: '30' },
  { label: '自定义', value: 'custom' }
];

export function normalizeProductVisibility(value) {
  const text = String(value == null ? '' : value).trim();
  if (['2', 'selected', '指定用户', '指定用户可见'].includes(text)) return '2';
  return ['1', 'private', '仅自己可见', '私密'].includes(text) ? '1' : '0';
}

export function formatScheduleTime(date) {
  const pad = n => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

export function resolveDownSchedule(option, customTime, now = new Date()) {
  if (!option || option === 'none') return null;
  let target;
  if (option === 'custom') {
    const match = /^(\d{4})-(\d{2})-(\d{2}) (\d{2}):(\d{2})(?::(\d{2}))?$/.exec(String(customTime || ''));
    if (!match) throw new Error('请选择完整的下架日期和时间');
    const [year, month, day, hour, minute, second] = match.slice(1).map(v => Number(v || 0));
    target = new Date(year, month - 1, day, hour, minute, second);
    if (target.getFullYear() !== year || target.getMonth() !== month - 1 || target.getDate() !== day || target.getHours() !== hour || target.getMinutes() !== minute || target.getSeconds() !== second) throw new Error('下架日期或时间无效');
  } else if (['3', '7', '30'].includes(String(option))) {
    target = new Date(now.getTime());
    target.setDate(target.getDate() + Number(option));
  } else {
    throw new Error('请选择有效的下架时间');
  }
  if (!Number.isFinite(target.getTime()) || target.getTime() <= now.getTime()) throw new Error('下架时间必须晚于当前时间');
  if (target.getTime() - now.getTime() > 730 * 86400000) throw new Error('下架时间不能超过两年');
  return formatScheduleTime(target);
}

export function moveCategory(items, from, to) {
  const result = items.slice();
  if (from < 0 || to < 0 || from >= result.length || to >= result.length) return result;
  result.splice(to, 0, result.splice(from, 1)[0]);
  return result;
}

export function buildTransferOptions(value = {}, now = new Date()) {
  const codeStrategy = value.codeStrategy || 'copy';
  if (!['copy','none','generate'].includes(codeStrategy)) throw new Error('货号策略无效');
  return {
    codeStrategy,
    viewerStrategy: normalizeProductVisibility(value.visibility) === '1' ? '仅自己可见' : '所有人可见',
    unpublishAt: resolveDownSchedule(value.scheduleOption || 'none', value.customTime, now)
  };
}

export function resolvePublicSchedule(enabled, time) {
  if (!enabled) return null;
  try { return resolveDownSchedule('custom', time); }
  catch (error) { throw new Error(String(error.message).replace(/下架/g, '公开')); }
}
