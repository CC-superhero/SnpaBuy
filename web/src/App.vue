<template>
  <ElConfigProvider :locale="zhCn">
    <main v-if="store.restoreFailed" class="auth-screen">
      <section class="auth-card">
        <p>暂时无法恢复登录，请检查网络后重试。</p>
        <ProButton @click="retry">重新加载</ProButton>
        <ProButton tone="secondary" @click="exit">退出登录</ProButton>
      </section>
    </main>
    <RouterView v-else-if="!route.meta.requiresAuth || (store.token && store.canEnter(route))"
      :key="store.generation" />
  </ElConfigProvider>
</template>

<script setup>
import { onUnmounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElConfigProvider } from 'element-plus'
import zhCn from 'element-plus/es/locale/lang/zh-cn'
import { getContext, signOut, watchAccess } from '@/api/login'
import ProButton from '@/components/ProButton.vue'
import useUserStore from '@/store/modules/user'
import { notify } from '@/plugins/notify'

const router = useRouter()
const route = useRoute()
const store = useUserStore()
function retry() {
  window.location.reload()
}
async function exit() {
  try {
    await signOut()
  } catch {
    notify('已退出本地登录，未能确认服务器会话已撤销', 'warning')
  }
  if (!store.token) router.replace('/login')
}

watch(() => store.token, (token, previous) => {
  if (!token && previous && router.currentRoute.value.meta.requiresAuth) router.replace('/login')
})
watch(() => store.access, access => {
  const page = router.currentRoute.value
  if (access && (!store.canEnter(page) || (page.name === 'AdminEmpty' && page.path !== store.home)))
    router.replace(store.fallback(page))
})
let syncing = false, pending = false, syncRetry, retryDelay = 1000
async function syncAccess() {
  clearTimeout(syncRetry)
  if (!store.token || !store.access || store.signingOut) return
  if (syncing) { pending = true; return }
  syncing = true
  const generation = store.generation
  try {
    const context = await getContext()
    if (generation !== store.generation) return
    store.updateContext(context)
    retryDelay = 1000
  } catch (e) {
    if (generation !== store.generation || e.code === 'ERR_CANCELED') return
    // 推送仍在线时，一次补查失败也不能让页面一直保留旧授权。
    if (retryDelay === 1000) notify('暂时无法更新账号权限，正在重试', 'warning')
    syncRetry = setTimeout(() => {
      if (generation === store.generation) syncAccess()
    }, retryDelay)
    retryDelay = Math.min(retryDelay * 2, 15000)
  } finally {
    syncing = false
    if (pending) { pending = false; syncAccess() }
  }
}
// 换发凭证、角色绑定或终端变化后，以新的订阅范围重新连接。
watch(() => store.access && !store.signingOut && [store.token, store.access.roles, store.access.adminAccess].join('|'),
  (identity, _, cleanup) => {
    if (!identity) return
    let controller, retry, timeout, stopped = false, delay = 1000, reconnect = false
    cleanup(() => {
      stopped = true
      clearTimeout(retry)
      clearTimeout(timeout)
      controller?.abort()
    })
    async function connect() {
      controller = new AbortController()
      const heartbeat = () => {
        clearTimeout(timeout)
        timeout = setTimeout(() => controller.abort(), 40000)
      }
      heartbeat()
      try {
        await watchAccess(controller.signal, message => {
          if (stopped) return
          heartbeat()
          delay = 1000
          if (message === 'changed' || (message.startsWith('ready ') &&
              (reconnect || message.slice(6) !== store.access?.revision))) syncAccess()
        })
      } catch {
        // 会话失效由请求拦截器处理；普通断线重连后补查。
      } finally {
        clearTimeout(timeout)
        if (!stopped) {
          reconnect = true
          retry = setTimeout(connect, delay)
          delay = Math.min(delay * 2, 15000)
        }
      }
    }
    connect()
  }, { immediate: true })
function onVisible() { if (!document.hidden) syncAccess() }
window.addEventListener('snapbuy:access-change', syncAccess)
document.addEventListener('visibilitychange', onVisible)
onUnmounted(() => {
  clearTimeout(syncRetry)
  window.removeEventListener('snapbuy:access-change', syncAccess)
  document.removeEventListener('visibilitychange', onVisible)
})
</script>
