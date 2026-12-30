<template>
  <main class="auth-page">
    <section class="auth-visual">
      <LightWaves />
      <RouterLink class="brand" to="/login"><span class="brand-mark">S</span>SnapBuy</RouterLink>
      <div class="auth-visual-copy">
        <div class="hero-kicker"><span class="live-dot"></span> GOOD THINGS, RIGHT ON TIME</div>
        <h1>喜欢的好物，<br /><span>准时开抢。</span></h1>
        <p>每天精选限时好物，抢到的商品都在你的专属仓库里。现在登录，看看今天有什么新惊喜。</p>
      </div>
      <div class="auth-points"><span>✦ 每日限时上新</span><span>✦ 专属商品仓库</span><span>✦ 邀请积分奖励</span></div>
    </section>
    <section class="auth-form-wrap">
      <ProForm class="auth-form login-card" :model="form" :rules="rules" @submit="submitForm">
        <p class="eyebrow">WELCOME BACK</p>
        <h2>欢迎回来</h2>
        <p>使用手机号和密码登录 SnapBuy。</p>
        <div class="auth-fields">
          <ProInput v-model="form.phone" prop="phone" label="手机号 / 登录账号" placeholder="请输入手机号"
            autocomplete="username" clearable />
          <ProInput v-model="form.password" prop="password" label="登录密码" type="password"
            placeholder="请输入密码" autocomplete="current-password" />
          <Feedback :message="message || userStore.loginMessage" error closable @close="clearMessage" />
          <ProButton type="submit" wide :loading="loading">{{ loading ? '登录中…' : '登录 SnapBuy →' }}</ProButton>
        </div>
        <div class="auth-switch">还没有账号？ <RouterLink to="/register">创建账号</RouterLink></div>
      </ProForm>
    </section>
  </main>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import LightWaves from '@/components/LightWaves.vue'
import useUserStore from '@/store/modules/user'
import { login } from '@/api/login'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'
import ProButton from '@/components/ProButton.vue'
import Feedback from '@/components/Feedback.vue'

defineOptions({ name: 'Login' })

const userStore = useUserStore()
const router = useRouter()
const form = reactive({ phone: '', password: '' })
const rules = {
  phone: [{ required: true, whitespace: true, message: '请输入登录账号', trigger: 'blur' }],
  password: [{ required: true, whitespace: true, message: '请输入密码', trigger: 'blur' }]
}
const message = ref('')
const loading = ref(false)

function clearMessage() {
  message.value = ''
  userStore.loginMessage = ''
}

async function submitForm() {
  if (loading.value) return
  loading.value = true
  clearMessage()
  try {
    const result = await login({ ...form })
    userStore.setSession(result)
    await router.replace(userStore.home)
  } catch (error) {
    message.value = error.message
  } finally {
    loading.value = false
  }
}
</script>
