import router, { adminRoutes } from '@/router'
import useUserStore from '@/store/modules/user'
import { getContext } from '@/api/login'

router.beforeEach(async to => {
  const store = useUserStore()
  const { token, generation } = store
  if (!to.meta.requiresAuth && !(to.meta.guest && token)) return true

  // 退出后回退到受保护的历史记录时，当前路由仍是登录页，也要替换浏览器地址。
  const login = { path: '/login', replace: true, force: true, state: { redirect: to.path } }
  if (!token) return login

  // 兼容原先收藏的 /admin?tab=users 等管理端链接。
  if (to.name === 'Dashboard' && to.query.tab) {
    const { tab, ...query } = to.query
    const target = adminRoutes.find(route => route.path === tab)
    if (target) return { name: target.name, query, hash: to.hash, replace: true }
  }

  try {
    if (!store.user || !store.access) {
      const context = await getContext()
      if (generation !== store.generation) return store.token ? store.home : login
      store.updateContext(context)
    }
    if (to.meta.guest || to.name === 'Home') return store.home
    if (!store.canEnter(to) || (to.name === 'AdminEmpty' && store.home !== to.path))
      return store.fallback(to)
  } catch {
    if (generation !== store.generation) return store.token ? store.home : login
    if (!store.token) return login
    // 首次打开时服务暂不可用，允许重试，保留尚未失效的凭证。
    store.restoreFailed = true
    return false
  }
})
