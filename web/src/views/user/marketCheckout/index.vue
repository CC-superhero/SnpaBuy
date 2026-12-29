<template>
  <div>
    <p class="eyebrow">COMMUNITY PURCHASE</p>
    <h1 class="page-title">确认购买在售商品</h1>
    <div class="profile-toolbar checkout-toolbar">
      <ProButton tone="secondary" :disabled="submitting" @click="goBack">← 返回</ProButton>
      <p class="page-subtitle">支付成功后商品将转入你的仓库，卖家会收到站内信，不会扣除真实款项。</p>
    </div>
    <Feedback :message="error" :error="Boolean(error)" />
    <section v-if="(loading || item) && !done" class="checkout-layout market-checkout" :aria-busy="loading">
      <div class="content-card checkout-product">
        <ProfileImage v-if="item" :src="item.imageUrl" :alt="item.productName" />
        <div v-if="item">
          <span class="pill pill-purple">用户上架</span>
          <h2>{{ item.productName }}</h2>
          <p>上架用户：{{ item.sellerNickname }} · 当前在售 {{ item.quantity }} 件</p>
          <div class="checkout-price">¥{{ money(item.listingPrice) }}</div>
        </div>
      </div>
      <div class="content-card">
        <h2 class="listing-title">模拟购买确认</h2>
        <p class="seller-recipient">
          收款对象：
          <strong>{{ item?.sellerNickname ?? '—' }}</strong>
          （上架商品的用户）
        </p>
        <p class="seller-note">付款对象为该商品的上架用户。当前仅展示模拟付款，不会扣除真实款项。</p>
        <div class="quantity-stepper">
          <ProButton
            tone="secondary"
            aria-label="减少数量"
            :disabled="loading || submitting || count <= 1"
            @click="quantity = count - 1"
          >
            −
          </ProButton>
          <ProInput
            v-model="quantity"
            label="购买数量"
            type="number"
            min="1"
            step="1"
            :max="item?.quantity"
            :disabled="loading || submitting"
          />
          <ProButton
            tone="secondary"
            aria-label="增加数量"
            :disabled="loading || submitting || count >= item?.quantity"
            @click="quantity = count + 1"
          >
            ＋
          </ProButton>
        </div>
        <Feedback v-if="item" :message="quantityError" error />
        <div v-if="item" class="checkout-summary">
          <div class="summary-row">
            <span>商品单价</span>
            <strong>¥{{ money(item.listingPrice) }}</strong>
          </div>
          <div class="summary-row">
            <span>收款用户</span>
            <strong>{{ item.sellerNickname }}</strong>
          </div>
          <div class="summary-row summary-total">
            <span>模拟付款给 {{ item.sellerNickname }}</span>
            <strong>{{ quantityError ? '—' : '¥' + total }}</strong>
          </div>
        </div>
        <ProButton wide :loading="submitting" :disabled="!item || Boolean(quantityError)" @click="confirm">
          预留库存并前往支付
        </ProButton>
      </div>
    </section>
    <section v-if="done" class="market-success">
      <div class="success-mark">✓</div>
      <p class="eyebrow">ITEM TRANSFERRED</p>
      <h2>购买确认完成</h2>
      <p class="page-subtitle">
        {{ item.quantity }} 件「{{ item.productName }}」已经进入你的已购买仓库，卖家已收到站内信通知。
      </p>
      <ProButton v-if="userStore.can('member:Warehouse')" to="/user/warehouse">查看我的仓库 →</ProButton>
    </section>
    <div v-if="!item && !loading" class="empty-state">
      该商品暂不可购买。
      <RouterLink to="/user/market">返回闲置好物</RouterLink>
    </div>
    <PaymentDialog ref="dialog" @finish="finish" @leave="router.push(userStore.paymentPage)" />
  </div>
</template>

<script setup>
import { useUserPage } from '@/composables/useUserPage'
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRouter, RouterLink } from 'vue-router'
import { getMarketItem } from '@/api/user/product'
import useUserStore from '@/store/modules/user'
import PaymentDialog from '@/components/PaymentDialog.vue'
import { money } from '@/utils/format'
import ProfileImage from '@/components/ProfileImage.vue'
import ProInput from '@/components/ProInput.vue'
import ProButton from '@/components/ProButton.vue'
import Feedback from '@/components/Feedback.vue'

defineOptions({ name: 'MarketCheckout' })

const inventoryId = history.state?.productId
const item = ref(null)
const { loading, invalidate } = useUserPage()
const submitting = ref(false)
const dialog = ref(null)
const done = ref(false)
const error = ref('')
const router = useRouter()
const userStore = useUserStore()
const quantity = ref(1)
const count = computed(() => Number(quantity.value))
const quantityError = computed(() => {
  if (!Number.isInteger(count.value) || count.value < 1) return '购买数量必须是正整数'
  if (count.value > item.value.quantity) return '超过当前库存，最多可购买 ' + item.value.quantity + ' 件'
  return ''
})
const total = computed(() => money((Math.round(item.value.listingPrice * 100) * count.value) / 100))
let timer,
  version = 0

function goBack() {
  if (history.state?.back?.startsWith('/user/market')) router.back()
  else router.replace('/user/market')
}

async function refreshStock() {
  // 预留会改变挂单库存和更新时间，支付期间以预留单为准。
  if (submitting.value || dialog.value?.open || done.value) return
  const requestVersion = ++version
  try {
    const current = await getMarketItem(inventoryId)
    if (requestVersion !== version) return
    if (current.id !== inventoryId) {
      item.value = null
      error.value = '商品信息不匹配，请返回列表重新选择。'
      return
    }
    if (!item.value) error.value = ''
    else if (item.value.updatedAt !== current.updatedAt) error.value = '商品信息已更新，请重新核对数量和金额。'
    item.value = current
  } catch (e) {
    if (requestVersion !== version) return
    if (e.status === 400 || e.status === 404) item.value = null
    error.value = e.message
  } finally {
    if (requestVersion === version) loading.value = false
  }
}

function refreshVisible() {
  if (!document.hidden && inventoryId) refreshStock()
}

onMounted(() => {
  if (!inventoryId) return router.replace('/user/market')
  refreshStock()
  timer = setInterval(refreshVisible, 5000)
  document.addEventListener('visibilitychange', refreshVisible)
})

onUnmounted(() => {
  version++
  clearInterval(timer)
  document.removeEventListener('visibilitychange', refreshVisible)
})

async function confirm() {
  if (submitting.value || done.value || item.value?.id !== inventoryId || quantityError.value) return
  version++
  submitting.value = true
  error.value = ''
  try {
    await dialog.value.start({
      orderType: 2,
      targetId: inventoryId,
      expectedPrice: item.value.listingPrice,
      expectedUpdatedAt: item.value.updatedAt,
      quantity: count.value
    })
  } catch (e) {
    error.value = e.message
  } finally {
    submitting.value = false
  }
  await refreshStock()
}

function finish(result) {
  invalidate()
  if (result.status !== 2) {
    router.push(userStore.paymentPage)
    return
  }
  done.value = true
  item.value = result
  clearInterval(timer)
  window.dispatchEvent(new CustomEvent('snapbuy:immediate-notice', {
    detail: { title: '购买完成', content: result.quantity + ' 件「' + result.productName + '」已进入你的已购买仓库。' }
  }))
}
</script>
