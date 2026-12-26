<template>
  <div class="admin-panel-toolbar">
    <ProInput v-model="draft.nickname" label="昵称" placeholder="输入昵称" />
    <ProInput v-model="draft.phone" label="手机号" type="tel" placeholder="输入手机号" />
    <ProSelect v-model="draft.status" label="用户状态" :options="statuses" />
    <div class="admin-toolbar-actions">
      <ProButton :loading="loading" @click="load({ ...draft })">查询</ProButton>
      <ProButton tone="secondary" @click="Object.assign(draft, defaults)">重置</ProButton>
    </div>
  </div>
  <Feedback :message="error" :error="Boolean(error)" />
  <DataList class="users-table" :action-width="290" :label="inviterId ? '下级成员' : '用户列表'" :columns="columns"
    :items="rows" :loading="loading" :query-key="queryKey" empty="没有符合条件的用户">
    <template #actions="{ item }">
      <ProButton tone="secondary" @click="$emit('detail', item)">详情 / 库存</ProButton>
      <ProButton tone="outline" @click="$emit('members', item)">下级成员</ProButton>
      <ProButton tone="secondary" :disabled="item.deleted" @click="$emit('edit', item)">编辑</ProButton>
      <ProButton :tone="item.banned ? 'primary' : 'danger'" :disabled="item.deleted" @click="$emit('ban', item)">{{ item.deleted ? '已注销' : item.banned ? '恢复' : '封禁' }}</ProButton>
      <ProButton tone="secondary" :disabled="item.deleted" @click="$emit('grant', item, 'points')">发积分</ProButton>
      <ProButton tone="secondary" :disabled="item.deleted" @click="$emit('grant', item, 'coupons')">发优惠券</ProButton>
      <ProButton tone="danger" :disabled="item.deleted" @click="$emit('remove', item)">注销</ProButton>
    </template>
  </DataList>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { listUsers } from '../../services/api'
import DataList from '../../components/DataList.vue'
import Feedback from '../../components/Feedback.vue'
import ProButton from '../../components/ProButton.vue'
import ProInput from '../../components/ProInput.vue'
import ProSelect from '../../components/ProSelect.vue'

const props = defineProps({ inviterId: Number })
defineEmits(['detail', 'members', 'edit', 'ban', 'grant', 'remove'])
const defaults = { nickname: '', phone: '', status: 'all' }
const draft = reactive({ ...defaults })
const statuses = [{ label: '全部用户', value: 'all' }, { label: '正常', value: 'active' },
  { label: '已封禁', value: 'banned' }, { label: '已注销', value: 'deleted' }]
const columns = [
  { key: 'nickname', label: '昵称' }, { key: 'phone', minWidth: 120, label: '手机号' },
  { key: 'banned', minWidth: 78, label: '状态', tag: true, format: (v,u) => u.deleted ? '已注销' : v ? '已封禁' : '正常' },
  { key: 'points', label: '积分', format: v => Number(v).toLocaleString() },
  { key: 'inviteCode', minWidth: 116, label: '邀请码' }, { key: 'inviterNickname', label: '邀请人昵称' },
]
const rows = ref([]), queryKey = ref(0), loading = ref(false), error = ref('')
let applied = defaults, request = 0
async function load(filters = applied) {
  const id = ++request
  loading.value = true
  error.value = ''
  try {
    const result = await listUsers(filters, props.inviterId)
    if (request !== id) return
    rows.value = result
    if (filters !== applied) queryKey.value++
    applied = filters
  } catch (e) {
    if (request === id) error.value = e.message
  } finally {
    if (request === id) loading.value = false
  }
}
onMounted(load)
defineExpose({ load })
</script>
