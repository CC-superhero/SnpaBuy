<template>
  <Feedback :message="error" :error="Boolean(error)" />
  <section class="admin-panel">
    <div class="admin-panel-head"><h2>用户列表</h2></div>
    <UserList ref="userList" v-on="userActions" />
    <ProModal
      v-for="(inviter, index) in inviters"
      :key="inviter.id"
      open
      :title="'下级成员 · ' + inviter.nickname"
      @close="inviters.pop()"
    >
      <div class="admin-invited">
        <Feedback :message="error" :error="Boolean(error)" />
        <UserList ref="memberLists" :inviter-id="inviter.id" v-on="userActions" />
        <div class="admin-modal-actions">
          <ProButton tone="secondary" @click="inviters.pop()">{{ index ? '返回上一级' : '返回用户列表' }}</ProButton>
        </div>
      </div>
    </ProModal>
  </section>
  <ProModal :open="userDetailOpen" :title="userDetailTitle" :loading="userDetailLoading" @close="closeUserDetail">
    <Feedback :message="error" :error="Boolean(error)" />
    <div v-if="selected" class="admin-user-detail admin-modal-detail">
      <div class="admin-user-detail-grid">
        <span>用户 ID：{{ selected.id }}</span>
        <span>昵称：{{ selected.nickname }}</span>
        <span>手机号：{{ selected.phone }}</span>
        <span>邀请码：{{ selected.inviteCode }}</span>
        <span>邀请人 ID：{{ selected.inviterId || '—' }}</span>
        <span>积分：{{ Number(selected.points || 0).toLocaleString() }}</span>
        <span>姓名：{{ selected.fullName || '—' }}</span>
        <span>地址：{{ selected.address || '—' }}</span>
        <span>银行卡：{{ selected.bankCard || '—' }}</span>
        <span v-for="(label, field) in profileImages" :key="field" class="admin-user-image-detail">
          {{ label }}：
          <ProfileImage :src="selected[field]" :alt="label" fallback="—" />
        </span>
        <span>身份证号：{{ selected.idCard || '—' }}</span>
      </div>
      <div class="admin-detail-heading">
        <strong>此用户的库存</strong>
        <span>{{ selectedInventory.length }} 条</span>
      </div>
      <DataList label="用户库存" :columns="inventoryColumns" :items="selectedInventory" empty="该用户当前没有库存。">
        <template #actions="{ item }">
          <ProButton v-if="item.status === 1 && userStore.can('inventory:transfer')" tone="secondary" @click="inventoryAction(item, 'transfer')">转移</ProButton>
          <ProButton v-if="item.quantity > 0 && userStore.can('inventory:adjust')" tone="secondary" @click="inventoryAction(item, 'adjust')">调整数量</ProButton>
          <ProButton v-if="(item.status === 1 || item.online) && userStore.can(item.status === 2 ? 'inventory:unlist' : 'inventory:list')" tone="outline" @click="forceInventory(item, item.status !== 2)">
            {{ item.status === 2 ? '强制下架' : '强制上架' }}
          </ProButton>
          <ProButton v-if="item.quantity > 0 && userStore.can('inventory:remove')" tone="danger" @click="inventoryAction(item, 'remove')">移除</ProButton>
        </template>
      </DataList>
      <div class="admin-modal-actions">
        <ProButton v-if="userStore.can('user:update')" @click="openEditUser(selected)">编辑资料</ProButton>
        <ProButton tone="secondary" @click="closeUserDetail">
          {{ inviters.length ? '返回下级成员' : '返回用户列表' }}
        </ProButton>
      </div>
    </div>
  </ProModal>

  <ProModal
    :open="userEditOpen"
    :title="userEditTitle"
    :loading="userEditLoading"
    :busy="saving"
    @close="closeUserEdit"
  >
    <Feedback :message="error" :error="Boolean(error)" />
    <ProForm :model="userEditForm" v-if="!userEditLoading" class="admin-user-edit" @submit="saveUser">
      <ProInput v-if="userStore.can('user:phone') && userStore.can('contact:read')" v-model="userEditForm.phone" prop="phone" required label="登录手机号" />
      <ProInput v-if="userStore.can('user:password')" v-model="userEditForm.newPassword" type="password" autocomplete="new-password" label="重置密码（选填）" placeholder="留空则不修改" />
      <ProInput v-model="userEditForm.nickname" prop="nickname" required label="昵称" />
      <template v-if="userStore.can('user:sensitive')">
      <ProInput v-model="userEditForm.fullName" label="姓名" />
      <ProInput v-model="userEditForm.address" label="地址" />
      <ProInput v-model="userEditForm.bankCard" label="银行卡" />
      <ProInput v-model="userEditForm.idCard" label="身份证号" />
      <ProImageUpload
        v-for="(label, field) in profileImages"
        :key="field"
        compact
        :label="label"
        :image-url="userEditForm[field]"
        @select="userEditForm[field] = $event"
        @error="error = $event"
      />
      </template>
      <div class="admin-modal-actions">
        <ProButton type="submit" :loading="saving">保存资料</ProButton>
        <ProButton tone="secondary" :disabled="saving" @click="closeUserEdit">取消</ProButton>
      </div>
    </ProForm>
  </ProModal>
  <AdminAction :action="action" @close="action = null" @saved="actionSaved" />
</template>

<script setup>
import { stockLabel } from '@/utils/stock'
import { computed, reactive, ref } from 'vue'
import useUserStore from '@/store/modules/user'
import { getUser, updateUser, delUser, grantPoints, grantCoupon, activateUser, banUser } from '@/api/admin/user'
import {
  listUserInventory,
  transferInventory,
  adjustInventory,
  delInventory,
  forceList,
  forceUnlist
} from '@/api/admin/inventory'
import { getSettings } from '@/api/admin/settings'
import { money } from '@/utils/format'
import { profileImages } from '@/utils/profile'
import { confirmAction, notify } from '@/plugins/notify'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'
import ProButton from '@/components/ProButton.vue'
import ProfileImage from '@/components/ProfileImage.vue'
import ProImageUpload from '@/components/ProImageUpload.vue'
import ProModal from '@/components/ProModal.vue'
import Feedback from '@/components/Feedback.vue'
import DataList from '@/components/DataList.vue'
import UserList from './UserList.vue'
import AdminAction from '../components/AdminAction.vue'

defineOptions({ name: 'AdminUser' })

const userStore = useUserStore()
const action = ref(null)
const userList = ref(null)
const saving = ref(false)
const error = ref('')
const userDetailOpen = ref(false),
  userDetailLoading = ref(false),
  selected = ref(null),
  selectedInventory = ref([])
const inviters = ref([]),
  memberLists = ref([])
const userActions = {
  detail: selectUser,
  edit: openEditUser,
  ban: toggleBan,
  grant,
  remove: deleteUser,
  members: (item) => inviters.value.push(item)
}
const userEditOpen = ref(false),
  userEditLoading = ref(false),
  userEditId = ref(null)
const userEditForm = reactive({
  phone: '',
  newPassword: '',
  nickname: '',
  fullName: '',
  address: '',
  bankCard: '',
  wechatCode: '',
  alipayCode: '',
  avatarUrl: '',
  idCard: ''
})
const userDetailTitle = computed(() =>
  selected.value ? selected.value.nickname + ' · 详情 / 库存' : '用户详情 / 库存'
)
const userEditTitle = computed(() => (userEditId.value ? '编辑用户资料 · ID ' + userEditId.value : '编辑用户资料'))
const inventoryColumns = [
  { key: 'imageUrl', label: '图片', image: true },
  { key: 'ownerId', label: '持有人 ID' },
  { key: 'productName', label: '商品名称' },
  { key: 'id', label: '库存 ID' },
  { key: 'quantity', label: '库存' },
  { key: 'listingPrice', label: '售价', format: (v, item) => '¥' + money(v ?? item.purchasePrice) },
  { key: 'status', label: '状态', tag: true, format: (_, item) => stockLabel(item) }
]

async function refresh() {
  await Promise.all([userList.value?.getList(), ...memberLists.value.map((list) => list.getList())])
}

async function selectUser(person) {
  selected.value = { ...person }
  selectedInventory.value = []
  userDetailOpen.value = true
  userDetailLoading.value = true
  error.value = ''
  try {
    const [detail, items] = await Promise.all([getUser(person.id), userStore.can('inventory:read') ? listUserInventory(person.id) : []])
    if (selected.value?.id !== person.id) return
    selected.value = detail
    selectedInventory.value = items
  } catch (e) {
    if (selected.value?.id === person.id) error.value = e.message
  } finally {
    if (selected.value?.id === person.id) userDetailLoading.value = false
  }
}

function closeUserDetail() {
  userDetailOpen.value = false
  userDetailLoading.value = false
  selected.value = null
  selectedInventory.value = []
}

async function openEditUser(person) {
  closeUserDetail()
  userEditId.value = person.id
  userEditOpen.value = true
  userEditLoading.value = true
  error.value = ''
  try {
    const detail = await getUser(person.id)
    if (userEditId.value !== person.id) return
    for (const key of Object.keys(userEditForm)) userEditForm[key] = key === 'newPassword' ? '' : detail[key] || ''
  } catch (e) {
    if (userEditId.value === person.id) {
      closeUserEdit()
      error.value = e.message
    }
  } finally {
    if (userEditId.value === person.id) userEditLoading.value = false
  }
}

function closeUserEdit() {
  userEditOpen.value = false
  userEditId.value = null
  userEditLoading.value = false
  for (const key of Object.keys(userEditForm)) userEditForm[key] = ''
}

function deleteUser(person) {
  action.value = {
    title: '注销账号',
    danger: true,
    description: '确定注销「' + person.nickname + '」（ID ' + person.id + '）吗？注销会清除个人资料并停用登录账号。',
    execute: delUser,
    id: person.id,
    success: '账号已注销，个人资料已清除。'
  }
}

async function grant(person, kind) {
  const points = kind === 'points'
  try {
    const amount = points ? 100 : (await getSettings()).couponAmount
    action.value = {
      kind,
      title: points ? '发放积分' : '发放优惠券',
      amount,
      description: '接收人　' + person.nickname + '（ID ' + person.id + '）',
      execute: points ? grantPoints : grantCoupon,
      id: person.id,
      success: points ? '积分已发放。' : '优惠券已发放。'
    }
  } catch (e) {
    error.value = e.message
  }
}

function inventoryAction(item, kind) {
  const actions = {
    transfer: ['转移库存', transferInventory, '库存已转移，双方已收到站内信。'],
    adjust: ['调整数量', adjustInventory, '库存数量已更新。'],
    remove: ['移除库存', delInventory, '库存已移除。']
  }
  const [title, execute, success] = actions[kind]
  action.value = {
    kind,
    title,
    execute,
    success,
    id: item.id,
    danger: kind === 'remove',
    quantity: item.quantity,
    ownerId: item.ownerId,
    description:
      (kind === 'remove' ? '确定移除这条库存吗？' : '') +
      '「' +
      item.productName +
      '」当前库存 ' +
      item.quantity +
      ' 件'
  }
}

async function actionSaved(row) {
  action.value = null
  notify(row.success)
  if (userDetailOpen.value) {
    try {
      await refreshSelected()
    } catch (e) {
      error.value = e.message
    }
  } else await refresh()
}

async function saveUser() {
  if (!userEditId.value) return
  saving.value = true
  try {
    const result = await updateUser(userEditId.value, {
      ...userEditForm,
      phone: userStore.can('user:phone') && userStore.can('contact:read') ? userEditForm.phone : null
    })
    if (result.id === userStore.user?.id) userStore.updateUser(result)
    await refresh()
    closeUserEdit()
    notify('用户资料已保存。')
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}

async function toggleBan(person) {
  if (!(await confirmAction('确定' + (person.banned ? '恢复' : '封禁') + '账号「' + person.nickname + '」吗？'))) return
  try {
    if (person.banned) await activateUser(person.id)
    else await banUser(person.id)
    await refresh()
    notify(person.banned ? '账号已恢复。' : '账号已封禁。')
  } catch (e) {
    error.value = e.message
  }
}

async function forceInventory(item, listed) {
  if (!(await confirmAction('确定强制' + (listed ? '上架' : '下架') + '「' + item.productName + '」吗？'))) return
  try {
    if (listed) await forceList(item.id)
    else await forceUnlist(item.id)
    await refreshSelected()
    notify(listed ? '已强制上架。' : '已强制下架。')
  } catch (e) {
    error.value = e.message
  }
}

async function refreshSelected() {
  if (!selected.value) return
  const id = selected.value.id
  const items = await listUserInventory(id)
  if (id === selected.value?.id) selectedInventory.value = items
  await refresh()
}
</script>
