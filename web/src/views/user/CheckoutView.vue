<template>
  <div>
    <p class="eyebrow">FLASH SALE CHECKOUT</p>
    <h1 class="page-title">确认本次抢购</h1>
    <div v-if="!receipt" class="profile-toolbar checkout-toolbar">
      <ProButton tone="secondary" :disabled="submitting" @click="goBack">← 返回</ProButton>
    </div>
    <Feedback :message="error" :error="Boolean(error)" />
    <div v-if="receipt" class="success-panel">
      <div class="success-mark">✓</div><p class="eyebrow">ORDER CONFIRMED</p><h2>抢购成功，商品已经入库</h2>
      <div class="checkout-product success-product"><ProfileImage :src="receipt.imageUrl" :alt="receipt.productName" /><div><h2>{{ receipt.productName }}</h2><p>购买 {{ receipt.quantity }} 件，已进入你的已购买仓库。你可以随时查看库存。</p><div class="checkout-price">¥{{ money(receipt.originalPrice) }}</div></div></div>
      <div class="checkout-summary"><div class="summary-row"><span>模拟应付金额</span><strong>¥{{ money(receipt.simulatedPayable) }}</strong></div><div class="summary-row"><span>积分抵扣</span><strong>−¥{{ money(confirmedPointsDiscount) }}</strong></div><div class="summary-row"><span>优惠券抵扣</span><strong>−¥{{ money(confirmedCouponDiscount) }}</strong></div><div class="summary-row summary-total"><span>当前积分</span><strong>{{ Number(receipt.pointsBalance).toLocaleString() }} 积分</strong></div></div>
      <div class="success-actions"><RouterLink class="button button-primary" to="/user/warehouse">查看我的仓库 →</RouterLink><RouterLink class="button button-secondary" to="/user">继续逛逛</RouterLink></div>
    </div>
    <div v-else-if="loading || product" class="checkout-layout" :aria-busy="loading">
      <section class="content-card">
        <div v-if="product" class="checkout-product"><ProfileImage :src="product.imageUrl" :alt="product.name" /><div><span class="pill pill-orange">限时抢购</span><h2>{{ product.name }}</h2><p>{{ product.description }}</p><div class="checkout-price">¥{{ money(product.price) }} / 件</div><p>当前库存 {{ product.remainingQuantity }} 件</p></div></div>
        <div v-if="product" class="checkout-summary"><div class="summary-row"><span>抢购商品</span><strong>{{ product.name }}</strong></div><div class="summary-row"><span>购买数量</span><strong>{{ count }} 件</strong></div><div class="summary-row"><span>商品小计</span><strong>¥{{ money(totalPrice) }}</strong></div><div class="summary-row"><span>成交后积分奖励</span><strong>{{ validPreview ? '+' + reward + ' 积分' : '—' }}</strong></div><div class="summary-row"><span>支付方式</span><strong>模拟确认，不会扣除真实款项</strong></div></div>
      </section>
      <section class="content-card pay-card">
        <p class="eyebrow">PAYMENT PREVIEW</p><h2 class="pay-title">模拟支付</h2><p class="page-subtitle">选择可用积分或优惠券，确认后立即完成本次抢购。</p>
        <div class="checkout-fields" :inert="loading">
          <div class="quantity-stepper">
            <ProButton tone="secondary" aria-label="减少购买数量" :disabled="loading || submitting || count <= 1" @click="quantity = count - 1">−</ProButton>
            <ProInput v-model="quantity" label="购买数量" type="number" min="1" step="1" :max="product?.remainingQuantity" :disabled="loading || submitting" />
            <ProButton tone="secondary" aria-label="增加购买数量" :disabled="loading || submitting || count >= product?.remainingQuantity" @click="quantity = count + 1">＋</ProButton>
          </div>
          <p class="field-hint">最多可购买 {{ product?.remainingQuantity ?? '—' }} 件</p>
          <Feedback v-if="product && quantityError" :message="quantityError" error />
          <ProInput v-model="points" :disabled="loading" label="使用积分" type="number" min="0" :max="balance" step="0.01" :placeholder="`最多 ${balance} 积分`" @input="limitPoints" />
          <p class="field-hint">每 10 积分抵 1 元 · 余额 {{ balance.toLocaleString() }}</p>
          <ProSelect v-model="couponId" label="选择优惠券" :options="couponOptions" />
          <p class="field-hint">{{ couponRule }}，每单限用一张。</p>
        </div>
        <div v-if="product" class="checkout-summary">
          <div class="summary-row"><span>商品金额</span><strong>¥{{ money(totalPrice) }}</strong></div>
          <div class="summary-row"><span>积分抵扣</span><strong>−¥{{ money(pointsDiscount) }}</strong></div>
          <div class="summary-row"><span>优惠券抵扣</span><strong>−¥{{ money(couponDiscount) }}</strong></div>
          <div class="summary-row summary-total"><span>模拟应付</span><strong>{{ validPreview ? '¥' + money(payable) : '—' }}</strong></div>
        </div>
        <Feedback :message="pointsError" error />
        <ProButton wide :loading="submitting" :disabled="!canPurchase" @click="confirm">模拟支付并确认抢购</ProButton>
        <p class="safe-note">确认后商品会立即入库；此页面不连接支付机构，也不扣除真实款项。</p>
      </section>
    </div>
    <div v-else-if="!loading" class="empty-state">{{ error || '商品信息暂不可用。' }} <RouterLink to="/user">返回抢购</RouterLink></div>
  </div>
</template>

<script setup>
import ProfileImage from '../../components/ProfileImage.vue'
import { computed, onMounted, ref, watch } from 'vue'
import { useRouter, RouterLink } from 'vue-router'
import { api } from '../../services/api'
import { useSaleRefresh } from '../../services/useSaleRefresh'
import { couponRule, couponThresholdCents } from '../../services/couponRule'
import { auth, updateUser } from '../../stores/auth'
import ProInput from '../../components/ProInput.vue'
import ProSelect from '../../components/ProSelect.vue'
import ProButton from '../../components/ProButton.vue'
import Feedback from '../../components/Feedback.vue'
import { notify } from '../../services/notify'

const id = history.state?.productId
const router = useRouter()
function goBack() {
  if (['/user', '/user/products'].includes(history.state?.back)) router.back()
  else router.replace('/user/products')
}
const product = ref(null)
const coupons = ref([])
const settings = ref({ purchasePointsPerYuan: 10 })
const points = ref('0')
const quantity = ref(1)
const count = computed(() => Number(quantity.value))
const totalPrice = computed(() => cents(product.value?.price) * count.value / 100)
const quantityError = computed(() => {
  if (product.value?.saleStatus === 'SOLD_OUT') return '商品已售罄'
  if (product.value?.saleStatus === 'OFFLINE') return '商品已下架'
  if (product.value?.saleStatus !== 'ON_SALE') return '商品当前不在抢购时间内'
  if (!Number.isInteger(count.value) || count.value < 1) return '购买数量须为正整数'
  if (count.value > (product.value?.remainingQuantity || 0)) return `超过当前库存，最多可购买 ${product.value?.remainingQuantity || 0} 件`
  return ''
})
const balance = computed(() => Number(auth.user?.points || 0))
function limitPoints({ target }) {
  let next = Number(target.value)
  if (!Number.isFinite(next) || next < 0) next = 0
  const max = Math.min(balance.value, cents(totalPrice.value) * 10 / 100)
  if (next > max) {
    notify(`积分抵扣不能超过商品金额，最多可输入 ${max.toFixed(2)} 积分`, 'warning')
    next = max
    points.value = String(next)
  } else points.value = target.value
}
const couponId = ref('')
const loading = ref(true)
const submitting = ref(false)
const error = ref('')
const receipt = ref(null)
const confirmedPointsDiscount = ref(0)
const confirmedCouponDiscount = ref(0)
// 同一确认页重试沿用同一编号，响应丢失时由后端返回原成交结果。
const requestId = crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random()}`
const pointsDiscount = computed(() => Math.round(cents(points.value) / 10) / 100)
const eligibleCoupons = computed(() => coupons.value.filter(c => !c.used))
const couponOptions = computed(() => [{ value: '', label: '不使用优惠券' }, ...eligibleCoupons.value.map(c => ({ value: String(c.id), label: `¥${money(c.amount)} 抵扣券` }))])
const cents = value => Math.round(Number(value || 0) * 100)
const couponDiscount = computed(() => {
  const coupon = eligibleCoupons.value.find(c => String(c.id) === couponId.value)
  return cents(coupon?.amount) / 100
})
const payableCents = computed(() => cents(totalPrice.value) - cents(pointsDiscount.value) - cents(couponDiscount.value))
const overDiscount = computed(() => !quantityError.value && payableCents.value < 0)
const overDiscountMessage = '积分和优惠券抵扣合计不能超过商品金额'
watch(overDiscount, exceeded => { if (exceeded) notify(overDiscountMessage, 'warning') })
const pointsError = computed(() => {
  if (points.value && !/^\d+(\.\d{1,2})?$/.test(points.value)) return '请输入非负积分，最多保留两位小数'
  if (Number(points.value) > balance.value) return '可用积分不足'
  if (overDiscount.value) return overDiscountMessage
  if (couponId.value && payableCents.value <= couponThresholdCents) return couponRule
  return ''
})
const validPreview = computed(() => !pointsError.value && !quantityError.value)
const payable = computed(() => payableCents.value / 100)
const reward = computed(() => Math.round(cents(payable.value) * cents(settings.value.purchasePointsPerYuan) / 100) / 100)

onMounted(async () => {
  if (!id) return router.replace('/user/products')
  try {
    [product.value, coupons.value, settings.value] = await Promise.all([
      api('/products/detail', { id }), api('/user/coupons'), api('/user/settings'),
    ])
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
})

const canPurchase = computed(() => !!product.value && !submitting.value && !receipt.value && validPreview.value)

useSaleRefresh(() => !!product.value && !submitting.value && !receipt.value &&
  product.value.saleStatus !== 'SOLD_OUT', async signal => {
  try {
    const latest = await api('/products/detail', { id }, signal)
    if (signal.aborted) return
    product.value.remainingQuantity = latest.remainingQuantity
    product.value.saleStatus = latest.saleStatus
  } catch (e) {
    // 短暂断网保留当前选择，下一轮重试；商品被撤下则停止购买。
    if (!signal.aborted && e.status === 400) markOffline()
  }
}, () => 1000)

function markOffline() {
  // 下架提示由商品状态统一展示，重新上架时随状态一起消失。
  error.value = ''
  product.value.saleStatus = 'OFFLINE'
  product.value.remainingQuantity = 0
}

async function confirm() {
  if (!canPurchase.value) return
  submitting.value = true; error.value = ''
  confirmedPointsDiscount.value = pointsDiscount.value
  confirmedCouponDiscount.value = couponDiscount.value
  try {
    const result = await api('/user/products/purchase', { id: product.value.id, data: {
      requestId, expectedPrice: product.value.price, quantity: count.value,
      pointsToUse: Number(points.value || 0), couponId: couponId.value ? Number(couponId.value) : null,
    } })
    receipt.value = result
    updateUser({ ...auth.user, points: result.pointsBalance })
    window.dispatchEvent(new CustomEvent('snapbuy:immediate-notice', { detail: { title: '购买完成', content: `${result.quantity} 件「${result.productName}」已进入你的已购买仓库。` } }))
  } catch (e) {
    error.value = e.message
    if (e.status === 400) {
      try {
        product.value = await api('/products/detail', { id })
      } catch (refreshError) {
        if (refreshError.status === 400) markOffline()
        else error.value = refreshError.message + '，请稍后重试'
      }
    }
  }
  finally { submitting.value = false }
}
function money(value) { return Number(value || 0).toFixed(2) }
</script>

<style scoped>
.checkout-fields { display: grid; gap: 7px; margin-top: 20px; }
.field-hint, .safe-note { margin: 0; color: var(--muted); font-size: 10px; line-height: 1.7; }
.pay-title { margin: 0; font-size: 19px; }
.success-panel { max-width: 740px; margin: 22px auto 0; padding: 26px; border: 1px solid var(--line); border-radius: 22px; background: #fff; text-align: center; box-shadow: var(--shadow); }
.success-mark { width: 48px; height: 48px; display: grid; place-items: center; margin: 0 auto 13px; border-radius: 50%; color: #fff; background: var(--green); font-size: 23px; }
.success-panel h2 { margin: 0 0 22px; font-size: 22px; }
.success-product { max-width: 520px; margin: 0 auto; text-align: left; }
.success-actions { display: flex; justify-content: center; gap: 9px; margin-top: 18px; }
@media (max-width: 650px) { .success-panel { padding: 18px; } .success-actions { display: grid; } }
</style>
