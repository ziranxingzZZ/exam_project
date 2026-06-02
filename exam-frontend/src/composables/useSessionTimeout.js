import { ref, onMounted, onUnmounted } from 'vue'

let sharedLastActivity = ref(Date.now())
let sharedResetCallback = null

export function useSessionTimeout(options = {}) {
  const {
    timeout = 30 * 60 * 1000,
    warningBefore = 5 * 60 * 1000
  } = options

  const showWarning = ref(false)
  const remainingSeconds = ref(0)

  let checkInterval = null
  let countdownInterval = null

  const resetActivity = () => {
    sharedLastActivity.value = Date.now()
    showWarning.value = false
    if (countdownInterval) {
      clearInterval(countdownInterval)
      countdownInterval = null
    }
  }

  sharedResetCallback = resetActivity

  const getRemainingTime = () => {
    return timeout - (Date.now() - sharedLastActivity.value)
  }

  const checkTimeout = () => {
    const remaining = getRemainingTime()

    if (remaining <= 0) {
      showWarning.value = false
      if (countdownInterval) {
        clearInterval(countdownInterval)
        countdownInterval = null
      }
      if (checkInterval) {
        clearInterval(checkInterval)
        checkInterval = null
      }
      emitTimeout()
      return
    }

    if (remaining <= warningBefore && !showWarning.value) {
      showWarning.value = true
      remainingSeconds.value = Math.ceil(remaining / 1000)
      startCountdown()
    }
  }

  const startCountdown = () => {
    if (countdownInterval) clearInterval(countdownInterval)
    countdownInterval = setInterval(() => {
      const remaining = getRemainingTime()
      if (remaining <= 0) {
        clearInterval(countdownInterval)
        countdownInterval = null
        showWarning.value = false
        emitTimeout()
        return
      }
      remainingSeconds.value = Math.ceil(remaining / 1000)
    }, 1000)
  }

  let timeoutCallback = null

  const onTimeout = (callback) => {
    timeoutCallback = callback
  }

  const emitTimeout = () => {
    if (timeoutCallback) {
      timeoutCallback()
    }
  }

  const extendSession = () => {
    resetActivity()
  }

  const activityEvents = ['mousemove', 'keydown', 'click', 'scroll', 'touchstart']

  const onUserActivity = () => {
    resetActivity()
  }

  onMounted(() => {
    if (!localStorage.getItem('token')) return

    sharedLastActivity.value = Date.now()

    activityEvents.forEach(event => {
      window.addEventListener(event, onUserActivity, { passive: true })
    })

    checkInterval = setInterval(checkTimeout, 10000)
  })

  onUnmounted(() => {
    activityEvents.forEach(event => {
      window.removeEventListener(event, onUserActivity)
    })

    if (checkInterval) {
      clearInterval(checkInterval)
      checkInterval = null
    }
    if (countdownInterval) {
      clearInterval(countdownInterval)
      countdownInterval = null
    }
  })

  return {
    showWarning,
    remainingSeconds,
    resetActivity,
    onTimeout,
    extendSession
  }
}

export function resetActivityFromInterceptor() {
  if (sharedResetCallback) {
    sharedResetCallback()
  } else {
    sharedLastActivity.value = Date.now()
  }
}
