<template>
  <div class="profile-pill">
    <span class="avatar">
      <ProfileImage :src="auth.user?.avatarUrl" :fallback="auth.user?.nickname?.slice(0, 1) || '我'" alt="头像" />
    </span>
    <span class="profile-meta">
      <strong>{{ auth.user?.nickname }}</strong>
      <RouterLink to="/user/assets">{{ Number(auth.user?.points || 0).toLocaleString() }} 积分</RouterLink>
      <ProButton tone="plain" class="invite-copy" title="点击复制邀请码" @click="copyInvite">邀请码 {{ auth.user?.inviteCode }} <span>复制</span></ProButton>
    </span>
    <ProDropdown class="account-menu" trigger-class="profile-pill" label="系统管理">
      <template #trigger><span>系统管理</span></template>
      <ElDropdownItem class="invite-option" @click="copyInvite">
        <span>专属邀请码 <strong>{{ auth.user?.inviteCode }}</strong></span>复制
      </ElDropdownItem>
      <ElDropdownItem @click="router.push('/user/products')">商品列表</ElDropdownItem>
      <ElDropdownItem @click="router.push('/user/warehouse')">我的仓库</ElDropdownItem>
      <ElDropdownItem @click="router.push('/user/profile')">个人资料</ElDropdownItem>
      <ElDropdownItem @click="router.push('/user/assets')">积分优惠券</ElDropdownItem>
      <ElDropdownItem @click="router.push('/user/messages')">站内信</ElDropdownItem>
      <ElDropdownItem class="logout-option" divided @click="logout">退出登录</ElDropdownItem>
    </ProDropdown>
  </div>
</template>

<script setup>
import { ElDropdownItem } from 'element-plus'
import { notify } from '../services/notify'
import ProButton from './ProButton.vue'
import { useRouter } from 'vue-router'
import { auth, clearSession } from '../stores/auth'
import ProDropdown from './ProDropdown.vue'
import ProfileImage from './ProfileImage.vue'
const router = useRouter()
async function copyInvite() {
  const code = auth.user.inviteCode
  try {
    await navigator.clipboard.writeText(code)
    notify('邀请码已复制')
  } catch {
    notify('无法自动复制，请手动复制：' + code, 'warning')
  }
}
function logout() {
  clearSession()
  router.replace('/login')
}
</script>
