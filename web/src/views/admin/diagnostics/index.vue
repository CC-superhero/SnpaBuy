<template>
  <section class="admin-panel">
    <p v-if="retention">默认查询近 24 小时，日志保留 {{ retention }} 天。结束时间不包含在内。</p>
    <ProForm v-show="showSearch" class="admin-panel-toolbar" @submit="search">
      <ProInput v-model="filters.traceId" label="追踪号" placeholder="请输入追踪号" clearable />
      <ProInput v-model="filters.actorId" label="用户编号" placeholder="请输入用户编号" clearable />
      <ProInput v-model="filters.start" type="datetime-local" label="开始时间" placeholder="请选择时间" />
      <ProInput v-model="filters.end" type="datetime-local" label="结束时间" placeholder="请选择时间" />
      <template v-if="type === 'login'">
        <ProInput v-model="filters.accountMask" label="掩码账号" placeholder="请输入掩码账号" clearable />
        <ProSelect v-model="filters.result" label="登录结果" :options="choices('result')" clearable />
      </template>
      <template v-else-if="type === 'api'">
        <ProInput v-model="filters.route" label="接口路径" placeholder="请输入接口路径" clearable />
        <ProInput v-model="filters.httpStatus" label="HTTP 状态码" placeholder="请输入 HTTP 状态码" type="number" min="100" max="599" />
        <ProInput v-model="filters.minCostMs" label="最低耗时（毫秒）" placeholder="请输入最低耗时" type="number" min="0" />
      </template>
      <template v-else-if="type === 'business'">
        <ProSelect v-model="filters.module" label="业务模块" :options="choices('module')" clearable />
        <ProSelect v-model="filters.action" label="业务动作" :options="choices('action')" clearable />
        <ProInput v-model="filters.targetNo" label="关联编号" placeholder="请输入关联编号" clearable />
      </template>
      <template v-else>
        <ProInput v-model="filters.errorType" label="异常类型" placeholder="请输入异常类型" clearable />
        <ProInput v-model="filters.location" label="定位信息" placeholder="请输入定位信息" clearable />
      </template>
      <div class="admin-toolbar-actions">
        <ProButton type="submit" :loading="busy">查询</ProButton>
        <ProButton tone="secondary" @click="filters = defaults(); search()">重置</ProButton>
      </div>
    </ProForm>
    <Feedback :message="error" :error="Boolean(error)" />
    <DataList v-model:show-search="showSearch" :mask="false" :columns="columns" :items="rows" :label="route.meta.title" :loading="busy"
      :paginate="false" :refresh="load" :action-width="80">
      <template #actions="{ item }"><ProButton tone="secondary" @click="show(item)">详情</ProButton></template>
    </DataList>
    <Pagination :page="page" :size="size" :total="total" :loading="busy"
      @update:page="page = $event; load()" @update:size="size = $event; page = 1; load()" />
  </section>
  <ProModal :open="Boolean(detail)" :title="route.meta.title + '详情'" @close="detail = null">
    <div v-if="detail" class="log-detail">
      <p v-for="col in fields" :key="col.key">
        {{ col.label }}：{{ col.format ? col.format(detail[col.key]) : detail[col.key] ?? '—' }}
      </p>
    </div>
  </ProModal>
</template>

<script setup>
import { actionNames } from '@/utils/operation'
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { system } from '@/api/admin/system'
import { businessMinute, dateTime } from '@/utils/format'
import ProModal from '@/components/ProModal.vue'
import ProButton from '@/components/ProButton.vue'
import ProInput from '@/components/ProInput.vue'
import ProSelect from '@/components/ProSelect.vue'
import ProForm from '@/components/ProForm.vue'
import DataList from '@/components/DataList.vue'
import Feedback from '@/components/Feedback.vue'
import Pagination from '@/components/Pagination.vue'

const route = useRoute()
const type = route.meta.section
const path = type === 'login' ? 'login-logs' : 'logs/' + type
const showSearch = ref(true)
const retention = { api: 7, business: 90, error: 30 }[type]
function defaults() {
  if (!retention) return {}
  return { start: businessMinute(Date.now() - 86400000) }
}
const filters = ref(defaults()), rows = ref([]), detail = ref(null), error = ref(''), busy = ref(false)
const page = ref(1), size = ref(20), total = ref(0)
const labels = {
  login: { accountMask: '登录账号', event: '登录事件', result: '结果', ip: '网络地址', reasonCode: '原因' },
  api: { route: '接口路径', operation: '类型', httpStatus: '状态码', resultCode: '业务码', costMs: '耗时（毫秒）', recordReason: '记录原因' },
  business: { module: '业务模块', targetNo: '关联编号', action: '业务动作', fromState: '原状态', toState: '新状态', batchId: '批次号' },
  error: { errorType: '异常类型', errorCode: '错误码', safeSummary: '摘要', location: '位置', stackExcerpt: '异常栈' }
}
const dict = {
  event: ['', '登录', '退出', '刷新失败', '强制下线'],
  result: ['失败', '成功'], operation: ['', '写入', '查询', '轮询', '图片'],
  recordReason: ['', '失败', '慢请求', '写操作', '查询采样'],
  module: ['', '订单', '支付', '用户', '商品', '库存', '设置', '角色', '菜单'],
  action: {
    1: '创建', 2: '支付完成', 3: '取消', 4: '超时', 11: '上架', 12: '下架', 13: '首售奖励',
    ...Object.fromEntries(Object.entries(actionNames).map(([code, label]) => [100 + Number(code), label]))
  }
}
function choices(key) {
  return Object.entries(dict[key]).filter(([, label]) => label).map(([value, label]) => ({ value: Number(value), label }))
}
const widths = {
  accountMask: 124, event: 88, result: 64, ip: 132,
  route: 112, operation: 60, httpStatus: 72, resultCode: 72, costMs: 112, targetNo: 192
}
const fields = [
  { key: 'createdAt', label: '记录时间', format: dateTime, minWidth: 184 },
  ...Object.entries(labels[type]).map(([key, label]) => ({
    key, label, minWidth: widths[key], ellipsis: ['ip', 'route'].includes(key),
    format: dict[key] ? v => dict[key][v] || '—' : undefined
  })),
  { key: type === 'login' ? 'userId' : 'actorId', label: '用户编号', minWidth: 104, ellipsis: true },
  { key: 'traceId', label: '追踪号', minWidth: 104, ellipsis: true }
]
const columns = fields.filter(c => !['stackExcerpt', 'fromState', 'toState', 'batchId', 'location', 'reasonCode', 'recordReason'].includes(c.key))
let query = {}
function search() {
  query = Object.fromEntries(Object.entries(filters.value).filter(([, v]) => v != null && v !== ''))
  for (const key of ['httpStatus', 'minCostMs']) if (query[key] != null) query[key] = Number(query[key])
  page.value = 1
  load()
}
async function load() {
  busy.value = true
  error.value = ''
  try {
    const result = await system(path + '/page', { ...query, page: page.value, size: size.value })
    rows.value = result.items
    total.value = result.total
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
async function show(item) {
  try { detail.value = type === 'login' ? item : await system(path + '/detail', { id: item.id }) }
  catch (e) { error.value = e.message }
}
onMounted(search)
</script>
