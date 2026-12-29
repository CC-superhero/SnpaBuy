<template>
  <section class="admin-panel">
    <ElEmpty description="暂无可用菜单">
      <ProButton v-if="store.access?.userAccess" @click="$router.replace('/user')">返回用户端</ProButton>
    </ElEmpty>
  </section>
</template>

<script setup>
import { ElEmpty } from 'element-plus'
import ProButton from '@/components/ProButton.vue'
import useUserStore from '@/store/modules/user'
const store = useUserStore()
</script>
