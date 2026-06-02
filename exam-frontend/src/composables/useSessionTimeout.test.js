import { describe, it, expect, beforeEach, afterEach, vi } from 'vitest'

// Mock Vue lifecycle hooks - capture the callbacks
let mountedCallback = null
let unmountedCallback = null

vi.mock('vue', async () => {
  const actual = await vi.importActual('vue')
  return {
    ...actual,
    onMounted: (cb) => { mountedCallback = cb },
    onUnmounted: (cb) => { unmountedCallback = cb }
  }
})

describe('useSessionTimeout', () => {
  let useSessionTimeout
  let resetActivityFromInterceptor

  beforeEach(async () => {
    vi.useFakeTimers()
    localStorage.clear()
    mountedCallback = null
    unmountedCallback = null

    // Reset module to clear shared state
    vi.resetModules()

    // Re-mock vue after reset
    vi.doMock('vue', async () => {
      const actual = await vi.importActual('vue')
      return {
        ...actual,
        onMounted: (cb) => { mountedCallback = cb },
        onUnmounted: (cb) => { unmountedCallback = cb }
      }
    })

    const module = await import('./useSessionTimeout')
    useSessionTimeout = module.useSessionTimeout
    resetActivityFromInterceptor = module.resetActivityFromInterceptor
  })

  afterEach(() => {
    vi.useRealTimers()
    vi.restoreAllMocks()
  })

  describe('initialization', () => {
    it('should start idle timer on mount when token exists', () => {
      localStorage.setItem('token', 'test-token')

      const { showWarning, remainingSeconds } = useSessionTimeout()

      // Simulate onMounted
      mountedCallback()

      expect(showWarning.value).toBe(false)
      expect(remainingSeconds.value).toBe(0)
    })

    it('should not start timer when no token exists', () => {
      const { showWarning } = useSessionTimeout()

      mountedCallback()

      expect(showWarning.value).toBe(false)
    })
  })

  describe('warning before timeout', () => {
    it('should show warning before timeout', () => {
      localStorage.setItem('token', 'test-token')

      const { showWarning, remainingSeconds } = useSessionTimeout({
        timeout: 30 * 60 * 1000,
        warningBefore: 5 * 60 * 1000
      })

      mountedCallback()

      // Advance to 25 minutes (5 minutes before 30-min timeout)
      vi.advanceTimersByTime(25 * 60 * 1000)

      // Trigger check (checkInterval runs every 10s)
      vi.advanceTimersByTime(10 * 1000)

      expect(showWarning.value).toBe(true)
      expect(remainingSeconds.value).toBeGreaterThan(0)
    })
  })

  describe('timeout callback', () => {
    it('should call timeout callback on timeout', () => {
      localStorage.setItem('token', 'test-token')

      const timeoutCallback = vi.fn()
      const { onTimeout } = useSessionTimeout({
        timeout: 1000,
        warningBefore: 500
      })

      onTimeout(timeoutCallback)
      mountedCallback()

      // Advance past timeout
      vi.advanceTimersByTime(1500)

      // Trigger check
      vi.advanceTimersByTime(10 * 1000)

      expect(timeoutCallback).toHaveBeenCalled()
    })

    it('should hide warning after timeout', () => {
      localStorage.setItem('token', 'test-token')

      const { showWarning, onTimeout } = useSessionTimeout({
        timeout: 1000,
        warningBefore: 500
      })

      onTimeout(vi.fn())
      mountedCallback()

      // Advance past timeout
      vi.advanceTimersByTime(1500)
      vi.advanceTimersByTime(10 * 1000)

      expect(showWarning.value).toBe(false)
    })
  })

  describe('resetActivity', () => {
    it('should reset timer on user activity', () => {
      localStorage.setItem('token', 'test-token')

      const { showWarning, resetActivity } = useSessionTimeout({
        timeout: 30 * 60 * 1000,
        warningBefore: 5 * 60 * 1000
      })

      mountedCallback()

      // Advance to 25 minutes (warning should appear)
      vi.advanceTimersByTime(25 * 60 * 1000)
      vi.advanceTimersByTime(10 * 1000)

      expect(showWarning.value).toBe(true)

      // Reset activity
      resetActivity()

      expect(showWarning.value).toBe(false)
    })

    it('should listen to user activity events on mount', () => {
      localStorage.setItem('token', 'test-token')

      const addEventListenerSpy = vi.spyOn(window, 'addEventListener')

      const { showWarning } = useSessionTimeout({
        timeout: 30 * 60 * 1000,
        warningBefore: 5 * 60 * 1000
      })

      mountedCallback()

      expect(addEventListenerSpy).toHaveBeenCalledWith('mousemove', expect.any(Function), { passive: true })
      expect(addEventListenerSpy).toHaveBeenCalledWith('keydown', expect.any(Function), { passive: true })
      expect(addEventListenerSpy).toHaveBeenCalledWith('click', expect.any(Function), { passive: true })
      expect(addEventListenerSpy).toHaveBeenCalledWith('scroll', expect.any(Function), { passive: true })
      expect(addEventListenerSpy).toHaveBeenCalledWith('touchstart', expect.any(Function), { passive: true })

      addEventListenerSpy.mockRestore()
    })
  })

  describe('extendSession', () => {
    it('should reset activity when extending session', () => {
      localStorage.setItem('token', 'test-token')

      const { showWarning, extendSession } = useSessionTimeout({
        timeout: 30 * 60 * 1000,
        warningBefore: 5 * 60 * 1000
      })

      mountedCallback()

      // Advance to trigger warning
      vi.advanceTimersByTime(25 * 60 * 1000)
      vi.advanceTimersByTime(10 * 1000)

      expect(showWarning.value).toBe(true)

      // Extend session
      extendSession()

      expect(showWarning.value).toBe(false)
    })
  })

  describe('cleanup', () => {
    it('should clear timers on unmount', () => {
      localStorage.setItem('token', 'test-token')

      const removeEventListenerSpy = vi.spyOn(window, 'removeEventListener')

      const { showWarning } = useSessionTimeout({
        timeout: 30 * 60 * 1000,
        warningBefore: 5 * 60 * 1000
      })

      mountedCallback()

      // Unmount
      unmountedCallback()

      expect(removeEventListenerSpy).toHaveBeenCalledWith('mousemove', expect.any(Function))
      expect(removeEventListenerSpy).toHaveBeenCalledWith('keydown', expect.any(Function))
      expect(removeEventListenerSpy).toHaveBeenCalledWith('click', expect.any(Function))
      expect(removeEventListenerSpy).toHaveBeenCalledWith('scroll', expect.any(Function))
      expect(removeEventListenerSpy).toHaveBeenCalledWith('touchstart', expect.any(Function))

      removeEventListenerSpy.mockRestore()
    })
  })

  describe('resetActivityFromInterceptor', () => {
    it('should reset activity when called', () => {
      localStorage.setItem('token', 'test-token')

      const { showWarning } = useSessionTimeout({
        timeout: 30 * 60 * 1000,
        warningBefore: 5 * 60 * 1000
      })

      mountedCallback()

      // Advance to trigger warning
      vi.advanceTimersByTime(25 * 60 * 1000)
      vi.advanceTimersByTime(10 * 1000)

      expect(showWarning.value).toBe(true)

      // Reset from interceptor
      resetActivityFromInterceptor()

      expect(showWarning.value).toBe(false)
    })
  })
})
