<template>
  <div class="account-page">
    <p class="eyebrow">MY REWARDS</p>
    <h1 class="page-title">积分与优惠券</h1>
    <p class="page-subtitle">抢购、邀请奖励和管理员发放的积分与优惠券都在这里。</p>
    <section class="asset-hero">
      <div><span>当前可用积分</span><strong>{{ Number(auth.user?.points || 0).toLocaleString() }}</strong><small>10 积分抵扣 1 元</small></div>
      <div class="asset-spark">✦</div>
      <RouterLink to="/user" class="button button-primary">去参加抢购 →</RouterLink>
    </section>
    <ProLoading v-if="loading" />
    <div v-else class="asset-columns">
      <section>
        <div class="section-heading compact-heading"><div><h2>我的优惠券</h2><p>{{ couponRule }} · 长期有效</p></div></div>
        <div v-if="coupons.length" class="coupon-list">
          <article v-for="coupon in coupons" :key="coupon.id" class="coupon-card" :class="{ used: coupon.used }">
            <div class="coupon-amount"><small>¥</small>{{ money(coupon.amount) }}</div>
            <div class="coupon-content"><strong>SnapBuy 抵扣券</strong><span>{{ coupon.used ? '已使用' : '长期有效' }}</span></div>
            <span class="pill" :class="coupon.used ? '' : 'pill-orange'">{{ coupon.used ? '已核销' : '可使用' }}</span>
          </article>
        </div>
        <div v-else class="empty-state">暂时没有优惠券。</div>
      </section>
      <section>
        <div class="section-heading compact-heading"><div><h2>积分明细</h2><p>每一笔积分变化都可以追溯。</p></div></div>
        <div v-if="ledger.length" class="data-list">
          <article v-for="row in ledger" :key="row.id" class="data-card">
            <div class="reward-icon">{{ row.changeAmount > 0 ? '↗' : '↘' }}</div>
            <div class="inventory-main"><h3>{{ label(row.changeType) }}</h3><p>{{ row.memo || '积分变动' }} · {{ new Date(row.createdAt).toLocaleString('zh-CN') }}</p></div>
            <strong class="ledger-amount" :class="{ positive: row.changeAmount > 0 }">{{ row.changeAmount > 0 ? '+' : '' }}{{ Number(row.changeAmount).toLocaleString() }}</strong>
          </article>
        </div>
        <div v-else class="empty-state">抢购或邀请好友后，积分明细会显示在这里。</div>
      </section>
    </div>
    <Feedback :message="error" :error="Boolean(error)" />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { RouterLink } from 'vue-router'
import { api } from '../../services/api'
import { couponRule } from '../../services/couponRule'
import { auth } from '../../stores/auth'
import ProLoading from '../../components/ProLoading.vue'
import Feedback from '../../components/Feedback.vue'

const coupons = ref([])
const ledger = ref([])
const error = ref('')
const loading = ref(true)
onMounted(async () => {
  try { [coupons.value, ledger.value] = await Promise.all([api('/user/coupons'), api('/user/points')]) }
  catch (e) { error.value = e.message }
  finally { loading.value = false }
})
function money(v) { return Number(v || 0).toFixed(2) }
function label(type) { return ({ PURCHASE_REWARD: '抢购积分奖励', INVITE_REWARD: '邀请奖励', ADMIN_GRANT: '管理员发放', LISTING_FEE_RETURN: '历史上架返还', LISTING_SALE_REWARD: '闲置商品售出奖励', PURCHASE_SPEND: '抢购抵扣' })[type] || type }
</script>

<style scoped>
.asset-hero { position: relative; display: flex; flex: none; align-items: center; justify-content: space-between; overflow: hidden; padding: 20px 24px; border-radius: 12px; color: #fff; background: #183457; }
.asset-hero span, .asset-hero small { display: block; color: #d2c2ba; font-size: 11px; }
.asset-hero strong { display: block; margin: 5px 0 4px; font-size: 32px; }
.asset-spark { position: absolute; right: 26%; color: #f18667; opacity: .18; font-size: 105px; }
.asset-columns { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.4fr); gap: 22px; overflow-wrap: anywhere; }
.compact-heading { margin: 25px 0 13px; }
.compact-heading h2 { font-size: 16px; }
.coupon-list { display: grid; gap: 10px; }
.coupon-card { display: flex; align-items: center; gap: 13px; padding: 15px; border: 1px solid #f5d8cc; border-radius: 15px; background: #fff7f2; }
.coupon-card.used { filter: grayscale(.8); opacity: .65; }
.coupon-amount { color: var(--accent-dark); font-size: 23px; font-weight: 800; }
.coupon-amount small { font-size: 11px; }
.coupon-content { flex: 1; display: grid; gap: 5px; font-size: 11px; }
.coupon-content span { color: var(--muted); font-size: 9px; }
.reward-icon { width: 34px; height: 34px; display: grid; flex: 0 0 auto; place-items: center; border-radius: 11px; color: var(--green); background: #e8f5ef; }
.ledger-amount { white-space: nowrap; color: #a14e43; font-size: 12px; }
.ledger-amount.positive { color: var(--green); }
@media (max-width: 1050px) { .asset-columns { grid-template-columns: minmax(0, 1fr); gap: 4px; } }
@media (max-width: 650px) { .asset-hero { padding: 16px; flex-wrap: wrap; gap: 12px; } .asset-spark { display: none; } .asset-hero .button { min-height: 35px; font-size: 12px; } }
</style>
