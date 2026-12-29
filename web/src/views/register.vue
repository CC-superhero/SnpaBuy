<template>
  <main class="auth-screen">
    <ProForm
      ref="registerRef"
      class="auth-card register-card"
      :model="form"
      :rules="rules"
      size="large"
      @submit="submitForm"
    >
      <h1>SnapBuy 账号注册</h1>
      <div class="auth-fields">
        <ProInput
          v-model="form.phone"
          prop="phone"
          :prefix-icon="Cellphone"
          label="手机号 / 登录账号"
          type="tel"
          placeholder="请输入手机号"
          autocomplete="tel"
          :disabled="sending"
        />
        <div class="sms-code-row">
          <ProInput
            v-model="form.verificationCode"
            prop="verificationCode"
            :prefix-icon="Message"
            label="短信验证码"
            placeholder="请输入验证码"
            autocomplete="one-time-code"
          />
          <ProButton tone="secondary" :loading="sending" :disabled="loading || remaining > 0" @click="sendCode">
            {{ remaining ? remaining + ' 秒后重发' : '获取验证码' }}
          </ProButton>
        </div>
        <Feedback :message="smsMessage" :error="smsError" />
        <div class="auth-row">
          <ProInput
            v-model="form.password"
            prop="password"
            :prefix-icon="Lock"
            label="设置密码"
            type="password"
            placeholder="至少 6 位"
            autocomplete="new-password"
          />
          <ProInput
            v-model="form.nickname"
            prop="nickname"
            :prefix-icon="User"
            label="汉字昵称"
            placeholder="可与其他用户重名"
          />
        </div>
        <ProInput
          v-model="form.inviteCode"
          prop="inviteCode"
          :prefix-icon="Key"
          label="邀请码"
          placeholder="填写邀请人的专属邀请码"
        />
        <details class="optional-fields">
          <summary>补充个人资料（选填）</summary>
          <div class="auth-fields optional-grid">
            <div class="auth-row">
              <ProInput v-model="form.fullName" label="姓名" placeholder="姓名" />
              <ProInput v-model="form.address" label="收货地址" placeholder="收货地址" />
            </div>
            <ProInput v-model="form.bankCard" label="银行卡信息" placeholder="银行卡信息" />
            <ProInput v-model="form.idCard" label="身份证号" placeholder="身份证号" />
            <ProImageUpload
              v-for="(label, field) in profileImages"
              :key="field"
              compact
              :label="label"
              :image-url="form[field]"
              @select="form[field] = $event"
              @error="imageError"
            />
          </div>
        </details>
        <Feedback :message="message" :error="isError" />
        <ProButton type="submit" wide :loading="loading" :disabled="sending">
          {{ loading ? '注册中…' : '注册并登录' }}
        </ProButton>
      </div>
      <div class="auth-switch">
        已经有账号？
        <RouterLink to="/login">返回登录</RouterLink>
      </div>
    </ProForm>
  </main>
</template>

<script setup>
import { onBeforeUnmount, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import useUserStore from '@/store/modules/user'
import { register, sendVerificationCode } from '@/api/login'
import { profileImages } from '@/utils/profile'
import { Cellphone, Key, Lock, Message, User } from '@element-plus/icons-vue'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'
import ProButton from '@/components/ProButton.vue'
import Feedback from '@/components/Feedback.vue'
import ProImageUpload from '@/components/ProImageUpload.vue'

defineOptions({ name: 'Register' })

const userStore = useUserStore()
const registerRef = ref(null)
const rules = {
  phone: [{ required: true, pattern: /^1[3-9]\d{9}$/, message: '请输入正确的手机号', trigger: 'blur' }],
  verificationCode: [{ required: true, whitespace: true, message: '请输入短信验证码', trigger: ['blur', 'change'] }],
  password: [{ required: true, min: 6, whitespace: true, message: '密码至少需要 6 位', trigger: 'blur' }],
  nickname: [{ required: true, pattern: /^\p{Script=Han}{1,64}$/u, message: '请填写 1 至 64 个汉字', trigger: 'blur' }],
  inviteCode: [{ required: true, whitespace: true, message: '请输入邀请码', trigger: 'blur' }]
}

const form = reactive({
  phone: '',
  verificationCode: '',
  password: '',
  nickname: '',
  inviteCode: '',
  fullName: '',
  address: '',
  bankCard: '',
  wechatCode: '',
  alipayCode: '',
  avatarUrl: '',
  idCard: ''
})
const message = ref('')
const isError = ref(false)
const loading = ref(false)
const router = useRouter()
const sending = ref(false)
const smsMessage = ref('')
const smsError = ref(false)
const remaining = ref(0)
let timer
const request = new AbortController()

watch(
  () => form.phone,
  () => {
    clearInterval(timer)
    remaining.value = 0
    form.verificationCode = ''
    smsMessage.value = ''
  }
)

onBeforeUnmount(() => {
  clearInterval(timer)
  request.abort()
})

async function sendCode() {
  if (sending.value || remaining.value || loading.value) return
  if (!(await registerRef.value.validateField('phone'))) return
  sending.value = true
  smsMessage.value = ''
  smsError.value = false
  message.value = ''
  try {
    const result = await sendVerificationCode(form.phone, request.signal)
    if (request.signal.aborted) return
    form.verificationCode = result.developmentCode || ''
    smsMessage.value = result.developmentCode ? '本地测试：验证码已填入，未发送短信。' : '验证码已发送，请查收短信。'
    if (result.retryAfterSeconds) {
      const until = Date.now() + result.retryAfterSeconds * 1000
      remaining.value = result.retryAfterSeconds
      timer = setInterval(() => {
        remaining.value = Math.max(0, Math.ceil((until - Date.now()) / 1000))
        if (!remaining.value) clearInterval(timer)
      }, 1000)
    }
  } catch (error) {
    smsError.value = true
    smsMessage.value = error.message
  } finally {
    sending.value = false
  }
}

async function submitForm() {
  if (sending.value || loading.value) return
  loading.value = true
  message.value = ''
  try {
    const result = await register(form)
    userStore.setSession(result)
    await router.replace(userStore.home)
  } catch (error) {
    isError.value = true
    message.value = error.message
  } finally {
    loading.value = false
  }
}

function imageError(error) {
  message.value = error
  isError.value = Boolean(error)
}
</script>
