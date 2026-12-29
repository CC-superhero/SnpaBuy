<template>
  <div class="account-page">
    <p class="eyebrow">MY REWARDS</p>
    <h1 class="page-title">积分与优惠券</h1>
    <p class="page-subtitle">抢购、邀请奖励和管理员发放的积分与优惠券都在这里。</p>
    <section class="asset-hero">
      <div>
        <span>当前可用积分</span>
        <strong>{{ Number(userStore.user?.points || 0).toLocaleString() }}</strong>
        <small>10 积分抵扣 1 元</small>
      </div>
      <div class="asset-spark">✦</div>
      <ProButton to="/user">去参加抢购 →</ProButton>
    </section>
    <div class="asset-columns" :aria-busy="loading">
      <section>
        <div class="section-heading compact-heading">
          <div>
            <h2>我的优惠券</h2>
            <p>{{ couponRule }} · 长期有效</p>
          </div>
        </div>
        <div v-if="coupons.length" class="coupon-list">
          <article v-for="coupon in coupons" :key="coupon.id" class="coupon-card" :class="{ used: coupon.used }">
            <div class="coupon-amount">
              <small>¥</small>
              {{ money(coupon.amount) }}
            </div>
            <div class="coupon-content">
              <strong>SnapBuy 抵扣券</strong>
              <span>{{ coupon.used ? '已使用' : '长期有效' }}</span>
            </div>
            <span class="pill" :class="coupon.used ? '' : 'pill-orange'">{{ coupon.used ? '已核销' : '可使用' }}</span>
          </article>
        </div>
        <div v-else-if="!pending && !error" class="empty-state">暂时没有优惠券。</div>
      </section>
      <section>
        <div class="section-heading compact-heading">
          <div>
            <h2>积分明细</h2>
            <p>每一笔积分变化都可以追溯。</p>
          </div>
        </div>
        <div v-if="ledger.length" class="data-list">
          <article v-for="row in ledger" :key="row.id" class="data-card">
            <div class="reward-icon">{{ row.changeAmount > 0 ? '↗' : '↘' }}</div>
            <div class="inventory-main">
              <h3>{{ label(row.changeType) }}</h3>
              <p>{{ row.memo || '积分变动' }} · {{ dateTime(row.createdAt) }}</p>
            </div>
            <strong class="ledger-amount" :class="{ positive: row.changeAmount > 0 }">
              {{ row.changeAmount > 0 ? '+' : '' }}{{ Number(row.changeAmount).toLocaleString() }}
            </strong>
          </article>
        </div>
        <div v-else-if="!pending && !error" class="empty-state">抢购或邀请好友后，积分明细会显示在这里。</div>
      </section>
    </div>
    <Feedback :message="error" :error="Boolean(error)" />
  </div>
</template>

<script setup>
import { useUserPage } from '@/composables/useUserPage'
import { onMounted, ref } from 'vue'
import ProButton from '@/components/ProButton.vue'
import useUserStore from '@/store/modules/user'
import { listCoupons, listPoints } from '@/api/user/profile'
import { refreshPoints } from '@/api/login'
import { dateTime, money } from '@/utils/format'
import { couponRule } from '@/utils/couponRule'
import Feedback from '@/components/Feedback.vue'

defineOptions({ name: 'Assets' })

const userStore = useUserStore()

const { loading, pending, cached, remember } = useUserPage('assets')
const coupons = ref(cached?.coupons ?? [])
const ledger = ref(cached?.ledger ?? [])
const error = ref('')

onMounted(async () => {
  try {
    ;[coupons.value, ledger.value] = await Promise.all([listCoupons(), listPoints(), refreshPoints()])
    remember({ coupons: coupons.value, ledger: ledger.value })
  } catch (e) {
    coupons.value = []
    ledger.value = []
    remember(null)
    error.value = e.message
  } finally {
    loading.value = false
  }
})

function label(type) {
  return (
    {
      2: '抢购积分奖励',
      3: '邀请奖励',
      4: '管理员发放',
      99: '历史上架返还',
      5: '闲置商品售出奖励',
      6: '支付预占',
      7: '预占释放',
      1: '抢购抵扣'
    }[type] || type
  )
}
</script>
