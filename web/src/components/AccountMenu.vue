<template>
  <div class="profile-pill">
    <span class="avatar">
      <ProfileImage :src="userStore.user?.avatarUrl" :fallback="userStore.user?.nickname?.slice(0, 1) || '我'" alt="头像" />
    </span>
    <span class="profile-meta">
      <strong>{{ userStore.user?.nickname }}</strong>
      <RouterLink v-if="userStore.can('member:Assets')" to="/user/assets">{{ Number(userStore.user?.points || 0).toLocaleString() }} 积分</RouterLink>
      <ProButton tone="plain" class="invite-copy" title="点击复制邀请码" @click="copyInvite">邀请码 {{ userStore.user?.inviteCode }} <span>复制</span></ProButton>
    </span>
    <ProDropdown class="account-menu" trigger-class="profile-pill" label="系统管理">
      <template #trigger><span>系统管理</span></template>
      <ElDropdownItem class="invite-option" @click="copyInvite">
        <span>专属邀请码 <strong>{{ userStore.user?.inviteCode }}</strong></span>复制
      </ElDropdownItem>
      <ElDropdownItem v-if="userStore.can('member:Product')" @click="router.push('/user/products')">商品列表</ElDropdownItem>
      <ElDropdownItem v-if="userStore.can('member:Warehouse')" @click="router.push('/user/warehouse')">我的仓库</ElDropdownItem>
      <ElDropdownItem v-if="userStore.can('member:Profile')" @click="router.push('/user/profile')">个人资料</ElDropdownItem>
      <ElDropdownItem v-if="userStore.can('member:Assets')" @click="router.push('/user/assets')">积分优惠券</ElDropdownItem>
      <ElDropdownItem v-if="userStore.can('member:Message')" @click="router.push('/user/messages')">站内信</ElDropdownItem>
      <ElDropdownItem v-if="!userStore.can('member:Order')" @click="router.push(userStore.paymentPage)">待支付</ElDropdownItem>
      <ElDropdownItem class="logout-option" divided @click="logout">退出登录</ElDropdownItem>
    </ProDropdown>
  </div>
</template>

<script setup>
import { signOut } from '@/api/login'
import { useRouter } from 'vue-router'
import { ElDropdownItem } from 'element-plus'
import useUserStore from '@/store/modules/user'
import { confirmAction, notify } from '@/plugins/notify'
import ProButton from './ProButton.vue'
import ProDropdown from './ProDropdown.vue'
import ProfileImage from './ProfileImage.vue'

const userStore = useUserStore()
const router = useRouter()
async function copyInvite() {
  const code = userStore.user.inviteCode
  try {
    await navigator.clipboard.writeText(code)
    notify('邀请码已复制')
  } catch {
    notify('无法自动复制，请手动复制：' + code, 'warning')
  }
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
