<template>
  <div>
    <p class="eyebrow">MY PROFILE</p>
    <h1 class="page-title">个人资料</h1>
    <div class="profile-toolbar">
      <ProButton tone="secondary" @click="goBack">← 返回</ProButton>
      <p class="page-subtitle">手机号用于登录，昵称可重复。</p>
    </div>
    <ProLoading v-if="loading" />
    <Feedback v-else-if="!form.phone" :message="message" error />
    <section v-else class="content-card profile-card">
      <div class="profile-heading">
        <div class="profile-avatar"><ProfileImage :src="form.avatarUrl" :fallback="form.nickname?.slice(0, 1) || '我'" alt="头像" /></div>
        <div><h2>{{ form.nickname || 'SnapBuy 用户' }}</h2><p>专属邀请码：<strong>{{ form.inviteCode || '—' }}</strong> · 手机号 {{ form.phone || '—' }}</p></div>
      </div>
      <ProForm class="profile-grid" @submit="save">
        <ProInput v-model="form.nickname" label="汉字昵称" placeholder="昵称可以重复" required />
        <ProInput :model-value="form.phone" label="登录手机号" disabled />
        <ProInput v-model="form.fullName" label="姓名" placeholder="选填" />
        <ProInput v-model="form.address" label="收货地址" placeholder="选填" />
        <ProInput v-model="form.bankCard" label="银行卡信息" placeholder="选填" />
        <ProInput v-model="form.idCard" label="身份证号" placeholder="选填" />
        <ProImageUpload v-for="(label, field) in profileImages" :key="field" compact :label="label"
          :image-url="form[field]" @select="form[field] = $event" @error="imageError" />
        <div class="profile-submit"><Feedback :message="message" :error="isError" /><ProButton type="submit" :loading="saving">保存资料</ProButton></div>
      </ProForm>
    </section>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { api, sendProfile, profileImages } from '../../services/api'
import { notify } from '../../services/notify'
import { useRouter } from 'vue-router'
import { updateUser } from '../../stores/auth'
import ProInput from '../../components/ProInput.vue'
import ProForm from '../../components/ProForm.vue'
import ProButton from '../../components/ProButton.vue'
import ProLoading from '../../components/ProLoading.vue'
import Feedback from '../../components/Feedback.vue'
import ProfileImage from '../../components/ProfileImage.vue'
import ProImageUpload from '../../components/ProImageUpload.vue'

const router = useRouter()
function goBack() {
  if (window.history.state?.back) router.back()
  else router.replace('/user')
}
const form = reactive({ nickname: '', phone: '', inviteCode: '', fullName: '', address: '', bankCard: '', wechatCode: '', alipayCode: '', avatarUrl: '', idCard: '' })
const saving = ref(false)
const message = ref('')
const isError = ref(false)
const loading = ref(true)
onMounted(async () => {
  try { Object.assign(form, await api('/user/profile')) } catch (e) { isError.value = true; message.value = e.message }
  finally { loading.value = false }
})
async function save() {
  saving.value = true; message.value = ''; isError.value = false
  try {
    const result = await api('/user/profile/update', sendProfile(form))
    Object.assign(form, result); updateUser(result); notify('资料已保存。')
  } catch (e) { isError.value = true; message.value = e.message }
  finally { saving.value = false }
}
function imageError(error) { message.value = error; isError.value = Boolean(error) }
</script>

<style scoped>
.profile-card { margin-top: 22px; }
.profile-heading { display: flex; align-items: center; gap: 14px; padding-bottom: 19px; border-bottom: 1px solid var(--line); }
.profile-avatar { width: 55px; height: 55px; display: grid; place-items: center; border-radius: 18px; color: var(--accent-dark); background: var(--accent-soft); font-size: 22px; font-weight: 800; }
.profile-heading h2 { margin: 0 0 5px; font-size: 17px; }
.profile-heading p { margin: 0; color: var(--muted); font-size: 10px; }
.profile-heading strong { color: var(--accent-dark); letter-spacing: 1px; }
.profile-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; padding-top: 20px; }
.profile-submit { grid-column: 1/-1; display: flex; align-items: center; justify-content: space-between; gap: 14px; }
@media (max-width: 650px) { .profile-grid { grid-template-columns: 1fr; } }
</style>
