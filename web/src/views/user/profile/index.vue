<template>
  <div>
    <p class="eyebrow">MY PROFILE</p>
    <h1 class="page-title">个人资料</h1>
    <div class="profile-toolbar">
      <ProButton tone="secondary" @click="goBack">← 返回</ProButton>
      <p class="page-subtitle">手机号用于登录，昵称可重复。</p>
    </div>
    <Feedback v-if="!loading && !form.phone" :message="message" error />
    <section v-else class="content-card profile-card" :aria-busy="loading" :inert="loading">
      <div class="profile-heading">
        <div class="profile-avatar">
          <ProfileImage :src="form.avatarUrl" :fallback="form.nickname?.slice(0, 1) || '我'" alt="头像" />
        </div>
        <div>
          <h2>{{ form.nickname || 'SnapBuy 用户' }}</h2>
          <p>
            专属邀请码：
            <strong>{{ form.inviteCode || '—' }}</strong>
            · 手机号 {{ form.phone || '—' }}
          </p>
        </div>
      </div>
      <ProForm :model="form" class="profile-grid" @submit="save">
        <ProInput v-model="form.nickname" prop="nickname" label="汉字昵称" placeholder="昵称可以重复" required />
        <ProInput :model-value="form.phone" label="登录手机号" disabled />
        <ProInput v-model="form.fullName" label="姓名" placeholder="选填" />
        <ProInput v-model="form.address" label="收货地址" placeholder="选填" />
        <ProInput v-model="form.bankCard" label="银行卡信息" placeholder="选填" />
        <ProInput v-model="form.idCard" label="身份证号" placeholder="选填" />
        <ProImageUpload
          v-for="(label, field) in profileImages"
          :key="field"
          compact
          :label="label"
          :image-url="form[field]"
          @select="form[field] = $event"
          @error="imageError"
        />
        <div class="profile-submit">
          <Feedback :message="message" :error="isError" />
          <ProButton type="submit" :loading="saving">保存资料</ProButton>
        </div>
      </ProForm>
    </section>
  </div>
</template>

<script setup>
import { useUserPage } from '@/composables/useUserPage'
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import useUserStore from '@/store/modules/user'
import { getProfile, updateProfile } from '@/api/user/profile'
import { profileImages } from '@/utils/profile'
import { notify } from '@/plugins/notify'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'
import ProButton from '@/components/ProButton.vue'
import Feedback from '@/components/Feedback.vue'
import ProfileImage from '@/components/ProfileImage.vue'
import ProImageUpload from '@/components/ProImageUpload.vue'

defineOptions({ name: 'Profile' })

const userStore = useUserStore()

const router = useRouter()

function goBack() {
  if (window.history.state?.back) router.back()
  else router.replace('/user')
}
const form = reactive({
  nickname: '',
  phone: '',
  inviteCode: '',
  fullName: '',
  address: '',
  bankCard: '',
  wechatCode: '',
  alipayCode: '',
  avatarUrl: '',
  idCard: ''
})
const saving = ref(false)
const message = ref('')
const isError = ref(false)
const { loading } = useUserPage()

onMounted(async () => {
  try {
    Object.assign(form, await getProfile())
  } catch (e) {
    isError.value = true
    message.value = e.message
  } finally {
    loading.value = false
  }
})

async function save() {
  saving.value = true
  message.value = ''
  isError.value = false
  try {
    const result = await updateProfile(form)
    Object.assign(form, result)
    userStore.updateUser(result)
    notify('资料已保存。')
  } catch (e) {
    isError.value = true
    message.value = e.message
  } finally {
    saving.value = false
  }
}

function imageError(error) {
  message.value = error
  isError.value = Boolean(error)
}
</script>
