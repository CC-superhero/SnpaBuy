<template>
  <template v-for="item in items" :key="item.key">
    <ElSubMenu v-if="item.children" :index="item.key" :aria-label="item.label" tabindex="0">
      <template #title>
        <ElIcon class="admin-nav-icon"><Folder /></ElIcon>
        <span class="admin-nav-label" :title="item.label">{{ item.label }}</span>
      </template>
      <AdminMenuItems :items="item.children" :active-key="activeKey" />
    </ElSubMenu>
    <ElMenuItem v-else :index="item.key" :aria-label="item.label" tabindex="0"
      :aria-current="activeKey === item.key ? 'page' : undefined">
      <ElIcon v-if="item.icon" class="admin-nav-icon"><component :is="item.icon" /></ElIcon>
      <span v-else class="admin-nav-icon" aria-hidden="true">{{ item.symbol }}</span>
      <span class="admin-nav-label" :title="item.label">{{ item.label }}</span>
    </ElMenuItem>
  </template>
</template>

<script setup>
import { ElIcon, ElMenuItem, ElSubMenu } from 'element-plus'
import { Folder } from '@element-plus/icons-vue'

defineProps({ items: Array, activeKey: String })
</script>
