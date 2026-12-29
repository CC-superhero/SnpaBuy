<template>
  <ProModal :open="true" :title="menus ? '角色授权 · ' + item.name : title" :busy="busy"
    :loading="!ready && !error" @close="emit('close')">
    <Feedback :message="error" :error="Boolean(error)" />
    <ProForm v-if="ready" :class="menus ? 'role-menu-form' : 'admin-user-edit'" @submit="save">
      <p v-if="!menus">{{ item.name || item.nickname }} {{ item.phone }}</p>
      <template v-if="menus">
        <div class="role-terminals">
          <strong>终端访问权限</strong>
          <ElCheckboxGroup v-model="terminals" :disabled="!!item.builtin">
            <ElCheckbox :value="1">用户端</ElCheckbox>
            <ElCheckbox :value="2">管理端</ElCheckbox>
          </ElCheckboxGroup>
        </div>
        <p v-if="item.code === 'USER'">新账号默认分配普通用户角色，该角色保留抢购大厅。</p>
        <p v-else-if="item.code === 'ADMIN'">管理员默认绑定用户端和管理端，两个终端均不可取消。</p>
        <p v-else>账号可访问其所有已启用角色开通的终端。</p>
        <p v-if="terminals.length">页面自带查询。勾选页面会联选可用子项，展开后可单独取消操作；取消页面将撤销其下权限。</p>
        <p v-else>尚未选择终端，此角色不提供额外访问权限。</p>
        <ElTree v-if="terminals.length" ref="tree" class="role-menu-tree" :data="groups" node-key="id" :props="{ label: 'name' }"
          show-checkbox check-strictly :default-checked-keys="selected"
          :default-expanded-keys="expanded" @check="checkGrant">
          <template #default="{ data }">
            <strong v-if="!data.kind">{{ data.name }}</strong>
            <span v-else>{{ menuName(data) }}</span>
            <small v-if="data.kind === 3">按钮</small>
            <small v-if="locked.has(data.id)">必选</small>
            <small v-else-if="data.enabled === false">已停用</small>
          </template>
        </ElTree>
      </template>
      <template v-else-if="!revoke">
        <ElCheckboxGroup v-model="selected" @change="ensureAdminBindings">
          <ElCheckbox v-for="row in options" :key="row.id" :value="row.id"
            :disabled="locked.has(row.id) || (row.code === 'USER' && adminSelected) || (!row.enabled && !selected.includes(row.id))">
            {{ row.name }}{{ row.enabled ? '' : '（已停用）' }}
          </ElCheckbox>
        </ElCheckboxGroup>
        <p>可访问终端：{{ effectiveTerminals.join('、') || '请至少选择一个已启用且开通终端的角色' }}</p>
        <p v-if="adminSelected">管理员账号必须同时绑定管理员和普通用户。</p>
      </template>
      <ProInput v-model="reason" label="操作原因" required placeholder="请填写操作原因" />
      <div class="admin-modal-actions">
        <ProButton type="submit" :loading="busy" :disabled="!reason.trim() || invalidRoles">{{ menus ? '保存权限' : '确认' + title }}</ProButton>
        <ProButton tone="secondary" @click="emit('close')">取消</ProButton>
      </div>
    </ProForm>
  </ProModal>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElCheckbox, ElCheckboxGroup, ElTree } from 'element-plus'
import { system } from '@/api/admin/system'
import { menuTree, menuName, grantSelection } from '@/utils/menuTree'
import { notify, confirmAction } from '@/plugins/notify'
import Feedback from '@/components/Feedback.vue'
import ProButton from '@/components/ProButton.vue'
import ProModal from '@/components/ProModal.vue'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'

const props = defineProps({ item: Object, mode: String })
const emit = defineEmits(['close', 'saved'])
const revoke = props.mode === 'revoke'
const menus = props.mode === 'menus'
const title = revoke ? '强制下线' : menus ? '角色授权' : '分配角色'
const error = ref(''), reason = ref(''), busy = ref(false), ready = ref(revoke)
const options = ref([]), selected = ref([])
let version
const nodes = ref([]), tree = ref(), expanded = ref([])
const locked = ref(new Set())
const assigned = computed(() => options.value.filter(r => r.enabled && selected.value.includes(r.id)))
const adminSelected = computed(() => assigned.value.some(r => r.code === 'ADMIN'))
const effectiveTerminals = computed(() => [
  assigned.value.some(r => r.userAccess) && '用户端',
  assigned.value.some(r => r.adminAccess) && '管理端'
].filter(Boolean))
const invalidRoles = computed(() => !menus && !revoke && !effectiveTerminals.value.length)
function ensureAdminBindings() {
  const member = options.value.find(r => r.code === 'USER')
  if (adminSelected.value && member && !selected.value.includes(member.id)) selected.value.push(member.id)
}
const terminals = ref([])
const groups = computed(() => [2, 1].filter(side => terminals.value.includes(side)).map(side => ({
  id: 'side-' + side, disabled: true, name: side === 1 ? '用户端菜单权限' : '管理端菜单权限',
  children: nodes.value.filter(row => row.side === side)
})))
async function checkGrant(node, { checkedKeys }) {
  for (const row of options.value) {
    if (row.side !== node.side && selected.value.includes(row.id)) checkedKeys.push(row.id)
  }
  const next = grantSelection(options.value, checkedKeys, node, locked.value)
  const lost = options.value.filter(r => r.id !== node.id && selected.value.includes(r.id) && !next.includes(r.id))
  if (node.kind !== 2 || !lost.length || await confirmAction('同时撤销：' + lost.map(menuName).join('、') + '？')) {
    selected.value = next
  }
  tree.value?.setCheckedKeys(selected.value)
}
async function load() {
  if (revoke) return
  ready.value = false
  try {
    const current = await system(menus ? 'roles/grants' : 'users/roles', { id: props.item.id })
    if (menus && current.adminAccess == null) throw new Error('请更新后端服务后再编辑终端权限')
    options.value = menus ? current.menus : await system('roles/list')
    locked.value = new Set(current.lockedIds)
    selected.value = options.value.filter(row => row.kind !== 1 &&
      (locked.value.has(row.id) || current.ids.includes(row.id))).map(row => row.id)
    if (!menus && adminSelected.value) {
      ensureAdminBindings()
      locked.value = new Set(options.value.filter(row => row.builtin).map(row => row.id))
    }
    if (menus) {
      terminals.value = [current.userAccess && 1, current.adminAccess && 2].filter(Boolean)
      nodes.value = menuTree(options.value, row => row.kind !== 1)
      expanded.value = ['side-1', 'side-2', ...options.value.filter(row => row.kind === 1).map(row => row.id)]
      function mark(rows, disabled = false) {
        for (const row of rows) {
          const unavailable = disabled || !row.enabled
          row.disabled = locked.value.has(row.id) || row.kind === 1 || (unavailable && !selected.value.includes(row.id))
          mark(row.children, unavailable)
        }
      }
      mark(nodes.value)
    }
    version = current.version
    ready.value = true
  } catch (e) { error.value = e.message }
}
onMounted(load)
async function save() {
  if (busy.value || !reason.value.trim() || invalidRoles.value) return
  busy.value = true
  try {
    if (revoke) await system('sessions/revoke', { userId: props.item.id, reason: reason.value })
    else {
      const data = { id: props.item.id, version, ids: selected.value, reason: reason.value }
      if (menus) {
        data.userAccess = Number(terminals.value.includes(1))
        data.adminAccess = Number(terminals.value.includes(2))
        data.ids = options.value.filter(row => terminals.value.includes(row.side) && selected.value.includes(row.id)).map(row => row.id)
        if (data.ids.length !== selected.value.length && !await confirmAction('关闭终端将同时撤销该端已选菜单和按钮，确认保存？')) return
      }
      await system(menus ? 'roles/grant' : 'users/grant', data)
    }
    notify(title + '成功')
    emit('saved')
    emit('close')
  } catch (e) {
    error.value = e.message
    if (e.status === 409 && !revoke) {
      reason.value = ''
      error.value = '授权已变更，已重新读取，请核对后再提交。'
      await load()
    }
  }
  finally { busy.value = false }
}
</script>
