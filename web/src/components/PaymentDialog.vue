<template>
  <ProModal :open="open" :busy="busy" title="确认模拟支付" compact @close="leave">
    <div class="order-detail">
      <template v-if="row">
        <strong>{{ row.productName }} × {{ row.quantity }}</strong>
        <p>收款方：{{ row.sellerName }}</p>
        <p>商品金额 ¥{{ money(row.amount) }}　积分抵扣 ¥{{ money(row.pointsDiscount) }}　优惠券 ¥{{ money(row.couponDiscount) }}</p>
        <p>模拟应付 <strong>¥{{ money(row.payable) }}</strong></p>
        <p>{{ seconds ? '库存已预留，剩余 ' + countdown : '到期处理中' }}</p>
        <p>支付号：{{ row.id }}</p>
      </template>
      <Feedback :message="error" error />
      <div class="admin-toolbar-actions">
        <ProButton v-if="unknown || !seconds" :loading="busy" @click="run('status')">查询支付结果</ProButton>
        <template v-else-if="row">
          <ProButton :loading="busy" @click="run('pay')">确认模拟支付</ProButton>
          <ProButton tone="secondary" :disabled="busy" @click="run('cancel')">取消订单</ProButton>
        </template>
      </div>
      <p class="safe-note">关闭窗口不会取消订单，可在「我的订单」的「待支付」中继续处理。模拟支付不会扣除真实款项。</p>
    </div>
  </ProModal>
</template>

<script setup>
import { computed, ref, onScopeDispose } from 'vue'
import { money } from '@/utils/format'
import * as payments from '@/api/user/payment'
import useUserStore from '@/store/modules/user'
import ProModal from './ProModal.vue'
import Feedback from './Feedback.vue'
import ProButton from './ProButton.vue'

const emit = defineEmits(['finish', 'leave'])
const store = useUserStore()
const open = ref(false)
const busy = ref(false)
const row = ref(null)
const unknown = ref(false)
const error = ref('')
const seconds = ref(0)
const countdown = computed(() => Math.floor(seconds.value / 60) + ':' + String(seconds.value % 60).padStart(2, '0'))
let lookup
let deadline
let timer
let active = true
const owner = store.user?.id
const key = 'snapbuy.payment.lookup.' + owner

function stop() {
  clearInterval(timer)
  open.value = false
}

function leave() {
  // 预留失败或交易结束时已主动关闭，忽略弹窗退场后的关闭回调。
  if (!open.value) return
  stop()
  emit('leave')
}

function accept(result) {
  if (!active || owner !== store.user?.id) return
  row.value = result
  lookup = { id: result.id }
  unknown.value = false
  error.value = ''
  store.updateUser({ ...store.user, points: result.pointsBalance })
  sessionStorage.removeItem(key)
  if (result.status !== 1) {
    stop()
    emit('finish', result)
    return
  }
  deadline = performance.now() + result.expiresAt - result.serverTime
  seconds.value = Math.max(0, Math.ceil((deadline - performance.now()) / 1000))
  clearInterval(timer)
  timer = setInterval(() => {
    seconds.value = Math.max(0, Math.ceil((deadline - performance.now()) / 1000))
    if (!seconds.value && !unknown.value && !busy.value) run('status')
  }, 1000)
}

async function run(action, payload) {
  if (busy.value || !active || (action === 'pay' && !seconds.value)) return
  busy.value = true
  try {
    if (action !== 'status') sessionStorage.setItem(key, JSON.stringify(lookup))
    accept(await payments[action](action === 'reserve' ? payload : action === 'status' ? lookup : row.value.id))
  } catch (e) {
    if (!active || owner !== store.user?.id || store.signingOut) return
    if (action === 'reserve' && e.status === 400) {
      sessionStorage.removeItem(key)
      stop()
      throw e
    }
    if (action !== 'status') {
      try {
        accept(await payments.status(lookup))
        if (open.value) error.value = e.message
        return
      } catch { /* 仅允许继续查单 */ }
    }
    unknown.value = true
    error.value = '结果待确认，请查询支付结果。' + e.message
  } finally {
    busy.value = false
  }
}

async function start(payload) {
  row.value = null
  error.value = ''
  unknown.value = false
  open.value = true
  const previous = sessionStorage.getItem(key)
  if (previous) {
    lookup = JSON.parse(previous)
    return run('status')
  }
  lookup = { requestId: crypto.randomUUID?.() || Date.now() + '-' + Math.random() }
  await run('reserve', { ...payload, ...lookup })
}

function resume(id) {
  row.value = null
  error.value = ''
  open.value = true
  lookup = { id }
  return run('status')
}

function recover() {
  const previous = sessionStorage.getItem(key)
  if (!previous) return
  lookup = JSON.parse(previous)
  open.value = true
  return run('status')
}

onScopeDispose(() => {
  active = false
  stop()
})
defineExpose({ open, start, resume, recover })
</script>
