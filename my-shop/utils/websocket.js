// websocket.js
import { handleTradeBeepMessage } from './tradeBeep'

let websocketService = null;

// 创建WebSocket服务
const createWebSocketService = () => {
    if (websocketService) {
        return websocketService;
    }

    const service = {
        socketTask: null,
        activeSocketTask: null,
        isConnected: false,
        reconnectTimer: null,
        authRetryTimer: null,
        heartbeatTimer: null, // 新增：心跳定时器
        messageHandlers: new Map(),
        reconnectCount: 0,
        maxReconnectAttempts: 10,
        reconnectInterval: 3000,
        heartbeatInterval: 20000, // 20秒发送一次心跳（小于后端的30秒检测）
        connectCallbacks: new Set(),
        disconnectCallbacks: new Set(),
        manualClose: false,
        url: null, // 新增：存储连接URL

        isMoveSocketUrl(url) {
            return /\/ws\/move(?:\?|$)/.test(String(url || ''));
        },

        connect(url) {
            if (this.authRetryTimer) {
                clearTimeout(this.authRetryTimer);
                this.authRetryTimer = null;
            }
            if (this.isConnected) {
                console.log('WebSocket已经连接');
                this.notifyConnectCallbacks();
                return;
            }

            try {
                this.url = url; // 保存URL用于重连
                this.manualClose = false;
                const token = uni.getStorageSync('token') || '';
                const isMoveSocket = this.isMoveSocketUrl(url);
                
                // 搬家进度通道只依赖 sessionId，不要求 Authorization。
                // 其他业务 WebSocket 仍然保持原有 token 校验逻辑。
                if (!isMoveSocket && !token) {
                    // 启动/游客阶段尚未登录，不发起连接；等待登录后再尝试。
                    // 记录定时器，让主动断开（退出账号）能取消这次等待。
                    uni.$emit('websocket:token_missing');
                    // 延迟重连，等待用户登录
                    this.authRetryTimer = setTimeout(() => {
                        this.authRetryTimer = null;
                        if (!this.manualClose && this.url === url && uni.getStorageSync('token')) {
                            this.connect(url);
                        }
                    }, 5000);
                    return;
                }

                const connectOptions = {
                    url: url,
                    fail: (err) => {
                        console.error('WebSocket连接失败:', err);
                        // 如果是401错误，不重连
                        if (err.errMsg && err.errMsg.includes('401')) {
                            console.log('WebSocket认证失败，停止重连');
                            uni.$emit('websocket:auth_failed');
                            return;
                        }
                        this.handleReconnect(url);
                    }
                };

                if (!isMoveSocket) {
                    connectOptions.header = {
                        Authorization: token.startsWith('Bearer ') ? token : `Bearer ${token}`
                    };
                }

                console.log('正在连接WebSocket:', url);
                this.socketTask = uni.connectSocket(connectOptions);
                this.activeSocketTask = this.socketTask;

                this.bindSocketEvents();
            } catch (error) {
                console.error('WebSocket连接异常:', error);
                this.handleReconnect(url);
            }
        },

        bindSocketEvents() {
            if (!this.socketTask) return;
            const currentSocketTask = this.socketTask;

            // uni-app的正确事件监听方式
            currentSocketTask.onOpen((res) => {
                if (this.activeSocketTask !== currentSocketTask) {
                    return;
                }
                console.log('WebSocket连接成功');
                this.isConnected = true;
                this.reconnectCount = 0;
                this.startHeartbeat(); // 启动心跳
                this.notifyConnectCallbacks();
                
                // 延迟发送连接成功消息，确保SocketTask完全准备好
                setTimeout(() => {
                    this.sendMessage('system', { type: 'connected' });
                }, 1000);
            });

            currentSocketTask.onMessage((res) => {
                if (this.activeSocketTask !== currentSocketTask) {
                    return;
                }
                this.handleIncomingMessage(res.data);
            });

            currentSocketTask.onClose((res) => {
                const isStaleSocket = this.activeSocketTask !== currentSocketTask;
                if (isStaleSocket) {
                    return;
                }
                console.log('WebSocket连接关闭', res);
                this.isConnected = false;
                this.stopHeartbeat(); // 停止心跳
                this.notifyDisconnectCallbacks();
                this.activeSocketTask = null;
                
                // 只有非正常关闭才重连
                if (!this.manualClose && res.code !== 1000) { // 1000是正常关闭
                    this.handleReconnect(this.url);
                }
                this.manualClose = false;
            });

            currentSocketTask.onError((res) => {
                const isStaleSocket = this.activeSocketTask !== currentSocketTask;
                if (isStaleSocket) {
                    return;
                }
                console.error('WebSocket连接错误:', res);
                this.isConnected = false;
                this.stopHeartbeat(); // 停止心跳
                this.notifyDisconnectCallbacks();
                this.activeSocketTask = null;
                if (!this.manualClose) {
                    this.handleReconnect(this.url);
                }
                this.manualClose = false;
            });
        },

        // 新增：心跳机制
        startHeartbeat() {
            this.stopHeartbeat(); // 先停止现有的
            this.heartbeatTimer = setInterval(() => {
                if (this.isConnected && this.socketTask) {
                    this.sendMessage('heartbeat', 'ping');
                    console.debug('发送心跳ping');
                }
            }, this.heartbeatInterval);
        },

        stopHeartbeat() {
            if (this.heartbeatTimer) {
                clearInterval(this.heartbeatTimer);
                this.heartbeatTimer = null;
            }
        },

        handleIncomingMessage(data) {
            try {
                // 处理心跳响应
                if (data === 'pong') {
                    console.debug('收到心跳响应pong');
                    uni.$emit('websocket:heartbeat');
                    return;
                }

                // 处理token过期
                if (typeof data === 'string' && data.includes('token_expired')) {
                    console.warn('WebSocket token已过期');
                    uni.$emit('websocket:token_expired');
                    this.disconnect();
                    return;
                }

                const message = typeof data === 'string' ? JSON.parse(data) : data;

                // 处理系统消息
                if (message.type === 'error' && message.code === 'token_invalid') {
                    console.warn('WebSocket token无效');
                    uni.$emit('websocket:token_invalid');
                    this.disconnect();
                    return;
                }

                if (message.destination && this.messageHandlers.has(message.destination)) {
                    const handlers = this.messageHandlers.get(message.destination);
                    handlers.forEach(handler => handler(message));
                }

                // 需求 50.1-10「交易喇叭通知」: 收到 TRADE_BEEP 推送即播放一声提示音(前台/在线场景)。
                // 放在全局 JSON 消息分发处, 无论用户停留在哪个页面都会响应; 仅响一声, 不影响其它消息。
                handleTradeBeepMessage(message);

                // 触发全局监听
                uni.$emit('websocket:message', message);
            } catch (e) {
                console.error('消息解析错误:', e, data);
            }
        },

        handleReconnect(url) {
            if (!url) {
                console.log('重连中止: 无有效URL');
                return;
            }

            if (this.reconnectTimer) {
                clearTimeout(this.reconnectTimer);
            }

            if (this.reconnectCount < this.maxReconnectAttempts) {
                this.reconnectTimer = setTimeout(() => {
                    this.reconnectCount++;
                    console.log(`尝试第${this.reconnectCount}次重连...`);
                    uni.$emit('websocket:reconnecting', this.reconnectCount);
                    this.connect(url);
                }, this.reconnectInterval * Math.pow(1.5, this.reconnectCount)); // 指数退避
            } else {
                console.log('重连次数已达上限，停止重连');
                uni.$emit('websocket:reconnect_failed');
            }
        },

        disconnect() {
            console.log('主动断开WebSocket连接');
            this.stopHeartbeat();
            this.manualClose = true;

            if (this.authRetryTimer) {
                clearTimeout(this.authRetryTimer);
                this.authRetryTimer = null;
            }
            
            if (this.reconnectTimer) {
                clearTimeout(this.reconnectTimer);
                this.reconnectTimer = null;
            }

            if (this.socketTask) {
                const currentSocketTask = this.socketTask;
                // 发送断开消息
                this.sendMessage('system', { type: 'disconnecting' });
                
                // uni-app的正确关闭方式
                currentSocketTask.close({
                    success: () => {
                        console.log('WebSocket已关闭');
                    },
                    fail: (err) => {
                        console.error('关闭WebSocket失败:', err);
                    }
                });
                this.activeSocketTask = null;
                this.socketTask = null;
            }

            this.isConnected = false;
            this.reconnectCount = 0;
            console.log('WebSocket已主动断开');
        },

        sendMessage(destination, payload) {
            if (!this.isConnected || !this.socketTask) {
                console.error('WebSocket未连接，无法发送消息');
                return false;
            }

            // 检查SocketTask的readyState
            if (this.socketTask.readyState !== 1) { // 1 = OPEN
                console.error('WebSocket连接状态异常，readyState:', this.socketTask.readyState);
                // 尝试重连
                this.handleReconnect(this.url);
                return false;
            }

            try {
                const message = {
                    destination: destination,
                    payload: payload,
                    timestamp: Date.now()
                };

                this.socketTask.send({
                    data: JSON.stringify(message),
                    success: () => {
                        console.log('消息发送成功:', destination);
                    },
                    fail: (err) => {
                        console.error('消息发送失败:', err);
                        // 发送失败时尝试重连
                        if (!this.isConnected) {
                            this.handleReconnect(this.url);
                        }
                    }
                });
                return true;
            } catch (error) {
                console.error('发送消息异常:', error);
                return false;
            }
        },

        // 新增：重新认证方法
        reauthenticate(newToken) {
            if (!this.isConnected) {
                console.log('重新认证: WebSocket未连接');
                return false;
            }
            
            try {
                const message = {
                    type: 'reauth',
                    token: newToken,
                    timestamp: Date.now()
                };
                
                return this.sendMessage('auth', message);
            } catch (error) {
                console.error('重新认证失败:', error);
                return false;
            }
        },

        subscribe(destination, handler) {
            if (!this.messageHandlers.has(destination)) {
                this.messageHandlers.set(destination, new Set());
            }
            this.messageHandlers.get(destination).add(handler);
            
            // 返回取消订阅的函数
            return () => this.unsubscribe(destination, handler);
        },

        unsubscribe(destination, handler) {
            if (this.messageHandlers.has(destination)) {
                const handlers = this.messageHandlers.get(destination);
                handlers.delete(handler);
                if (handlers.size === 0) {
                    this.messageHandlers.delete(destination);
                }
            }
        },

        onConnect(callback) {
            this.connectCallbacks.add(callback);
            // 如果已经连接，立即执行回调
            if (this.isConnected) {
                callback();
            }
            return () => this.connectCallbacks.delete(callback);
        },

        onDisconnect(callback) {
            this.disconnectCallbacks.add(callback);
            return () => this.disconnectCallbacks.delete(callback);
        },

        notifyConnectCallbacks() {
            this.connectCallbacks.forEach(callback => {
                try {
                    callback();
                } catch (e) {
                    console.error('连接回调执行错误:', e);
                }
            });
            uni.$emit('websocket:connected');
        },

        notifyDisconnectCallbacks() {
            this.disconnectCallbacks.forEach(callback => {
                try {
                    callback();
                } catch (e) {
                    console.error('断开连接回调执行错误:', e);
                }
            });
            uni.$emit('websocket:disconnected');
        },

        getIsConnected() {
            return this.isConnected;
        },
        
        // 获取连接状态信息
        getConnectionInfo() {
            return {
                isConnected: this.isConnected,
                reconnectCount: this.reconnectCount,
                url: this.url,
                hasToken: !!uni.getStorageSync('token')
            };
        },
        
        // 新增：重置重连计数
        resetReconnectCount() {
            this.reconnectCount = 0;
        }
    };

    websocketService = service;
    return service;
};

// 初始化WebSocket连接
export const initWebSocket = (url) => {
    const service = getWebSocketService();
    if (!service.isConnected && url) {
        service.connect(url);
    }
    return service;
};

// 获取单例实例
export const getWebSocketService = () => {
    if (!websocketService) {
        websocketService = createWebSocketService();
    }
    return websocketService;
};

// 安全的连接方法，避免重复初始化
export const safeConnectWebSocket = (url) => {
    const service = getWebSocketService();
    if (!service.isConnected) {
        service.connect(url);
    }
    return service;
};

// 重新连接方法
export const reconnectWebSocket = () => {
    const service = getWebSocketService();
    const url = service.url;
    if (url) {
        service.resetReconnectCount();
        service.connect(url);
    }
    return service;
};

// Vue插件安装
export const installWebSocket = (app) => {
    const service = getWebSocketService();
    
    if (app && app.config && app.config.globalProperties) {
        app.config.globalProperties.$websocket = service;
        app.provide('websocket', service);
    } else if (app && app.prototype) {
        app.prototype.$websocket = service;
    }
    
    return service;
};

export default getWebSocketService;
