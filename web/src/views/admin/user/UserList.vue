<template>
  <ProForm v-show="showSearch" class="admin-panel-toolbar" @submit="handleQuery">
    <ProInput clearable v-model="queryParams.nickname" label="昵称" placeholder="输入昵称" />
    <ProInput clearable v-model="queryParams.phone" label="手机号" type="tel" placeholder="输入手机号" />
    <ProSelect clearable v-model="queryParams.status" label="用户状态" :options="statuses" />
    <div class="admin-toolbar-actions">
      <ProButton type="submit" :loading="loading">查询</ProButton>
      <ProButton tone="secondary" :disabled="loading" @click="resetQuery">重置</ProButton>
    </div>
  </ProForm>
  <Feedback :message="error" :error="Boolean(error)" />
  <DataList
      v-model:show-search="showSearch"
      :refresh="getList"
    class="users-table"
    :action-width="430"
    :label="inviterId ? '下级成员' : '用户列表'"
    :columns="columns"
    :items="rows"
    :loading="loading"
    :query-key="queryKey"
    empty="没有符合条件的用户"
  >
    <template #actions="{ item }">
      <ProButton v-if="userStore.can('user:detail')" tone="secondary" @click="$emit('detail', item)">详情 / 库存</ProButton>
      <ProButton tone="outline" @click="$emit('members', item)">下级成员</ProButton>
      <ProButton v-if="userStore.can('user:update')" tone="secondary" :disabled="Boolean(item.deleted)" @click="$emit('edit', item)">编辑</ProButton>
      <ProButton v-if="userStore.can(item.banned ? 'user:activate' : 'user:ban')" :tone="item.banned ? 'primary' : 'danger'" :disabled="Boolean(item.deleted)" @click="$emit('ban', item)">
        {{ item.deleted ? '已注销' : item.banned ? '恢复' : '封禁' }}
      </ProButton>
      <ProButton v-if="userStore.can('points:grant')" tone="secondary" :disabled="Boolean(item.deleted)" @click="$emit('grant', item, 'points')">发积分</ProButton>
      <ProButton v-if="userStore.can('coupon:grant')" tone="secondary" :disabled="Boolean(item.deleted)" @click="$emit('grant', item, 'coupons')">发优惠券</ProButton>
      <ProButton v-if="userStore.can('user:delete')" tone="danger" :disabled="Boolean(item.deleted)" @click="$emit('remove', item)">注销</ProButton>
      <ProButton v-if="userStore.can('user-role:grant') && item.id !== userStore.user.id && !item.deleted"
        tone="secondary" @click="grantDialog = { item, mode: 'roles' }">分配角色</ProButton>
      <ProButton v-if="userStore.can('session:revoke') && !item.deleted"
        tone="secondary" @click="grantDialog = { item, mode: 'revoke' }">强制下线</ProButton>
    </template>
  </DataList>
  <GrantDialog v-if="grantDialog" v-bind="grantDialog" @close="grantDialog = null" @saved="getList" />
</template>

<script setup>
import GrantDialog from '../system/GrantDialog.vue'
import useUserStore from '@/store/modules/user'
const userStore = useUserStore()
const grantDialog = ref(null)
import ProForm from '@/components/ProForm.vue'
import { reactive, ref, onMounted } from 'vue'
import { listUsers } from '@/api/admin/user'
import DataList from '@/components/DataList.vue'
import Feedback from '@/components/Feedback.vue'
import ProButton from '@/components/ProButton.vue'
import ProInput from '@/components/ProInput.vue'
import ProSelect from '@/components/ProSelect.vue'

const props = defineProps({ inviterId: String })
defineEmits(['detail', 'members', 'edit', 'ban', 'grant', 'remove'])
const defaults = { nickname: '', phone: '', status: '' }
const showSearch = ref(true)
const queryParams = reactive({ ...defaults })
const statuses = [
  { label: '正常', value: 1 },
  { label: '已封禁', value: 2 },
  { label: '已注销', value: 3 }
]
const columns = [
  { key: 'nickname', label: '昵称' },
  { key: 'phone', minWidth: 120, label: '手机号' },
  {
    key: 'banned',
    minWidth: 78,
    label: '状态',
    tag: true,
    format: (v, u) => (u.deleted ? '已注销' : v ? '已封禁' : '正常')
  },
  { key: 'points', label: '积分', format: (v) => Number(v).toLocaleString() },
  { key: 'inviteCode', minWidth: 116, label: '邀请码' },
  { key: 'inviterNickname', label: '邀请人昵称' }
]
const rows = ref([]),
  queryKey = ref(0),
  loading = ref(true),
  error = ref('')
let applied = defaults,
  request = 0

async function getList(filters = applied) {
  const id = ++request
  loading.value = true
  error.value = ''
  try {
    const result = await listUsers({
      nickname: filters.nickname.trim(),
      phone: filters.phone.trim(),
      status: filters.status || null,
      inviterId: props.inviterId
    })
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

function handleQuery() {
  getList({ ...queryParams })
}

function resetQuery() {
  Object.assign(queryParams, defaults)
  // 仅清除尚未查询的草稿时，沿用已有数据并回到第一页。
  if (error.value || Object.keys(defaults).some(key => applied[key] !== defaults[key])) handleQuery()
  else queryKey.value++
}

onMounted(getList)

defineExpose({ getList })
</script>
