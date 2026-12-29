<template>
  <main class="admin-layout">
    <SideNavigation v-slot="{ rail }" panel-class="admin-sidebar">
      <RouterLink v-if="!rail" class="brand" :to="userStore.home">
        <span class="brand-mark">S</span>
        SnapBuy
        <span class="admin-badge">OPS</span>
      </RouterLink>
      <div v-if="!rail" class="admin-label">WORKSPACE</div>
      <nav class="admin-nav" aria-label="管理菜单" @keydown.enter.prevent="activate" @keydown.space.prevent="activate">
        <ElMenu unique-opened :default-active="activeKey" @select="navigate">
          <AdminMenuItems :items="rail ? pages : menu" :active-key="activeKey" />
        </ElMenu>
      </nav>
      <RouterLink v-if="!rail && userStore.access?.userAccess" class="admin-sidebar-bottom" to="/user">
        ← 返回用户端
      </RouterLink>
    </SideNavigation>

    <section class="admin-main">
      <header class="admin-topbar">
        <div>
          <h1>{{ userStore.access?.titles?.[activeKey] || route.meta.title }}</h1>
          <p>SnapBuy 运营管理工作台 · 数据实时读取</p>
        </div>
        <div class="admin-topbar-user">
          <span class="avatar">
            <ProfileImage
              :src="userStore.user?.avatarUrl"
              :fallback="userStore.user?.nickname?.slice(0, 1) || '管'"
              alt="头像"
            />
          </span>
          {{ userStore.user?.nickname }}
          <ProButton tone="secondary" @click="logout">退出</ProButton>
        </div>
      </header>
      <RouterView v-slot="{ Component, route: page }">
        <Transition name="fade-transform" mode="out-in">
          <div :key="page.path" class="admin-page">
            <component :is="Component" />
          </div>
        </Transition>
      </RouterView>
    </section>
  </main>
</template>

<script setup>
import { signOut } from '@/api/login'
import { confirmAction, notify } from '@/plugins/notify'
import { useRoute, useRouter } from 'vue-router'
import { computed } from 'vue'
import { ElMenu } from 'element-plus'
import AdminMenuItems from './AdminMenuItems.vue'
import { navigationTree } from '@/utils/menuTree'
import { chosenIcon } from '@/utils/menuIcons'
import { adminRoutes } from '@/router'
import useUserStore from '@/store/modules/user'
import ProButton from '@/components/ProButton.vue'
import SideNavigation from '@/components/SideNavigation.vue'
import ProfileImage from '@/components/ProfileImage.vue'

defineOptions({ name: 'AdminLayout' })

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const activeKey = computed(() => route.meta.configuredPage ? route.path : route.name)
const pages = computed(() => {
  const access = userStore.access
  const items = []
  for (const name of access?.routes || []) {
    const tab = adminRoutes.find(item => item.name === name)
    if (!tab && !name.startsWith('/admin/')) continue
    items.push({
      key: name, label: access.titles?.[name] || tab?.meta.title || name,
      icon: chosenIcon(access.icons?.[name]), symbol: tab?.meta.icon || '◇'
    })
  }
  return items
})
const menu = computed(() => navigationTree(pages.value, userStore.access?.groups))

function activate({ target }) {
  const title = target.querySelector(':scope > .el-sub-menu__title')
  if (title) title.click()
  else target.click()
}

function navigate(key) {
  router.replace(key.startsWith('/') ? key : { name: key })
}

async function logout() {
  if (!(await confirmAction('确定退出登录吗？'))) return
  try {
    await signOut()
  } catch {
    notify('已退出本地登录，未能确认服务器会话已撤销', 'warning')
  }
}
</script>
