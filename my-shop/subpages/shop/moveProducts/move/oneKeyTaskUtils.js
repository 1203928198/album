function normalizeSourceList(sourceList = []) {
  return Array.isArray(sourceList) ? sourceList : [sourceList]
}

function toBool(value) {
  if (value === true || value === 1 || value === '1') return true
  if (value === false || value === 0 || value === '0') return false
  const text = String(value || '').trim().toLowerCase()
  if (!text) return false
  return ['true', 'yes', 'y', 'on'].includes(text)
}

function getNumericFieldEntry(sourceList = [], keys = []) {
  const sources = normalizeSourceList(sourceList)
  for (let i = 0; i < sources.length; i++) {
    const source = sources[i]
    if (!source || typeof source !== 'object') continue
    for (let j = 0; j < keys.length; j++) {
      const key = keys[j]
      if (!Object.prototype.hasOwnProperty.call(source, key)) continue
      const value = Number(source[key])
      if (Number.isFinite(value) && value >= 0) {
        return {
          found: true,
          value
        }
      }
    }
  }
  return {
    found: false,
    value: 0
  }
}

function getNumericFieldValue(sourceList = [], keys = []) {
  return getNumericFieldEntry(sourceList, keys).value
}

function getTextFieldValue(sourceList = [], keys = []) {
  const sources = normalizeSourceList(sourceList)
  for (let i = 0; i < sources.length; i++) {
    const source = sources[i]
    if (!source || typeof source !== 'object') continue
    for (let j = 0; j < keys.length; j++) {
      const key = keys[j]
      const value = source[key]
      if (value === undefined || value === null || typeof value === 'object') continue
      const text = String(value).trim()
      if (text) return text
    }
  }
  return ''
}

function normalizeOneKeyTaskStatus(value = '') {
  const text = String(value || '').trim()
  if (!text) return ''
  const normalized = text.toLowerCase().replace(/\s+/g, '')
  if (normalized === 'waiting' || normalized === 'pending' || normalized === 'queued' || normalized === 'queue' || normalized === 'queueing' || /排队|等待/.test(text)) return 'waiting'
  if (normalized === 'running' || normalized === 'processing' || normalized === 'executing' || normalized === 'inprogress' || normalized === 'doing' || normalized === 'working' || /执行中|处理中|进行中|同步中|搬运中/.test(text)) return 'running'
  if (normalized === 'canceling' || normalized === 'cancelling' || normalized === 'cancelpending' || normalized === 'stopping' || /取消中|取消请求|停止中/.test(text)) return 'canceling'
  if (normalized === 'finished' || normalized === 'success' || normalized === 'succeeded' || normalized === 'done' || normalized === 'completed' || normalized === 'complete' || /已完成|完成|成功/.test(text)) return 'finished'
  if (normalized === 'canceled' || normalized === 'cancelled' || normalized === 'aborted' || normalized === 'stopped' || /已取消|取消完成|已停止/.test(text)) return 'canceled'
  return normalized
}

function isCanonicalOneKeyStatus(status = '') {
  return ['waiting', 'running', 'canceling', 'finished', 'canceled', 'failed'].includes(normalizeOneKeyTaskStatus(status))
}

function getOneKeyTaskStatusLabel(status = '') {
  switch (normalizeOneKeyTaskStatus(status)) {
    case 'waiting':
      return '排队中'
    case 'running':
      return '执行中'
    case 'canceling':
      return '取消中'
    case 'finished':
      return '已完成'
    case 'canceled':
      return '已取消'
    case 'failed':
      return '任务执行失败'
    default:
      return ''
  }
}

function getOneKeyDisplayStatus(taskInfo = {}) {
  const source = taskInfo && typeof taskInfo === 'object' ? taskInfo : {}
  if (source.displayStatus) {
    const displayStatus = normalizeOneKeyTaskStatus(source.displayStatus)
    if (displayStatus) return displayStatus
  }
  const taskStatus = normalizeOneKeyTaskStatus(source.taskStatus || source.task_status)
  const queueStatus = normalizeOneKeyTaskStatus(source.queueStatus || source.queue_status)
  const cancelStatus = String(source.cancelStatus || source.cancel_status || '').trim()
  const isExecuting = toBool(source.isExecuting || source.is_executing)
  const isMoving = toBool(source.isMoving || source.is_moving)
  if (cancelStatus === 'pending') return 'canceling'
  if (queueStatus) return queueStatus
  if (taskStatus) return taskStatus
  if (isExecuting) return 'running'
  if (isMoving) return 'waiting'
  return ''
}

function extractOneKeyTaskProgressInfo(taskData = {}) {
  const source = taskData && typeof taskData === 'object' ? taskData : {}
  const sources = [source]
  if (source.data && typeof source.data === 'object') sources.push(source.data)
  if (source.progress && typeof source.progress === 'object' && !Array.isArray(source.progress)) sources.push(source.progress)
  const text = getTextFieldValue(sources, ['progressText', 'progress_text', 'progressDesc', 'progress_desc', 'progressMessage', 'progress_message', 'text', 'progress'])
  if (!text) {
    const messageText = getTextFieldValue(sources, ['message', 'msg'])
    if (/\d+\s*\/\s*\d+/.test(messageText)) {
      return extractOneKeyTaskProgressInfo({
        ...source,
        progressText: messageText
      })
    }
  }
  const currentEntry = getNumericFieldEntry(sources, ['current', 'done', 'successCount', 'success_count', 'completedCount', 'completed_count', 'completeCount', 'complete_count', 'finishedCount', 'finished_count', 'movedCount', 'moved_count', 'processedCount', 'processed_count', 'progressCurrent', 'progress_current'])
  const totalEntry = getNumericFieldEntry(sources, ['total', 'totalCount', 'total_count', 'count', 'taskCount', 'task_count', 'taskTotal', 'task_total', 'moveProductCount', 'move_product_count', 'allCount', 'all_count', 'expectedCount', 'expected_count', 'progressTotal', 'progress_total'])
  let current = currentEntry.value
  let total = totalEntry.value
  const structuredMatch = text.match(/(\d+)\s*\/\s*(\d+)/)
  if (structuredMatch) {
    if (!currentEntry.found) current = Number(structuredMatch[1] || 0)
    if (!totalEntry.found) total = Number(structuredMatch[2] || 0)
  }
  if (!Number.isFinite(current) || current < 0) current = 0
  if (!Number.isFinite(total) || total < 0) total = 0
  const hasTotal = total > 0
  const percent = hasTotal ? Math.max(0, Math.min(100, Math.round((current / total) * 100))) : 0
  const displayText = hasTotal ? `${current}/${total}` : (text || (current > 0 ? String(current) : ''))
  return {
    text: displayText,
    current,
    total,
    percent,
    hasTotal
  }
}

function getOneKeyTaskStateInfo(taskData = {}) {
  const source = taskData && typeof taskData === 'object' ? taskData : {}
  const sources = [source]
  if (source.data && typeof source.data === 'object') sources.push(source.data)
  const rawDisplayStatus = getTextFieldValue(sources, ['displayStatus', 'display_status'])
  const rawTaskStatus = getTextFieldValue(sources, ['taskStatus', 'task_status', 'status', 'state', 'task_state', 'taskState'])
  const rawQueueStatus = getTextFieldValue(sources, ['queue_status', 'queueStatus', 'status', 'state'])
  const cancelStatus = String(source.cancelStatus || source.cancel_status || 'none').trim() || 'none'
  const explicitIsExecuting = toBool(source.isExecuting || source.is_executing)
  const explicitIsMoving = toBool(source.isMoving || source.is_moving)
  const normalizedDisplayStatus = normalizeOneKeyTaskStatus(rawDisplayStatus)
  const normalizedTaskStatus = normalizeOneKeyTaskStatus(rawTaskStatus)
  const normalizedQueueStatus = normalizeOneKeyTaskStatus(rawQueueStatus)
  const taskStatus = isCanonicalOneKeyStatus(normalizedTaskStatus) ? normalizedTaskStatus : String(rawTaskStatus || '').trim()
  const queueStatus = isCanonicalOneKeyStatus(normalizedQueueStatus) ? normalizedQueueStatus : ''
  const fallbackStatus = explicitIsExecuting ? 'running' : (explicitIsMoving ? 'waiting' : '')
  const displayStatus = cancelStatus === 'pending'
    ? 'canceling'
    : ((isCanonicalOneKeyStatus(normalizedDisplayStatus) ? normalizedDisplayStatus : '') || queueStatus || taskStatus || fallbackStatus)
  const canStartMove = source.canStartMove !== undefined
    ? toBool(source.canStartMove)
    : (source.can_start_move !== undefined ? toBool(source.can_start_move) : !['waiting', 'running', 'canceling'].includes(displayStatus))
  const moveButtonDisabled = source.moveButtonDisabled !== undefined
    ? toBool(source.moveButtonDisabled)
    : (source.move_button_disabled !== undefined ? toBool(source.move_button_disabled) : !canStartMove)
  const isExecuting = explicitIsExecuting || displayStatus === 'running'
  const isMoving = explicitIsMoving || ['waiting', 'running', 'canceling'].includes(displayStatus)
  const taskId = source.taskId || source.task_id || ''
  const queuePosition = Number(source.queue_position || source.queuePosition || 0)
  const peopleAhead = Number(source.people_ahead || source.peopleAhead || 0)
  const estimatedWaitSeconds = Number(source.estimated_wait_seconds || source.estimatedWaitSeconds || 0)
  const cooldownSeconds = Number(source.cooldownSeconds || source.cooldown_seconds || 0)
  const progressInfo = extractOneKeyTaskProgressInfo(source)
  const progress = progressInfo.text || getTextFieldValue(sources, ['progress', 'progressText', 'progress_text'])
  const finishedCountEntry = getNumericFieldEntry(sources, ['finishedCount', 'finished_count', 'doneCount', 'done_count', 'current', 'processedCount', 'processed_count', 'successCount', 'success_count', 'completedCount', 'completed_count', 'completeCount', 'complete_count'])
  const moveProductCountEntry = getNumericFieldEntry(sources, ['moveProductCount', 'move_product_count', 'taskTotal', 'task_total', 'total', 'totalCount', 'total_count'])
  const finishedCount = finishedCountEntry.found ? finishedCountEntry.value : progressInfo.current
  const moveProductCount = moveProductCountEntry.found ? moveProductCountEntry.value : progressInfo.total
  const hasProgress = progressInfo.hasTotal ? progressInfo.current < progressInfo.total : !!(progress || progressInfo.current)
  const hasQueueMeta = queuePosition > 0 || peopleAhead > 0 || estimatedWaitSeconds > 0
  const isCanceling = displayStatus === 'canceling' || cancelStatus === 'pending'
  const isWaiting = displayStatus === 'waiting'
  const isRunning = displayStatus === 'running'
  const isTerminal = ['finished', 'canceled', 'failed'].includes(displayStatus)
  const hasTask = !isTerminal && (!!taskId || hasQueueMeta || hasProgress || isWaiting || isRunning || isCanceling || explicitIsExecuting || explicitIsMoving)
  return {
    taskId,
    taskStatus,
    queueStatus,
    displayStatus,
    cancelStatus,
    cancelAccepted: !!source.cancelAccepted,
    cooldownSeconds,
    progress,
    queuePosition,
    peopleAhead,
    estimatedWaitSeconds,
    isExecuting,
    isMoving,
    canStartMove,
    moveButtonDisabled,
    finishedCount,
    moveProductCount,
    message: String(source.message || source.msg || '').trim(),
    hasTask,
    isTerminal,
    isCanceling,
    isWaiting,
    isRunning,
    progressCurrent: progressInfo.current,
    progressTotal: progressInfo.total,
    progressPercent: progressInfo.percent,
    progressText: progressInfo.text
  }
}

function extractTaskLimitInfo(payload = {}, message = '') {
  const sources = []
  if (payload && typeof payload === 'object') {
    sources.push(payload)
    if (payload.data && typeof payload.data === 'object') sources.push(payload.data)
  }
  const maxParallelTasks = getNumericFieldValue(sources, ['maxParallelTasks', 'max_parallel_tasks', 'maxTaskCount', 'max_task_count', 'taskLimit', 'task_limit'])
  const currentRunningTasks = getNumericFieldValue(sources, ['runningTaskCount', 'running_task_count', 'activeTaskCount', 'active_task_count', 'currentRunningTasks', 'current_running_tasks', 'parallelTaskCount', 'parallel_task_count'])
  const limitFlag = sources.some(source => !!(source.taskLimitReached || source.task_limit_reached || source.limitReached || source.limit_reached || source.queueFull || source.queue_full))
  const text = String(message || '').trim() || sources.map(source => source && (source.message || source.msg) || '').find(Boolean) || ''
  const messageLimitReached = /(最大任务|任务上限|并发上限|已达上限|队列已满|排队已满|系统繁忙)/.test(text)
  const countLimitReached = maxParallelTasks > 0 && currentRunningTasks >= maxParallelTasks
  return {
    limitReached: limitFlag || messageLimitReached || countLimitReached,
    message: text,
    maxParallelTasks,
    currentRunningTasks
  }
}

export {
  getNumericFieldEntry,
  getNumericFieldValue,
  getOneKeyDisplayStatus,
  getOneKeyTaskStateInfo,
  getOneKeyTaskStatusLabel,
  getTextFieldValue,
  extractOneKeyTaskProgressInfo,
  extractTaskLimitInfo,
  isCanonicalOneKeyStatus,
  normalizeOneKeyTaskStatus
}
