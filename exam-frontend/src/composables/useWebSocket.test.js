import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'
import { CONNECTION_STATE } from './useWebSocket'

// Mock WebSocket class
class MockWebSocket {
  static CONNECTING = 0
  static OPEN = 1
  static CLOSING = 2
  static CLOSED = 3

  constructor(url) {
    this.url = url
    this.readyState = MockWebSocket.CONNECTING
    this.onopen = null
    this.onmessage = null
    this.onclose = null
    this.onerror = null

    // Track instances
    MockWebSocket.instances.push(this)
    MockWebSocket.lastUrl = url
  }

  open() {
    this.readyState = MockWebSocket.OPEN
    if (this.onopen) this.onopen({})
  }

  message(data) {
    if (this.onmessage) this.onmessage({ data: JSON.stringify(data) })
  }

  close(code, reason) {
    this.readyState = MockWebSocket.CLOSED
    if (this.onclose) this.onclose({ code, reason })
  }

  error() {
    if (this.onerror) this.onerror({})
  }

  send(data) {
    MockWebSocket.sentMessages.push(data)
  }
}

MockWebSocket.instances = []
MockWebSocket.sentMessages = []
MockWebSocket.lastUrl = null

// Reset module-level singletons between tests
function resetModule() {
  // We need to re-import the module to reset shared state
  // Since useWebSocket uses module-level singletons, we'll handle it via the module's internal state
}

describe('useWebSocket', () => {
  let useWebSocket

  beforeEach(async () => {
    vi.useFakeTimers()
    localStorage.clear()
    MockWebSocket.instances = []
    MockWebSocket.sentMessages = []
    MockWebSocket.lastUrl = null

    // Mock global WebSocket
    vi.stubGlobal('WebSocket', MockWebSocket)

    // Reset module-level singletons by re-importing
    vi.resetModules()

    // Re-import after reset
    const module = await import('./useWebSocket')
    useWebSocket = module.useWebSocket
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
  })

  describe('connect()', () => {
    it('should establish WebSocket connection', () => {
      localStorage.setItem('token', 'test-token')

      const { connect, connectionState } = useWebSocket()
      connect('test-token')

      expect(MockWebSocket.lastUrl).toContain('test-token')
      expect(connectionState.value).toBe(CONNECTION_STATE.CONNECTING)
    })

    it('should not connect without token', () => {
      const { connect, connectionState } = useWebSocket()
      connect('')

      expect(MockWebSocket.instances).toHaveLength(0)
    })

    it('should set state to CONNECTED when connection opens', () => {
      const { connect, connectionState } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      expect(connectionState.value).toBe(CONNECTION_STATE.CONNECTED)
    })

    it('should reset reconnect attempts on successful connection', () => {
      const { connect, reconnectAttempts } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      expect(reconnectAttempts.value).toBe(0)
    })
  })

  describe('disconnect()', () => {
    it('should close connection', () => {
      const { connect, disconnect, connectionState } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      disconnect()

      expect(connectionState.value).toBe(CONNECTION_STATE.DISCONNECTED)
    })

    it('should reset reconnect attempts', () => {
      const { connect, disconnect, reconnectAttempts } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      disconnect()

      expect(reconnectAttempts.value).toBe(0)
    })

    it('should not attempt reconnection after intentional disconnect', () => {
      const { connect, disconnect, connectionState } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      disconnect()

      // Simulate close event
      ws.close()

      // Advance timers - should not reconnect
      vi.advanceTimersByTime(60000)

      expect(connectionState.value).toBe(CONNECTION_STATE.DISCONNECTED)
    })
  })

  describe('send()', () => {
    it('should send message through WebSocket', () => {
      const { connect, send } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      MockWebSocket.sentMessages = []
      const result = send('TEST_TYPE', { key: 'value' })

      expect(result).toBe(true)
      expect(MockWebSocket.sentMessages).toHaveLength(1)
      const parsed = JSON.parse(MockWebSocket.sentMessages[0])
      expect(parsed.type).toBe('TEST_TYPE')
      expect(parsed.data).toEqual({ key: 'value' })
    })

    it('should return false when WebSocket is not open', () => {
      const { send } = useWebSocket()
      const result = send('TEST_TYPE', { key: 'value' })

      expect(result).toBe(false)
    })
  })

  describe('reconnection', () => {
    it('should attempt reconnection on unexpected connection loss', () => {
      localStorage.setItem('token', 'test-token')

      const { connect, connectionState } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      // Simulate unexpected close (not intentional)
      const instanceCountBefore = MockWebSocket.instances.length
      ws.close(1006, 'Abnormal closure')

      expect(connectionState.value).toBe(CONNECTION_STATE.RECONNECTING)

      // Advance timer to trigger reconnection
      vi.advanceTimersByTime(5000)

      // A new WebSocket should have been created
      expect(MockWebSocket.instances.length).toBeGreaterThan(instanceCountBefore)
    })
  })

  describe('message handling', () => {
    it('should invoke registered callback for matching message type', () => {
      const { connect, on } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      const handler = vi.fn()
      on('examCountdown', handler)

      ws.message({ type: 'EXAM_COUNTDOWN', data: { remaining: 300 } })

      expect(handler).toHaveBeenCalledWith({ remaining: 300 })
    })

    it('should not invoke callback for unregistered event', () => {
      const { connect, on } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      const handler = vi.fn()
      on('examCountdown', handler)

      ws.message({ type: 'UNKNOWN_TYPE', data: {} })

      expect(handler).not.toHaveBeenCalled()
    })

    it('should support unsubscribing via returned function', () => {
      const { connect, on } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      const handler = vi.fn()
      const unsubscribe = on('examCountdown', handler)

      unsubscribe()

      ws.message({ type: 'EXAM_COUNTDOWN', data: { remaining: 300 } })

      expect(handler).not.toHaveBeenCalled()
    })

    it('should handle invalid JSON messages gracefully', () => {
      const { connect, on } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      const handler = vi.fn()
      on('examCountdown', handler)

      // Send invalid JSON directly through onmessage
      if (ws.onmessage) ws.onmessage({ data: 'not valid json' })

      expect(handler).not.toHaveBeenCalled()
    })
  })

  describe('joinExam / leaveExam', () => {
    it('joinExam should send JOIN_EXAM message', () => {
      const { connect, joinExam } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      MockWebSocket.sentMessages = []
      joinExam(42)

      expect(MockWebSocket.sentMessages).toHaveLength(1)
      const parsed = JSON.parse(MockWebSocket.sentMessages[0])
      expect(parsed.type).toBe('JOIN_EXAM')
      expect(parsed.data).toEqual({ examId: 42 })
    })

    it('leaveExam should send LEAVE_EXAM message', () => {
      const { connect, leaveExam } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      MockWebSocket.sentMessages = []
      leaveExam(42)

      expect(MockWebSocket.sentMessages).toHaveLength(1)
      const parsed = JSON.parse(MockWebSocket.sentMessages[0])
      expect(parsed.type).toBe('LEAVE_EXAM')
      expect(parsed.data).toEqual({ examId: 42 })
    })
  })

  describe('off()', () => {
    it('should remove specific callback', () => {
      const { connect, on, off } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      const handler = vi.fn()
      on('examCountdown', handler)
      off('examCountdown', handler)

      ws.message({ type: 'EXAM_COUNTDOWN', data: {} })

      expect(handler).not.toHaveBeenCalled()
    })

    it('should remove all callbacks for event when no callback provided', () => {
      const { connect, on, off } = useWebSocket()
      connect('test-token')

      const ws = MockWebSocket.instances[MockWebSocket.instances.length - 1]
      ws.open()

      const handler1 = vi.fn()
      const handler2 = vi.fn()
      on('examCountdown', handler1)
      on('examCountdown', handler2)
      off('examCountdown')

      ws.message({ type: 'EXAM_COUNTDOWN', data: {} })

      expect(handler1).not.toHaveBeenCalled()
      expect(handler2).not.toHaveBeenCalled()
    })
  })
})
