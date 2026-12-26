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
      <ProForm class="auth-form" @submit="submit">
        <p class="eyebrow">WELCOME BACK</p>
        <h2>欢迎回来</h2>
        <p>使用手机号和密码登录 SnapBuy。</p>
        <div class="auth-fields">
          <ProInput v-model="phone" label="手机号 / 登录账号" placeholder="请输入手机号" autocomplete="username" required />
          <ProInput v-model="password" label="登录密码" type="password" placeholder="请输入密码" autocomplete="current-password" required />
          <Feedback :message="message" :error="isError" />
          <ProButton type="submit" wide :loading="loading">登录 SnapBuy <span>→</span></ProButton>
        </div>
        <div class="auth-switch">还没有账号？ <RouterLink to="/register">创建账号</RouterLink></div>
      </ProForm>
    </section>
  </main>
</template>

<script setup>
import { ref } from 'vue'
import LightWaves from '../components/LightWaves.vue'
import { useRouter } from 'vue-router'
import ProInput from '../components/ProInput.vue'
import ProForm from '../components/ProForm.vue'
import ProButton from '../components/ProButton.vue'
import Feedback from '../components/Feedback.vue'
import { api } from '../services/api'
import { setSession } from '../stores/auth'

const phone = ref('')
const password = ref('')
const message = ref('')
const isError = ref(false)
const loading = ref(false)
const router = useRouter()

async function submit() {
  loading.value = true
  message.value = ''
  try {
    const result = await api('/auth/login', { phone: phone.value, password: password.value })
    setSession(result)
    await router.replace(result.user.role === 'ADMIN' ? '/admin' : (history.state?.redirect || '/user'))
  } catch (error) {
    isError.value = true
    message.value = error.message
  } finally { loading.value = false }
}
</script>
