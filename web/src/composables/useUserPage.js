import { inject, onScopeDispose, provide, ref, watch, watchPostEffect } from 'vue'

const userPages = Symbol('userPages')

export function provideUserPages(token) {
  const pages = { cache: new Map(), showHint: ref(false) }
  provide(userPages, pages)
  watch(token, () => {
    pages.cache = new Map()
  }, { flush: 'sync' })
  return pages.showHint
}

// 每页仅保留最近一次成功查询的展示数据。重访仍然发请求，不复用表单、弹窗或轮询。
export function useUserPage(name, query = () => null) {
  const { cache, showHint } = inject(userPages)
  const entry = cache.get(name)
  const cached = entry && entry.query === JSON.stringify(query()) ? entry.data : undefined
  const loading = ref(true)
  const pending = ref(!cached)
  let active = true
  onScopeDispose(() => {
    active = false
  })

  // 命中快照时仅首次刷新静默；手动查询、翻页仍提供慢请求反馈。
  watch(loading, value => {
    pending.value = value
  })
  watchPostEffect(onCleanup => {
    if (!pending.value) return
    const timer = setTimeout(() => {
      showHint.value = true
    }, 200)
    onCleanup(() => {
      clearTimeout(timer)
      showHint.value = false
    })
  })

  function remember(data) {
    if (!active || !name) return
    if (data == null) cache.delete(name)
    else cache.set(name, { query: JSON.stringify(query()), data })
  }

  function invalidate(...names) {
    if (!names.length) cache.clear()
    for (const key of names) cache.delete(key)
  }

  return { loading, pending, cached, remember, invalidate }
}
