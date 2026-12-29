<template>
  <Feedback :message="error" :error="Boolean(error)" />
  <section class="admin-panel">
    <div class="admin-panel-head">
      <div>
        <h2>业务比例与优惠券</h2>
        <p>变更后对后续抢购、邀请奖励和发券生效。</p>
      </div>
    </div>
    <ProForm :model="settings" class="admin-form-grid config-grid" @submit="submitForm">
      <ProInput
        v-model="settings.purchasePointsPerYuan" prop="purchasePointsPerYuan" required
        label="抢购积分（每消费 1 元）"
        type="number"
        min="0.01"
        step="0.01"
      />
      <ProInput
        v-model="settings.invitePointsPerYuan" prop="invitePointsPerYuan" required
        label="邀请积分（每消费 1 元）"
        type="number"
        min="0"
        step="0.01"
      />
      <ProInput v-model="settings.couponAmount" prop="couponAmount" required label="优惠券默认面额（元）" type="number" min="0.01" step="0.01" />
      <div class="config-note">优惠券长期有效，每单最多一张，可以叠加积分。{{ couponRule }}。</div>
      <ProButton v-if="userStore.can('settings:update')" type="submit" :loading="saving">保存设置</ProButton>
    </ProForm>
  </section>
</template>

<script setup>
import useUserStore from '@/store/modules/user'
const userStore = useUserStore()
import { onMounted, reactive, ref } from 'vue'
import { getSettings, updateSettings } from '@/api/admin/settings'
import { couponRule } from '@/utils/couponRule'
import { notify } from '@/plugins/notify'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'
import ProButton from '@/components/ProButton.vue'
import Feedback from '@/components/Feedback.vue'

defineOptions({ name: 'AdminSettings' })

const saving = ref(false)
const error = ref('')
const settings = reactive({ purchasePointsPerYuan: 10, invitePointsPerYuan: 0.01, couponAmount: 50 })

onMounted(async () => {
  try {
    Object.assign(settings, await getSettings())
  } catch (e) {
    error.value = e.message
  }
})

async function submitForm() {
  if (!userStore.can('settings:update')) return
  saving.value = true
  error.value = ''
  try {
    const result = await updateSettings({
      purchasePointsPerYuan: Number(settings.purchasePointsPerYuan),
      invitePointsPerYuan: Number(settings.invitePointsPerYuan),
      couponAmount: Number(settings.couponAmount)
    })
    Object.assign(settings, result)
    notify('业务设置已保存。')
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>
