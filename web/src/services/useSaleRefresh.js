import { onUnmounted, watch } from 'vue'

// 等待开场时也保留前台恢复监听，避免后台标签页错过开抢时间。
export function saleDelay(live, nextStart) {
  const interval = live ? 2000 : 30000
  return nextStart ? Math.max(1000, Math.min(interval, new Date(nextStart).getTime() - Date.now())) : interval
}

export function useSaleRefresh(active, refresh, delay) {
  let timer, controller
  function stop() {
    clearTimeout(timer)
    controller?.abort()
    controller = null
  }
  function schedule() {
    if (active() && !document.hidden) timer = setTimeout(run, delay())
  }
  async function run() {
    if (!active() || document.hidden) return
    const request = controller = new AbortController()
    const timeout = setTimeout(() => request.abort(), 8000)
    try {
      await refresh(request.signal)
    } finally {
      clearTimeout(timeout)
      if (controller === request) schedule()
    }
  }
  function visibilityChanged() {
    stop()
    if (!document.hidden) run()
  }
  watch(active, enabled => enabled ? schedule() : stop(), { flush: 'sync' })
  document.addEventListener('visibilitychange', visibilityChanged)
  onUnmounted(() => {
    stop()
    document.removeEventListener('visibilitychange', visibilityChanged)
  })
}
