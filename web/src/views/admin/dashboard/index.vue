<template>
  <Feedback :message="error" :error="Boolean(error)" />
  <div v-loading="loading" class="admin-metrics" :aria-busy="loading">
    <SpotlightCard class="admin-metric">
      <span class="admin-metric-icon admin-metric-icon--users" aria-hidden="true">
        <svg viewBox="0 0 24 24">
          <circle cx="9" cy="8" r="3.5" />
          <path d="M2.8 20v-1.5a6.2 6.2 0 0 1 12.4 0V20zM16 5a3.5 3.5 0 0 1 0 6.8M18 14a4.7 4.7 0 0 1 3.2 4.5V20h-3" />
        </svg>
      </span>
      <span>注册用户</span>
      <strong>{{ dashboard?.users ?? '—' }}</strong>
      <small>封禁 {{ dashboard?.bannedUsers ?? '—' }} 人</small>
    </SpotlightCard>
    <SpotlightCard class="admin-metric">
      <span class="admin-metric-icon admin-metric-icon--sale" aria-hidden="true">
        <svg viewBox="0 0 24 24"><path d="m13.2 2.5-9 11h7l-.4 8 9-11h-7z" /></svg>
      </span>
      <span>正在开抢</span>
      <strong>{{ dashboard?.onSaleProducts ?? '—' }}</strong>
      <small>商品共 {{ dashboard?.products ?? '—' }} 款</small>
    </SpotlightCard>
    <SpotlightCard class="admin-metric">
      <span class="admin-metric-icon admin-metric-icon--inventory" aria-hidden="true">
        <svg viewBox="0 0 24 24">
          <path d="m12 2.8 8.5 4.6v9.2L12 21.2l-8.5-4.6V7.4zM3.8 7.7 12 12l8.2-4.3M12 12v9" />
        </svg>
      </span>
      <span>库存记录</span>
      <strong>{{ dashboard?.inventoryItems ?? '—' }}</strong>
      <small>用户仓库</small>
    </SpotlightCard>
    <SpotlightCard class="admin-metric">
      <span class="admin-metric-icon admin-metric-icon--points" aria-hidden="true">
        <svg viewBox="0 0 24 24">
          <circle cx="12" cy="12" r="9" />
          <path
            d="M15.7 8.6c-.7-.7-1.8-1.1-3.1-1.1-1.8 0-3 1-3 2.3 0 3.4 6.7 1.1 6.7 4.5 0 1.3-1.2 2.3-3.2 2.3-1.4 0-2.7-.5-3.6-1.4M12.5 5.8v1.7m0 9.2v1.6"
          />
        </svg>
      </span>
      <span>积分总余额</span>
      <strong>{{ dashboard ? Number(dashboard.pointsIssued).toLocaleString() : '—' }}</strong>
      <small>所有账户合计</small>
    </SpotlightCard>
    <SpotlightCard class="admin-metric">
      <span class="admin-metric-icon admin-metric-icon--spending" aria-hidden="true">
        <svg viewBox="0 0 24 24">
          <rect x="3" y="5" width="18" height="14" rx="2.5" />
          <path d="M3 9h18m-13 5h4m-4 2h2" />
        </svg>
      </span>
      <span>系统消费总额</span>
      <strong>¥{{ dashboard ? money(dashboard.consumptionTotal) : '—' }}</strong>
      <small>累计模拟实付</small>
    </SpotlightCard>
  </div>
  <DashboardAnalytics :analytics="analytics" />
  <OperationLog v-if="userStore.can('audit:read')" recent />
</template>

<script setup>
import useUserStore from '@/store/modules/user'
const userStore = useUserStore()
import { onMounted, ref } from 'vue'
import { getDashboard, getCharts } from '@/api/admin/dashboard'
import { money } from '@/utils/format'
import Feedback from '@/components/Feedback.vue'
import SpotlightCard from '@/components/SpotlightCard.vue'
import DashboardAnalytics from './DashboardAnalytics.vue'
import OperationLog from '../log/index.vue'

defineOptions({ name: 'Dashboard' })

const dashboard = ref(null)
const analytics = ref({})
const loading = ref(true)
const error = ref('')

onMounted(async () => {
  try {
    const [summary, charts] = await Promise.all([getDashboard(), getCharts()])
    dashboard.value = summary
    analytics.value = charts
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
})
</script>
