<template>
  <div class="dashboard-analytics">
    <section class="admin-panel analytics-panel ranking-panel">
      <div class="admin-panel-head">
        <div>
          <h2>用户消费排行榜</h2>
          <p>按累计实际支付金额排序，展示前 50 名</p>
        </div>
      </div>
      <div v-if="ranking.length" class="spending-ranking" tabindex="0" role="region" aria-label="用户消费排名">
        <div v-for="(item, index) in ranking" :key="item.userId" class="ranking-row">
          <b>{{ index + 1 }}</b>
          <span class="ranking-avatar">{{ item.nickname?.slice(0, 1) || '用' }}</span>
          <div class="ranking-user">
            <strong>{{ item.nickname }}</strong>
            <small>{{ item.phone }}</small>
          </div>
          <em>¥{{ money(item.totalPaid) }}</em>
        </div>
      </div>
      <div v-else-if="analytics.spendingRanking" class="analytics-empty">暂无消费记录</div>
    </section>

    <section class="admin-panel analytics-panel user-composition-panel">
      <div class="admin-panel-head">
        <div>
          <h2>用户总量</h2>
          <p>按账号状态统计</p>
        </div>
        <strong>{{ composition.totalUsers }} 人</strong>
      </div>
      <div class="donut-wrap">
        <div class="donut">
          <svg v-if="analytics.userComposition" class="donut-chart" viewBox="0 0 100 100" aria-hidden="true">
            <circle class="deleted-slice" cx="50" cy="50" r="35" pathLength="100"
              :stroke-dasharray="deletedPercent + ' 100'" :stroke-dashoffset="-activePercent" />
            <circle cx="50" cy="50" r="35" pathLength="100" :stroke-dasharray="activePercent + ' 100'" />
          </svg>
          <strong>{{ composition.totalUsers }}</strong>
          <small>注册用户</small>
        </div>
        <div class="donut-legend">
          <span>
            <i class="legend-active"></i>
            正常用户
            <b>{{ composition.activeUsers }}</b>
          </span>
          <span>
            <i class="legend-banned"></i>
            已封禁
            <b>{{ composition.bannedUsers }}</b>
          </span>
          <span>
            <i class="legend-deleted"></i>
            已注销
            <b>{{ composition.deletedUsers }}</b>
          </span>
        </div>
      </div>
    </section>

    <section class="admin-panel analytics-panel analytics-wide">
      <div class="admin-panel-head">
        <div>
          <h2>近七天系统消费金额</h2>
          <p>按订单实际模拟支付金额统计</p>
        </div>
        <strong>¥{{ days.length ? money(totalSpending) : '—' }}</strong>
      </div>
      <div class="bar-chart" role="img" aria-label="近七天系统消费金额柱状图">
        <div v-for="item in days" :key="item.day" class="bar-chart-column">
          <span class="bar-chart-value">¥{{ compact(item.spending) }}</span>
          <div class="bar-chart-track">
            <svg class="spending-bar" width="70%" :height="barHeight(item.spending)" aria-hidden="true"></svg>
          </div>
          <small>{{ dayLabel(item.day) }}</small>
        </div>
      </div>
    </section>

    <section class="admin-panel analytics-wide">
      <div class="admin-panel-head">
        <div>
          <h2>近七天商品销量</h2>
          <p>按订单成交件数统计</p>
        </div>
        <strong>{{ days.length ? totalQuantity : '—' }} 件</strong>
      </div>
      <svg
        class="line-chart"
        viewBox="0 0 700 250"
        role="img"
        aria-label="近七天商品销量折线图"
        preserveAspectRatio="none"
      >
        <line v-for="line in gridLines" :key="line" x1="42" :y1="line" x2="686" :y2="line" class="chart-grid-line" />
        <polyline :points="linePoints" class="chart-line" />
        <circle v-for="point in linePointsList" :key="point.x" :cx="point.x" :cy="point.y" r="5" class="chart-point" />
        <text
          v-for="(item, index) in days"
          :key="item.day"
          :x="pointX(index)"
          y="244"
          text-anchor="middle"
          class="chart-label"
        >
          {{ dayLabel(item.day) }}
        </text>
      </svg>
    </section>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { money } from '@/utils/format'

const props = defineProps({ analytics: { type: Object, default: () => ({}) } })
const days = computed(() => props.analytics.lastSevenDays || [])
const ranking = computed(() => props.analytics.spendingRanking?.slice(0, 50) || [])
const composition = computed(
  () => props.analytics.userComposition || { totalUsers: '—', activeUsers: '—', bannedUsers: '—', deletedUsers: '—' }
)
const maxSpending = computed(() => Math.max(1, ...days.value.map((item) => Number(item.spending || 0))))
const maxQuantity = computed(() => Math.max(1, ...days.value.map((item) => Number(item.soldQuantity || 0))))
const totalSpending = computed(() => days.value.reduce((sum, item) => sum + Number(item.spending || 0), 0))
const totalQuantity = computed(() => days.value.reduce((sum, item) => sum + Number(item.soldQuantity || 0), 0))
const gridLines = [45, 95, 145, 195]
const pointX = (index) => (days.value.length <= 1 ? 364 : 42 + index * (644 / (days.value.length - 1)))
const pointY = (item) => 210 - (Number(item.soldQuantity || 0) / maxQuantity.value) * 165
const linePointsList = computed(() => days.value.map((item, index) => ({ x: pointX(index), y: pointY(item) })))
const linePoints = computed(() => linePointsList.value.map((point) => `${point.x},${point.y}`).join(' '))
const deletedPercent = computed(() => composition.value.totalUsers
  ? Number(composition.value.deletedUsers || 0) * 100 / composition.value.totalUsers : 0)
const activePercent = computed(() => {
  const { totalUsers, activeUsers } = composition.value
  return totalUsers ? (Number(activeUsers || 0) / totalUsers) * 100 : 0
})

function barHeight(value) {
  return `${Math.max(3, (Number(value || 0) / maxSpending.value) * 100)}%`
}

function dayLabel(value) {
  if (!value) return '—'
  const [, month, day] = value.split('-')
  return `${Number(month)}月${Number(day)}日`
}

function compact(value) {
  const number = Number(value || 0)
  return number >= 10000 ? `${(number / 10000).toFixed(1)}万` : number.toFixed(0)
}
</script>
