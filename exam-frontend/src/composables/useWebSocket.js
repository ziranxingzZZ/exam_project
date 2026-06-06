import { ref, readonly, onUnmounted } from 'vue'

// 连接状态枚举
const CONNECTION_STATE = {
  DISCONNECTED: 'disconnected',
  CONNECTING: 'connecting',
  CONNECTED: 'connected',
  RECONNECTING: 'reconnecting'
}

// 消息类型与回调映射
const MESSAGE_HANDLERS = {
  COUNTDOWN: 'examCountdown',
  EXAM_COUNTDOWN: 'examCountdown',
  EXAM_PAUSED: 'examPaused',
  EXAM_RESUMED: 'examResumed',
  EXAM_ENDED: 'examEnded',
  ANOMALY_ALERT: 'anomalyAlert',
  NEW_NOTIFICATION: 'newNotification'
}

// 重连配置
const RECONNECT_CONFIG = {
  BASE_DELAY: 1000,
  MAX_DELAY: 30000,
  MAX_ATTEMPTS: 50
}

// 单例状态，跨组件共享同一连接
let sharedWs = null
let sharedState = null
let sharedCallbacks = null

function createWebSocketInstance() {
  const state = {
    connectionState: ref(CONNECTION_STATE.DISCONNECTED),
    lastError: ref(null),
    reconnectAttempts: ref(0)
  }

  const callbacks = {
    examCountdown: [],
    examPaused: [],
    examResumed: [],
    examEnded: [],
    anomalyAlert: [],
    newNotification: [],
    reconnected: []
  }

  let ws = null
  let reconnectTimer = null
  let intentionalClose = false
  let currentToken = null

  function getWsUrl() {
    if (import.meta.env.DEV) {
      return 'ws://localhost:18081/ws'
    }
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
    return `${protocol}//${window.location.host}/ws`
  }

  function connect(token) {
    if (!token) {
      token = localStorage.getItem('token')
    }
    if (!token) return

    currentToken = token
    intentionalClose = false
    cleanup()

    const url = `${getWsUrl()}?token=${encodeURIComponent(token)}`
    state.connectionState.value = CONNECTION_STATE.CONNECTING

    try {
      ws = new WebSocket(url)
    } catch (err) {
      state.lastError.value = err.message
      state.connectionState.value = CONNECTION_STATE.DISCONNECTED
      scheduleReconnect()
      return
    }

    ws.onopen = () => {
      const wasReconnecting = state.connectionState.value === CONNECTION_STATE.RECONNECTING;
      state.connectionState.value = CONNECTION_STATE.CONNECTED
      state.reconnectAttempts.value = 0
      state.lastError.value = null
      if (wasReconnecting) {
        callbacks.reconnected.forEach(fn => {
          try { fn(); } catch (err) { /* silent */ }
        });
      }
    }

    ws.onmessage = (event) => {
      handleMessage(event.data)
    }

    ws.onclose = (event) => {
      state.connectionState.value = CONNECTION_STATE.DISCONNECTED
      if (!intentionalClose) {
        scheduleReconnect()
      }
    }

    ws.onerror = () => {
      state.lastError.value = 'WebSocket 连接出错'
    }
  }

  function handleMessage(raw) {
    let message
    try {
      message = JSON.parse(raw)
    } catch {
      return
    }

    const { type, data } = message
    if (!type) return

    const callbackKey = MESSAGE_HANDLERS[type]
    if (callbackKey && callbacks[callbackKey]) {
      callbacks[callbackKey].forEach(fn => {
        try {
          fn(data)
        } catch (err) {
          // 静默处理回调执行出错
        }
      })
    }
  }

  function scheduleReconnect() {
    if (intentionalClose) return
    const token = localStorage.getItem('token')
    if (!token) return

    if (state.reconnectAttempts.value >= RECONNECT_CONFIG.MAX_ATTEMPTS) return

    const delay = Math.min(
      RECONNECT_CONFIG.BASE_DELAY * Math.pow(2, state.reconnectAttempts.value),
      RECONNECT_CONFIG.MAX_DELAY
    )
    // 加入随机抖动，防止多客户端同时重连
    const jitter = delay * 0.2 * Math.random()
    const actualDelay = delay + jitter

    state.connectionState.value = CONNECTION_STATE.RECONNECTING
    state.reconnectAttempts.value++

    reconnectTimer = setTimeout(() => {
      const currentToken = localStorage.getItem('token')
      if (!currentToken) {
        state.connectionState.value = CONNECTION_STATE.DISCONNECTED
        return
      }
      connect(currentToken)
    }, actualDelay)
  }

  function disconnect() {
    intentionalClose = true
    cleanup()
    state.connectionState.value = CONNECTION_STATE.DISCONNECTED
    state.reconnectAttempts.value = 0
  }

  function cleanup() {
    if (reconnectTimer) {
      clearTimeout(reconnectTimer)
      reconnectTimer = null
    }
    if (ws) {
      ws.onopen = null
      ws.onmessage = null
      ws.onclose = null
      ws.onerror = null
      if (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING) {
        ws.close()
      }
      ws = null
    }
  }

  function send(type, data = null) {
    if (!ws || ws.readyState !== WebSocket.OPEN) {
      return false
    }
    try {
      ws.send(JSON.stringify({ type, data }))
      return true
    } catch (err) {
      return false
    }
  }

  function joinExam(examId) {
    return send('JOIN_EXAM', { examId })
  }

  function leaveExam(examId) {
    return send('LEAVE_EXAM', { examId })
  }

  function on(event, callback) {
    if (!callbacks[event]) {
      return () => {}
    }
    callbacks[event].push(callback)
    // 返回取消订阅函数
    return () => {
      const index = callbacks[event].indexOf(callback)
      if (index > -1) {
        callbacks[event].splice(index, 1)
      }
    }
  }

  function off(event, callback) {
    if (!callbacks[event]) return
    if (callback) {
      const index = callbacks[event].indexOf(callback)
      if (index > -1) {
        callbacks[event].splice(index, 1)
      }
    } else {
      callbacks[event] = []
    }
  }

  return {
    state,
    connect,
    disconnect,
    send,
    joinExam,
    leaveExam,
    on,
    off
  }
}

export function useWebSocket() {
  // 首次调用时创建共享实例
  if (!sharedWs) {
    const instance = createWebSocketInstance()
    sharedWs = instance
    sharedState = instance.state
  }

  // 如果已登录但未连接，自动连接
  const token = localStorage.getItem('token')
  if (token && sharedState.connectionState.value === CONNECTION_STATE.DISCONNECTED) {
    sharedWs.connect(token)
  }

  // 不再在组件卸载时销毁共享实例
  // WebSocket 生命周期与会话（token 存在）绑定，而非与组件生命周期绑定
  // 仅在显式调用 disconnect() 或 token 移除时断开连接

  return {
    // 响应式连接状态（只读）
    connectionState: readonly(sharedState.connectionState),
    lastError: readonly(sharedState.lastError),
    reconnectAttempts: readonly(sharedState.reconnectAttempts),

    // 连接管理
    connect: sharedWs.connect,
    disconnect: sharedWs.disconnect,

    // 消息发送
    send: sharedWs.send,
    joinExam: sharedWs.joinExam,
    leaveExam: sharedWs.leaveExam,

    // 事件订阅
    on: sharedWs.on,
    off: sharedWs.off
  }
}

export { CONNECTION_STATE }
