<template>
  <div class="app-shell user-layout horizontal-user-layout">
    <div class="user-announcement">
      SnapBuy 限时抢购 · 精选好物正在开抢
      <RouterLink v-if="userStore.can('member:Product')" to="/user/products">查看本场商品 →</RouterLink>
    </div>
    <header class="user-site-header">
      <div v-if="navOpen" class="user-menu-backdrop" aria-hidden="true" @click.stop="navOpen = false"></div>
      <div class="user-site-header-inner">
        <RouterLink class="brand user-site-brand" to="/user" @click="navOpen = false">
          <span class="brand-mark">S</span>
          <span class="brand-copy">
            <strong>SnapBuy</strong>
            <small>限时抢购平台</small>
          </span>
        </RouterLink>
        <nav class="user-top-nav" aria-label="用户导航">
          <RouterLink to="/user" :class="{ active: activeLink === 'home' }" @click="navOpen = false">
            抢购大厅
          </RouterLink>
          <button
            v-if="userStore.can('member:Product')"
            class="user-nav-menu-trigger"
            :class="{ active: activeLink === 'products', open: navOpen && menuMode === 'products' }"
            aria-haspopup="true"
            :aria-expanded="navOpen && menuMode === 'products'"
            @pointerenter="hoverMenu($event, 'products')"
            @pointerleave="leaveMenu"
            @click="toggleMenu($event, 'products')"
          >
            商品中心
          </button>
          <button
            v-if="showPersonal"
            class="user-nav-menu-trigger"
            :class="{ active: activeLink === 'personal' || route.meta.configuredPage, open: navOpen && menuMode === 'personal' }"
            aria-haspopup="true"
            :aria-expanded="navOpen && menuMode === 'personal'"
            @pointerenter="hoverMenu($event, 'personal')"
            @pointerleave="leaveMenu"
            @click="toggleMenu($event, 'personal')"
          >
            个人中心
          </button>
          <RouterLink v-if="userStore.can('member:Order')" to="/user/orders" :class="{ active: activeLink === 'orders' }" @click="navOpen = false">
            我的订单
          </RouterLink>
          <RouterLink v-if="userStore.can('member:Market')" to="/user/market" :class="{ active: activeLink === 'market' }" @click="navOpen = false">
            闲置好物
          </RouterLink>
          <RouterLink
            v-if="userStore.can('member:Warehouse')"
            class="nav-desktop-only"
            to="/user/warehouse"
            :class="{ active: activeLink === 'warehouse' }"
            @click="navOpen = false"
          >
            我的仓库
          </RouterLink>
          <RouterLink
            v-if="userStore.can('member:Assets')"
            class="nav-desktop-only"
            to="/user/assets"
            :class="{ active: activeLink === 'assets' }"
            @click="navOpen = false"
          >
            积分优惠券
          </RouterLink>
        </nav>
        <div class="user-site-account">
          <RouterLink v-if="userStore.can('member:Assets')" class="user-header-points" to="/user/assets">
            <span>积分</span>
            <strong>{{ Number(userStore.user?.points || 0).toLocaleString() }}</strong>
          </RouterLink>
          <AccountMenu />
        </div>
      </div>
      <Transition name="mega-fade">
        <div
          v-if="navOpen"
          :key="menuMode"
          class="user-mega-menu user-mega-menu-single"
          :class="{ 'is-personal': menuMode === 'personal' }"
          role="group"
          :aria-label="menuMode === 'personal' ? '个人中心快捷入口' : '商品快捷入口'"
          @pointerenter="cancelMenuClose"
          @pointerleave="leaveMenu"
        >
          <section v-if="menuMode === 'products'" class="user-mega-column">
            <p class="user-mega-label">发现商品</p>
            <RouterLink to="/user/products" @click.prevent="openCatalog(2)">
              <i>✦</i>
              <span>
                正在开抢
                <small>查看当前限时商品</small>
              </span>
            </RouterLink>
            <RouterLink to="/user/products" @click.prevent="openCatalog(1)">
              <i>◷</i>
              <span>
                即将开抢
                <small>提前查看开抢安排</small>
              </span>
            </RouterLink>
            <RouterLink to="/user/products" @click.prevent="openCatalog('')">
              <i>▤</i>
              <span>
                全部商品
                <small>浏览和筛选商品</small>
              </span>
            </RouterLink>
            <div class="user-mega-foot">
              限时好物　
              <b>实时库存</b>
            </div>
          </section>
          <section v-else class="user-mega-column" :class="{ 'with-pages': userPages.length }">
            <p class="user-mega-label">个人中心</p>
            <RouterLink v-if="userStore.can('member:Warehouse')" to="/user/warehouse" @click="navOpen = false">
              <i>▣</i>
              <span>
                我的仓库
                <small>查看已购商品</small>
              </span>
            </RouterLink>
            <RouterLink v-if="userStore.can('member:Assets')" to="/user/assets" @click="navOpen = false">
              <i>◈</i>
              <span>
                积分与优惠券
                <small>查看可用权益</small>
              </span>
            </RouterLink>
            <RouterLink v-if="userStore.can('member:Message')" to="/user/messages" @click="navOpen = false">
              <i>✉</i>
              <span>
                站内信通知
                <small>查看交易与账户消息</small>
              </span>
            </RouterLink>
            <RouterLink v-if="userStore.can('member:Profile')" to="/user/profile" @click="navOpen = false">
              <i>◎</i>
              <span>
                个人资料
                <small>管理账户信息</small>
              </span>
            </RouterLink>
            <RouterLink v-for="path in userPages" :key="path" :to="path" @click="navOpen = false">
              <i>◇</i>
              <span>{{ userStore.access.titles[path] }}<small v-if="userStore.access.groups[path]">{{ userStore.access.groups[path] }}</small></span>
            </RouterLink>
            <RouterLink v-if="userStore.access?.adminAccess" :to="userStore.home" @click="navOpen = false">
              <i>⚙</i>
              <span>
                管理后台
                <small>进入运营管理工作台</small>
              </span>
            </RouterLink>
            <div class="user-mega-foot">
              专属邀请码　
              <b>{{ userStore.user?.inviteCode || '—' }}</b>
            </div>
          </section>
          <aside v-if="menuMode === 'products'" class="user-mega-promo">
            <div class="user-mega-promo-art">
              <span class="promo-spark">✦</span>
              <span class="promo-ring"></span>
              <b>SB</b>
            </div>
            <div class="user-mega-promo-copy">
              <h3>今日限时好物</h3>
              <p>精选商品限量开抢，库存随成交实时更新。</p>
              <RouterLink to="/user" @click="navOpen = false">返回抢购大厅 →</RouterLink>
            </div>
          </aside>
        </div>
      </Transition>
    </header>
    <span v-if="showHint" class="user-load-hint" role="status">正在加载…</span>
    <main class="content-area user-main">
      <RouterView v-slot="{ Component, route: page }">
        <Transition name="fade-transform" mode="out-in">
          <component :is="Component" :key="page.path" />
        </Transition>
      </RouterView>
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute, useRouter, RouterLink } from 'vue-router'
import { ElNotification } from 'element-plus'
import { provideUserPages } from '@/composables/useUserPage'
import useUserStore from '@/store/modules/user'
import { listMessages } from '@/api/user/message'
import AccountMenu from '@/components/AccountMenu.vue'

defineOptions({ name: 'UserLayout' })

const userStore = useUserStore()
const showHint = provideUserPages(() => userStore.generation)

const route = useRoute()
const router = useRouter()
const navOpen = ref(false)
const menuMode = ref('products')
let noticeTimer,
  checkingNotices = false
let seenNoticeIds = null
const activeLink = computed(() => route.meta.activeMenu)
const userPages = computed(() => (userStore.access?.routes || []).filter(path => path.startsWith('/user/')))
const showPersonal = computed(() => userPages.value.length || userStore.access?.adminAccess ||
  ['member:Warehouse', 'member:Assets', 'member:Message', 'member:Profile'].some(userStore.can))

let menuCloseTimer

function cancelMenuClose() {
  clearTimeout(menuCloseTimer)
}

function hoverMenu(event, mode) {
  if (event.pointerType !== 'mouse') return
  cancelMenuClose()
  menuMode.value = mode
  navOpen.value = true
}

function leaveMenu(event) {
  if (event.pointerType !== 'mouse') return
  cancelMenuClose()
  menuCloseTimer = setTimeout(() => {
    navOpen.value = false
  }, 180)
}

function toggleMenu(event, mode) {
  cancelMenuClose()
  navOpen.value = event.pointerType === 'mouse' || !navOpen.value || menuMode.value !== mode
  menuMode.value = mode
}

function openCatalog(status) {
  navOpen.value = false
  const filters = status ? { status } : {}
  if (route.path === '/user/products') {
    window.dispatchEvent(new CustomEvent('snapbuy:catalog-filter', { detail: filters }))
    return
  }
  router.push({ path: '/user/products', state: { filters } })
}

async function checkNotices() {
  if (checkingNotices || document.hidden) return
  checkingNotices = true
  try {
    const messages = await listMessages()
    if (seenNoticeIds === null) {
      seenNoticeIds = new Set(messages.map((message) => message.id))
      return
    }
    const incoming = messages.filter((message) => !seenNoticeIds.has(message.id))
    for (const message of messages) seenNoticeIds.add(message.id)
    if (!incoming.length) return
    window.dispatchEvent(new CustomEvent('snapbuy:new-notice', { detail: incoming }))
    showNoticePopup(incoming)
  } catch {
    // Temporary polling failures should not interrupt the current page.
  } finally {
    checkingNotices = false
  }
}

function showNoticePopup(incoming) {
  if (!incoming?.length) return
  const latest = incoming[0]
  ElNotification({
    title: incoming.length === 1 ? latest.title : `收到 ${incoming.length} 条新站内信`,
    message: latest.content,
    type: 'info',
    position: 'top-right',
    duration: 10000,
    onClick: () => router.push('/user/messages')
  })
}

async function onImmediateNotice(event) {
  showNoticePopup([event.detail])
  try {
    const messages = await listMessages()
    if (seenNoticeIds === null) seenNoticeIds = new Set()
    for (const message of messages) seenNoticeIds.add(message.id)
  } catch {
    // The polling cycle will recover the notice if this refresh fails.
  }
}

function onEscape(event) {
  if (event.key === 'Escape') navOpen.value = false
}

function onVisibilityChange() {
  if (!document.hidden) checkNotices()
}

onMounted(() => {
  document.addEventListener('keydown', onEscape)
  if (!userStore.can('member:Message')) return
  checkNotices()
  noticeTimer = setInterval(checkNotices, 15000)
  document.addEventListener('visibilitychange', onVisibilityChange)
  window.addEventListener('snapbuy:immediate-notice', onImmediateNotice)
})

onUnmounted(() => {
  cancelMenuClose()
  clearInterval(noticeTimer)
  document.removeEventListener('visibilitychange', onVisibilityChange)
  document.removeEventListener('keydown', onEscape)
  window.removeEventListener('snapbuy:immediate-notice', onImmediateNotice)
})
</script>
