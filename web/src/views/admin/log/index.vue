<template>
  <Feedback :message="error" :error="Boolean(error)" />
  <section class="admin-panel">
    <div class="admin-panel-head">
      <div>
        <h2>{{ recent ? '最近操作' : '管理操作记录' }}</h2>
        <p>显示最近 {{ recent ? 5 : 100 }} 条管理操作</p>
      </div>
      <ProButton v-if="recent" tone="secondary" @click="$router.replace({ name: 'AdminLog' })">查看全部</ProButton>
    </div>
    <DataList
      label="操作记录"
      :action-width="80"
      :columns="logColumns"
      :items="recent ? logs.slice(0, 5) : logs"
      :loading="loading"
      :paginate="!recent"
      :refresh="recent ? undefined : getList"
      empty="暂无操作记录"
    >
      <template #detail="{ item }">
        <span class="log-summary">{{ item.detail }}</span>
      </template>
      <template #actions="{ item }"><ProButton tone="secondary" @click="logDetail = item">详情</ProButton></template>
    </DataList>
  </section>
  <ProModal :open="Boolean(logDetail)" title="操作详情" compact @close="logDetail = null">
    <div v-if="logDetail" class="log-detail">
      <strong>{{ actionLabel(logDetail.action) }}</strong>
      <p>{{ logDetail.operatorName }} · {{ dateTime(logDetail.createdAt) }}</p>
      <p>被操作ID：{{ logDetail.targetId ?? '—' }}</p>
      <p>{{ logDetail.detail }}</p>
    </div>
  </ProModal>
</template>

<script setup>
import { actionNames } from '@/utils/operation'
import { onMounted, ref } from 'vue'
import { listOperations } from '@/api/admin/dashboard'
import { dateTime } from '@/utils/format'
import ProButton from '@/components/ProButton.vue'
import ProModal from '@/components/ProModal.vue'
import Feedback from '@/components/Feedback.vue'
import DataList from '@/components/DataList.vue'

defineOptions({ name: 'AdminLog' })

defineProps({ recent: Boolean })
const logs = ref([])
const loading = ref(true)
const error = ref('')
const logDetail = ref(null)
const actionLabel = code => actionNames[code] ?? '未知操作'
const logColumns = [
  { key: 'createdAt', label: '操作时间', format: dateTime, minWidth: 184 },
  { key: 'operatorName', label: '操作人' },
  { key: 'targetId', label: '被操作ID', format: (id) => id ?? '—', minWidth: 192 },
  { key: 'action', label: '操作类型', tag: true, format: actionLabel },
  { key: 'detail', label: '操作内容', minWidth: 232 }
]

async function getList() {
  loading.value = true
  error.value = ''
  try {
    logs.value = await listOperations()
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

onMounted(getList)
</script>
