// utils/tradeBeep.js
// 需求 50.1-10「交易喇叭通知:交易了响一下」
// 后端经业务 WebSocket 推送交易喇叭帧(发给卖家本人, 收到即视为发给当前登录用户):
//   { destination:'/queue/trade-beep', payload:{ type:'TRADE_BEEP', subType:'product_sold', sellerId, orderNo, productName?, amount?, ts } }
//   payload 可能是对象或 JSON 字符串(需 JSON.parse 容错)。
// 向前兼容旧契约的顶层直推 { type:'TRADE_BEEP', ... }。
// 前台/在线场景播放一声提示音即可, 不弹窗/不横幅; 离线/系统推送场景不在此处理。
// 音频单例: 首次收到事件时按需创建 InnerAudioContext 并复用, 避免每次进小程序重复创建。
const TRADE_BEEP_DESTINATION = '/queue/trade-beep'
const TRADE_BEEP_SOUND_SRC = '/static/sounds/trade-beep.wav'

/**
 * websocket 全局消息分发入口调用(不影响其它消息)。
 * 命中条件(任一): destination === '/queue/trade-beep' 或 payload.type === 'TRADE_BEEP' 或顶层 type === 'TRADE_BEEP'。
 * @param {*} message 已解析的 WebSocket JSON 消息(帧)
 */
export function handleTradeBeepMessage(message) {
    const beep = resolveTradeBeep(message)
    if (!beep) {
        return
    }
    console.log('[tradeBeep] 收到交易喇叭通知(TRADE_BEEP):', beep)

    // 需求仅覆盖小程序 / App(前台在线)场景; H5 不做提示
    // #ifdef MP-WEIXIN || APP-PLUS
    playBeep()
    vibrateShort()
    // #endif
}

/**
 * 从消息帧中解析出交易喇叭事件; 非交易喇叭消息返回 null。
 * payload 可能为对象或 JSON 字符串, 解析失败按无事件处理。
 */
function resolveTradeBeep(message) {
    if (!message || typeof message !== 'object') {
        return null
    }
    // 兼容旧契约: 顶层直推 { type:'TRADE_BEEP', ... }
    if (message.type === 'TRADE_BEEP') {
        return message
    }
    // 新契约: 专用 destination 帧, 命中即视为交易喇叭事件
    if (message.destination === TRADE_BEEP_DESTINATION) {
        const payload = parseTradeBeepPayload(message.payload)
        return payload || message
    }
    // 容错: payload 直接携带 type:'TRADE_BEEP'
    const payload = parseTradeBeepPayload(message.payload)
    if (payload && payload.type === 'TRADE_BEEP') {
        return payload
    }
    return null
}

// payload 可能是对象或 JSON 字符串, JSON.parse 失败返回 null
function parseTradeBeepPayload(payload) {
    if (payload === null || payload === undefined) {
        return null
    }
    if (typeof payload === 'string') {
        try {
            return JSON.parse(payload)
        } catch (e) {
            return null
        }
    }
    return typeof payload === 'object' ? payload : null
}

// #ifdef MP-WEIXIN || APP-PLUS
let beepAudio = null

// 单例 InnerAudioContext: 需要时创建并复用; 播放失败时释放, 下次事件按需重建
function getBeepAudio() {
    if (!beepAudio) {
        try {
            const audio = uni.createInnerAudioContext()
            if (!audio) return null
            audio.src = TRADE_BEEP_SOUND_SRC
            // 静默失败: 释放失败实例
            audio.onError(() => {
                try {
                    if (beepAudio) {
                        beepAudio.destroy()
                    }
                } catch (e) {}
                beepAudio = null
            })
            beepAudio = audio
        } catch (e) {
            beepAudio = null
            console.warn('[tradeBeep] 创建提示音失败:', e)
            return null
        }
    }
    return beepAudio
}

function playBeep() {
    try {
        const audio = getBeepAudio()
        if (!audio) return
        // 连续交易事件可能叠加: 每次 play 前先 stop
        audio.stop()
        audio.play()
    } catch (e) {
        // 失败静默, 不打扰业务
        console.warn('[tradeBeep] 播放提示音失败:', e)
    }
}

// 可选: 播放提示音同时轻微振动(失败忽略)
function vibrateShort() {
    try {
        uni.vibrateShort({
            fail: () => {}
        })
    } catch (e) {}
}
// #endif
