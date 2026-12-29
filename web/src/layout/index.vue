<template>
  <main class="admin-layout">
    <SideNavigation panel-class="admin-sidebar">
      <RouterLink class="brand" :to="userStore.home">
        <span class="brand-mark">S</span>
        SnapBuy
        <span class="admin-badge">OPS</span>
      </RouterLink>
      <div class="admin-label">WORKSPACE</div>
      <nav class="admin-nav" aria-label="管理菜单">
        <template v-for="(tab, i) in visibleRoutes" :key="tab.name">
          <div v-if="tab.group && tab.group !== visibleRoutes[i-1]?.group" class="admin-label">{{ tab.group }}</div>
          <button :class="{ active: activeKey === tab.name }" :aria-current="activeKey === tab.name ? 'page' : undefined"
            :aria-label="userStore.access?.titles?.[tab.name] || tab.meta.title" @click="router.replace(tab.to)">
            <span class="admin-nav-icon"><ElIcon v-if="tab.icon"><component :is="tab.icon" /></ElIcon><template v-else>{{ tab.meta.icon }}</template></span>
            {{ userStore.access?.titles?.[tab.name] || tab.meta.title }}
          </button>
        </template>
      </nav>
      <div v-if="userStore.access?.userAccess" class="admin-sidebar-bottom"><RouterLink class="nav-link" to="/user">← 返回用户端</RouterLink></div>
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
import { ElIcon } from 'element-plus'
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
const visibleRoutes = computed(() => (userStore.access?.routes || [])
  .map(name => name.startsWith('/admin/') ? { name, to: name, meta: { icon: '◇' } } : adminRoutes.find(tab => tab.name === name))
  .filter(Boolean)
  .map(tab => ({ ...tab, to: tab.to || { name: tab.name }, group: userStore.access?.groups?.[tab.name], icon: chosenIcon(userStore.access?.icons?.[tab.name]) })))

async function logout() {
  if (!(await confirmAction('确定退出登录吗？'))) return
  try {
    await signOut()
  } catch {
    notify('已退出本地登录，未能确认服务器会话已撤销', 'warning')
  }
}
</script>
