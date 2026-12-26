<template>
  <main class="auth-page">
    <section class="auth-visual">
      <LightWaves />
      <RouterLink class="brand" to="/login"><span class="brand-mark">S</span>SnapBuy</RouterLink>
      <div class="auth-visual-copy">
        <div class="hero-kicker"><span class="live-dot"></span> YOUR NEXT GOOD FIND</div>
        <h1>加入抢购，<br /><span>好物由你发现。</span></h1>
        <p>注册后即可获得专属邀请码，邀请好友一起参与限时抢购，还能享受积分奖励。</p>
      </div>
      <div class="auth-points"><span>✦ 手机号作为唯一账号</span><span>✦ 昵称可以重复</span><span>✦ 个人资料可后续填写</span></div>
    </section>
    <section class="auth-form-wrap">
      <ProForm class="auth-form" @submit="submit">
        <p class="eyebrow">CREATE ACCOUNT</p>
        <h2>创建你的账号</h2>
        <p>标有 * 的内容为必填。邀请码来自尚未封禁的 SnapBuy 用户。</p>
        <div class="auth-fields">
          <div class="auth-row">
            <ProInput v-model="form.phone" label="手机号 / 登录账号" placeholder="请输入手机号" required />
            <ProInput v-model="form.verificationCode" label="短信验证码" placeholder="123456" required />
          </div>
          <div class="auth-row">
            <ProInput v-model="form.password" label="设置密码" type="password" placeholder="至少 6 位" autocomplete="new-password" required />
            <ProInput v-model="form.nickname" label="汉字昵称" placeholder="可与其他用户重名" required />
          </div>
          <ProInput v-model="form.inviteCode" label="邀请码" placeholder="填写邀请人的专属邀请码" required />
          <details class="optional-fields">
            <summary>补充个人资料（选填）</summary>
            <div class="auth-fields optional-grid">
              <div class="auth-row">
                <ProInput v-model="form.fullName" label="姓名" placeholder="姓名" />
                <ProInput v-model="form.address" label="收货地址" placeholder="收货地址" />
              </div>
              <ProInput v-model="form.bankCard" label="银行卡信息" placeholder="银行卡信息" />
              <ProInput v-model="form.idCard" label="身份证号" placeholder="身份证号" />
              <ProImageUpload v-for="(label, field) in profileImages" :key="field" compact :label="label"
                :image-url="form[field]" @select="form[field] = $event" @error="imageError" />
            </div>
          </details>
          <Feedback :message="message" :error="isError" />
          <ProButton type="submit" wide :loading="loading">注册并进入 SnapBuy <span>→</span></ProButton>
        </div>
        <div class="auth-switch">已经有账号？ <RouterLink to="/login">返回登录</RouterLink></div>
        <div class="dev-hint">当前短信验证码固定为 123456，后续接入短信服务时可替换。</div>
      </ProForm>
    </section>
  </main>
</template>

<script setup>
import LightWaves from '../components/LightWaves.vue'
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import ProInput from '../components/ProInput.vue'
import ProForm from '../components/ProForm.vue'
import ProButton from '../components/ProButton.vue'
import Feedback from '../components/Feedback.vue'
import { api, sendProfile, profileImages } from '../services/api'
import ProImageUpload from '../components/ProImageUpload.vue'
import { setSession } from '../stores/auth'

const form = reactive({ phone: '', verificationCode: '123456', password: '', nickname: '', inviteCode: '', fullName: '', address: '', bankCard: '', wechatCode: '', alipayCode: '', avatarUrl: '', idCard: '' })
const message = ref('')
const isError = ref(false)
const loading = ref(false)
const router = useRouter()

async function submit() {
  loading.value = true
  message.value = ''
  try {
    const result = await api('/auth/register', sendProfile(form))
    setSession(result)
    router.push('/user')
  } catch (error) {
    isError.value = true
    message.value = error.message
  } finally { loading.value = false }
}
function imageError(error) { message.value = error; isError.value = Boolean(error) }
</script>
