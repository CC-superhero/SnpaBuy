<template>
  <section class="admin-panel heat-panel" :class="{ schedule }">
    <div class="admin-panel-head">
      <div>
        <h2>{{ schedule ? '商品开抢热力图' : '后台操作热力图' }}</h2>
        <p>{{ schedule ? '今起 7 天 · 按已上架商品的开抢时间统计' : '近 7 天 · 统计最近 100 条管理操作' }}</p>
      </div>
      <strong>{{ total }} <small>{{ unit }}</small></strong>
    </div>
    <div class="heat-grid">
      <span></span>
      <span v-for="hour in hours" :key="hour">{{ hour }}</span>
      <template v-for="row in rows" :key="row.label">
        <span class="heat-day">{{ row.label }}</span>
        <button v-for="(count, index) in row.counts" :key="index" type="button"
          :class="'heat-' + level(count)" :aria-label="describe(row, index)" :title="describe(row, index)"
          @focus="hint = describe(row, index)" @mouseenter="hint = describe(row, index)"
          @blur="hint = ''" @mouseleave="hint = ''">{{ count || '' }}</button>
      </template>
    </div>
    <footer>
      <span>{{ hint || (total ? '每格 3 小时' : schedule ? '暂无开抢安排' : '暂无操作记录') }}</span>
      <span class="heat-key">少 <i v-for="n in 5" :key="n" :class="'heat-' + (n - 1)"></i> 多</span>
    </footer>
  </section>
</template>

<script setup>
import { computed, ref } from 'vue'
const props = defineProps({ times: Array, schedule: Boolean })
const hint = ref('')
const unit = props.schedule ? '款' : '次'
const hours = ['00', '03', '06', '09', '12', '15', '18', '21']
const rows = computed(() => {
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const days = Array.from({ length: 7 }, (_, i) => {
    const day = new Date(today)
    day.setDate(day.getDate() + i - (props.schedule ? 0 : 6))
    return { key: day.toDateString(), label: day.getMonth() + 1 + '/' + day.getDate(), counts: Array(8).fill(0) }
  })
  for (const time of props.times) {
    const date = new Date(time)
    const day = days.find(row => row.key === date.toDateString())
    if (day) day.counts[Math.floor(date.getHours() / 3)]++
  }
  return days
})
const counts = computed(() => rows.value.flatMap(row => row.counts))
const total = computed(() => counts.value.reduce((sum, n) => sum + n, 0))
const max = computed(() => Math.max(1, ...counts.value))
function level(count) { return Math.ceil(count * 4 / max.value) }
function describe(row, i) {
  return row.label + ' ' + hours[i] + '–' + (hours[i + 1] || '24') + ' 时 · ' + row.counts[i] + ' ' + unit
}
</script>
