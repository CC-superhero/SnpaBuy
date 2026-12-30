<template>
  <section class="admin-panel system-records">
    <ProForm v-show="showSearch" class="admin-panel-toolbar" @submit="search">
      <ProInput v-model="filters.name" :label="subject + '名称'" :placeholder="'请输入' + subject + '名称'" clearable />
      <ProInput v-model="filters.code" :label="codeLabel" :placeholder="'请输入' + codeLabel" clearable />
      <ProSelect v-if="roles" v-model="filters.enabled" label="角色状态" :options="states" clearable />
      <template v-else>
        <ProInput v-model="filters.menuAlias" label="菜单别名" placeholder="请输入菜单别名" clearable />
        <template v-if="more">
          <ProSelect v-model="filters.side" label="所属端" :options="sides" clearable />
          <ProSelect v-model="filters.kind" label="菜单类型" :options="kinds" clearable />
          <ProSelect v-model="filters.enabled" label="菜单状态" :options="states" clearable />
        </template>
      </template>
      <div class="admin-toolbar-actions">
        <ProButton type="submit" :icon="Search" :disabled="loading">搜索</ProButton>
        <ProButton tone="secondary" :icon="RefreshLeft" @click="filters = {}; search()">清空</ProButton>
        <ProButton v-if="!roles" link :icon="more ? ArrowUp : ArrowDown" @click="more = !more">{{ more ? '收起' : '更多' }}</ProButton>
      </div>
    </ProForm>
    <Feedback :message="error" error />
    <DataList v-model:show-search="showSearch" :row-key="roles ? undefined : 'id'" :mask="false"
      :selectable="canDelete ? canRemove : undefined" numbered :expand-all="expanded" :action-width="320" :fixed-actions="wide"
      :paginate="roles" :query-key="queryKey" :columns="columns" :items="filtered" :loading="loading" :refresh="load"
      :label="route.meta.title" @selection-change="selected = $event">
      <template #toolbar>
        <div class="system-tools">
          <ProButton v-if="canWrite" :icon="Plus" @click="edit()">新增</ProButton>
          <ProButton v-if="canDelete" :icon="Delete" tone="danger" :disabled="!selected.length || loading" @click="remove(selected)">
            删除{{ selected.length ? '（' + selected.length + '）' : '' }}
          </ProButton>
          <ProButton v-if="!roles" tone="secondary" :icon="expanded ? Fold : Expand" @click="toggleAll">
            {{ expanded ? '全部收起' : '全部展开' }}
          </ProButton>
        </div>
      </template>
      <template #name="{ item }">
        <span class="system-name">{{ menuName(item) }}</span>
      </template>
      <template #icon="{ item }">
        <ElIcon class="system-icon"><component :is="iconOf(item)" /></ElIcon>
      </template>
      <template #kind="{ item }">
        <ElTag :type="item.kind === 3 ? 'warning' : 'primary'">{{ typeLabel(item) }}</ElTag>
      </template>
      <template #enabled="{ item }">
        <ElTag effect="light" :type="item.enabled ? 'success' : 'info'">{{ item.enabled ? '启用' : '停用' }}</ElTag>
      </template>
      <template #actions="{ item }">
        <ProButton tone="secondary" :icon="View" @click="detail = item">查看</ProButton>
        <ProButton v-if="canWrite && !item.builtin" tone="secondary" :icon="Edit" @click="edit(item)">编辑</ProButton>
        <ProButton v-if="canDelete && !item.builtin && (roles || customNode(item))" tone="danger" :icon="Delete"
          :disabled="!canRemove(item)" :title="canRemove(item) ? '删除' : '请先移出或删除子项'" @click="remove([item])">删除</ProButton>
        <ProButton v-if="canWrite && !roles && item.kind !== 3" tone="outline" :icon="CirclePlus" @click="edit({ parentId: item.id, side: item.side })">新增子项</ProButton>
        <ProButton v-if="roles && store.can('role:grant')" tone="outline" :icon="Key" @click="grant = item">角色授权</ProButton>
      </template>
    </DataList>
  </section>
  <GrantDialog v-if="grant" mode="menus" :item="grant" @close="grant = null" @saved="refreshGrants" />
  <ProModal :open="Boolean(detail)" :title="subject + '详情'" compact @close="detail = null">
    <ElDescriptions v-if="detail" :column="1" border class="system-detail">
      <ElDescriptionsItem v-for="field in detailFields" :key="field.key" :label="field.label">
        {{ field.format ? field.format(detail[field.key], detail) : detail[field.key] || '—' }}
      </ElDescriptionsItem>
    </ElDescriptions>
  </ProModal>
  <ProModal :open="Boolean(form)" :title="editTitle" :compact="roles" :busy="saving" @close="form = null">
    <ProForm v-if="form" :model="form" class="system-form" :class="{ 'menu-editor': !roles }" @submit="save">
      <Feedback :message="formError" error />
      <ProInput v-model="form.name" :label="subject + '名称'" :placeholder="'请输入' + subject + '名称'" required />
      <ProInput v-if="roles" v-model="form.code" label="角色编码" placeholder="大写字母、数字、下划线" required :maxlength="48" />
      <template v-else>
        <div class="field-wrap">
          <span class="field-label">菜单类型</span>
          <ElRadioGroup v-model="form.kind" aria-label="菜单类型" :disabled="form.locked">
            <ElRadio v-for="kind in kinds" :key="kind.value" :value="kind.value">{{ kind.label }}</ElRadio>
          </ElRadioGroup>
        </div>
        <ProInput v-if="form.kind === 2" v-model="form.routePath" class="menu-route" label="路由地址"
          :placeholder="form.side === 1 ? '例如 /user/rewards' : '例如 /admin/reports/sales'"
          :disabled="form.locked" required clearable />
        <div class="field-wrap">
          <span class="field-label">上级菜单</span>
          <ElTreeSelect :model-value="form.parentId ?? (form.kind === 3 ? undefined : 'root')" :data="parents"
            aria-label="上级菜单" placeholder="请选择上级菜单" check-strictly filterable default-expand-all
            :disabled="addingChild || form.locked"
            @update:model-value="form.parentId = $event === 'root' ? null : $event" />
        </div>
        <div class="field-wrap">
          <span class="field-label">菜单图标</span>
          <ElSelect v-model="form.icon" aria-label="菜单图标" placeholder="使用默认图标" clearable :value-on-clear="() => ''">
            <template #prefix><ElIcon class="system-icon"><component :is="iconOf(form)" /></ElIcon></template>
            <ElOption v-for="(icon, key) in menuIcons" :key="key" :value="key" :label="iconNames[key]">
              <ElIcon class="system-icon"><component :is="icon" /></ElIcon> {{ iconNames[key] }}
            </ElOption>
          </ElSelect>
        </div>
        <ProInput v-model="form.code" label="菜单编号" required :disabled="form.locked" placeholder="字母、数字、下划线或短横线"
          :prepend="form.custom ? codePrefix : ''" :maxlength="form.locked ? 90 : 64" />
        <ProInput v-model="form.menuAlias" label="菜单别名" :placeholder="alias(form) || '请输入菜单别名'" />
        <ProSelect v-if="!form.locked && !addingChild" v-model="form.side" label="所属端" :options="sides" @update:model-value="form.parentId = null; form.routePath = ''" />
        <ProInput v-else :model-value="sides[form.side - 1].label" label="所属端" disabled />
        <ProInput v-model="form.sort" label="菜单排序" type="number" step="1" required />
      </template>
      <div class="system-switches">
        <ElCheckbox v-if="!roles && form.kind !== 3" v-model="form.visible" :true-value="1" :false-value="0" :disabled="form.locked">导航显示</ElCheckbox>
        <ElCheckbox v-model="form.enabled" :true-value="1" :false-value="0" :disabled="form.locked">启用</ElCheckbox>
      </div>
      <ProInput v-if="!roles" v-model="form.remark" class="menu-remark" label="菜单备注" type="textarea" placeholder="请输入菜单备注" />
      <ElAlert v-if="converting" type="warning" show-icon :closable="false"
        :title="'保存后将转为自定义菜单（' + codePrefix + menuCode + '），不再绑定原系统功能。请先解除相关角色授权。'" />
      <div class="admin-modal-actions">
        <ProButton type="submit" :loading="saving">保存</ProButton>
        <ProButton tone="secondary" :disabled="saving" @click="form = null">取消</ProButton>
      </div>
    </ProForm>
  </ProModal>
</template>

<script setup>
import { computed, ref, onMounted, onUnmounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElAlert, ElCheckbox, ElDescriptions, ElDescriptionsItem, ElIcon, ElOption, ElRadio, ElRadioGroup, ElSelect, ElTag, ElTreeSelect } from 'element-plus'
import {
  ArrowDown, ArrowUp, Box, CirclePlus, Delete, Document, Edit, Expand, Fold, Folder, Goods,
  House, Key, List, Message, Operation, Plus, RefreshLeft, Search, Setting, Shop, Tickets, User, View, Wallet
} from '@element-plus/icons-vue'
import { menuTree, menuName, parentOptions } from '@/utils/menuTree'
import { chosenIcon, iconNames, menuIcons } from '@/utils/menuIcons'
import { getContext } from '@/api/login'
import useUserStore from '@/store/modules/user'
import { system } from '@/api/admin/system'
import { notify, confirmAction } from '@/plugins/notify'
import ProModal from '@/components/ProModal.vue'
import ProButton from '@/components/ProButton.vue'
import ProInput from '@/components/ProInput.vue'
import ProForm from '@/components/ProForm.vue'
import ProSelect from '@/components/ProSelect.vue'
import DataList from '@/components/DataList.vue'
import Feedback from '@/components/Feedback.vue'
import GrantDialog from './GrantDialog.vue'

const route = useRoute()
const router = useRouter()
const store = useUserStore()
const section = route.meta.section
const roles = section === 'roles'
const subject = roles ? '角色' : '菜单'
const codeLabel = roles ? '角色编码' : '菜单编号'
const sides = [{ label: '用户端', value: 1 }, { label: '管理端', value: 2 }]
const states = [{ label: '启用', value: 1 }, { label: '停用', value: 0 }]
const kinds = [{ label: '目录', value: 1 }, { label: '菜单', value: 2 }, { label: '按钮', value: 3 }]
const typeLabel = row => kinds.find(kind => kind.value === row.kind)?.label || '目录'
const alias = row => row.menuAlias || (customNode(row) ? '' : row.routeKey) || ''
const routePath = row => row.routeKey?.startsWith('/') ? row.routeKey :
  row.routeKey && router.hasRoute(row.routeKey) ? router.resolve({ name: row.routeKey }).path : ''
const form = ref(null), grant = ref(null), detail = ref(null), rows = ref([]), selected = ref([])
const error = ref(''), formError = ref(''), loading = ref(false), saving = ref(false)
const showSearch = ref(true), filters = ref({}), applied = ref({}), queryKey = ref(0)
const expanded = ref(false), more = ref(false), addingChild = ref(false)
const viewport = window.matchMedia('(min-width: 1050px)')
const wide = ref(viewport.matches)
function resize() { wide.value = viewport.matches }
viewport.addEventListener('change', resize)
onUnmounted(() => viewport.removeEventListener('change', resize))

const icons = {
  Dashboard: House, UserHome: House, AdminProduct: Goods, Product: Goods, Market: Shop, Warehouse: Box,
  AdminOrder: Tickets, Order: Tickets, Assets: Wallet, Message, Profile: User, AdminUser: User,
  AdminSettings: Setting, AdminRole: Key, AdminMenu: List
}
function iconOf(row) {
  return chosenIcon(row.icon) || (row.kind === 1 ? Folder : row.kind === 3 ? Operation : icons[row.routeKey] || Document)
}
const parentName = id => rows.value.find(row => row.id === id)?.name || '顶级'
const columns = [
  { key: 'name', label: subject + '名称', align: 'left', minWidth: roles ? 156 : 168, ellipsis: true, format: (_, row) => menuName(row) },
  ...roles ? [
    { key: 'code', label: codeLabel, minWidth: 136, ellipsis: true },
    { key: 'terminals', label: '终端访问权限', minWidth: 152,
      format: (_, row) => [row.userAccess && '用户端', row.adminAccess && '管理端'].filter(Boolean).join('、') || '未授权' },
    { key: 'builtin', label: '角色类型', format: v => v ? '内置角色' : '自定义角色' }
  ] : [
    { key: 'path', label: '路由地址', align: 'left', minWidth: 144, ellipsis: true,
      format: (_, row) => routePath(row) || '—' },
    { key: 'icon', label: '图标', minWidth: 52 },
    { key: 'code', label: codeLabel, minWidth: 145, ellipsis: true },
    { key: 'menuAlias', label: '菜单别名', minWidth: 114, ellipsis: true, format: (_, row) => alias(row) || '—' },
    { key: 'side', label: '所属端', minWidth: 70, format: v => sides[v - 1].label },
    { key: 'kind', label: '类型', minWidth: 72, format: (_, row) => typeLabel(row) },
    { key: 'sort', label: '排序', minWidth: 52, format: v => v }
  ],
  { key: 'enabled', label: '状态', minWidth: 66, format: v => v ? '启用' : '停用' }
]
const detailFields = columns.filter(c => c.key !== 'icon')
if (!roles) detailFields.push(
  { key: 'parentId', label: '上级菜单', format: parentName },
  { key: 'icon', label: '菜单图标', format: v => iconNames[v] || '默认图标' },
  { key: 'remark', label: '菜单备注' },
  { key: 'visible', label: '导航显示', format: (v, row) => row.kind === 3 ? '—' : v ? '显示' : '隐藏' }
)

const filtered = computed(() => {
  const matches = row => Object.entries(applied.value).every(([key, value]) => {
    const text = key === 'name' ? menuName(row) : key === 'menuAlias' ? alias(row) : row[key]
    return typeof value === 'number' ? row[key] === value : text?.toLowerCase().includes(value.toLowerCase())
  })
  return roles ? rows.value.filter(matches) : menuTree(rows.value, matches)
})
function resetTree() {
  selected.value = []
  queryKey.value++
}
function search() {
  applied.value = Object.fromEntries(Object.entries(filters.value)
    .map(([k, v]) => [k, typeof v === 'string' ? v.trim() : v]).filter(([, v]) => v !== '' && v != null))
  expanded.value = Boolean(Object.keys(applied.value).length)
  resetTree()
}
function toggleAll() {
  expanded.value = !expanded.value
  resetTree()
}

const canWrite = computed(() => store.can(roles ? 'role:write' : 'menu:write'))
const canDelete = computed(() => store.can(roles ? 'role:remove' : 'menu:remove'))
const parentIds = computed(() => new Set(rows.value.map(row => row.parentId)))
function prefix(row) {
  return row.kind === 1 ? 'dir:' : (row.side === 1 ? 'member:' : '') + (row.kind === 2 ? 'page:' : 'custom:')
}
function customNode(row) {
  return row.custom ?? (!row.id || row.code?.startsWith(prefix(row)))
}
function canRemove(row) {
  return canDelete.value && (roles ? !row.builtin : customNode(row) && !parentIds.value.has(row.id))
}
function protectedNode(row) {
  return !customNode(row) && (['member:UserHome', 'user:read', 'session:revoke'].includes(row.code)
    || /^(role|menu|user-role):/.test(row.code))
}
const codePrefix = computed(() => prefix(form.value))
const converting = computed(() => {
  const f = form.value
  if (!f?.builtinMenu || f.locked) return false
  const row = f.builtinMenu
  return f.kind !== row.kind || f.side !== row.side || f.code.trim() !== row.code ||
    (f.kind === 2 && f.routePath.trim() !== routePath(row))
})
const menuCode = computed(() => {
  const code = form.value.code.trim()
  return converting.value && code === form.value.builtinMenu.code ? code.replaceAll(':', '-') : code
})
const parents = computed(() => {
  const options = parentOptions(rows.value, form.value)
  return form.value.kind === 3 ? options : [{ label: '顶级目录', value: 'root' }, ...options]
})
const editTitle = computed(() => {
  if (form.value?.id) return '编辑' + subject
  return roles ? '新增角色' : addingChild.value ? '新增子项' : '新增菜单'
})

async function load() {
  error.value = ''
  loading.value = true
  try {
    rows.value = await system(roles ? 'roles/list' : 'menus/tree')
    selected.value = []
  } catch (e) { error.value = e.message }
  finally { loading.value = false }
}
async function refreshGrants() {
  try { store.updateContext(await getContext()) }
  catch { notify('已保存，请刷新页面以更新菜单', 'warning') }
  await load()
}
function edit(row = {}) {
  formError.value = ''
  addingChild.value = !row.id && !!row.parentId
  const custom = !roles && customNode(row)
  const locked = !roles && protectedNode(row)
  const code = custom && row.id ? row.code.slice(prefix(row).length) : row.code || ''
  form.value = { enabled: 1, visible: 1, side: 2, kind: 2, sort: 0, version: 0, ...row, name: menuName(row), routePath: routePath(row),
    custom, locked, builtinMenu: !roles && !custom ? row : null,
    code, icon: row.icon || '', menuAlias: row.menuAlias || '', remark: row.remark || '' }
}
async function save() {
  if (saving.value) return
  const { id, name, code, enabled, version, parentId, side, sort, visible, kind } = form.value
  if (!name?.trim()) {
    formError.value = '请输入' + subject + '名称'
    return
  }
  if (!roles && (form.value.menuAlias.trim().length > 80 || form.value.remark.trim().length > 255)) {
    formError.value = '菜单别名最多 80 个字符，备注最多 255 个字符'
    return
  }
  if (!roles && kind === 3 && !parentId) {
    formError.value = '请选择按钮所属菜单'
    return
  }
  const customPage = (form.value.custom || converting.value) && kind === 2
  if (customPage && !form.value.routePath?.trim()) {
    formError.value = '请输入路由地址'
    return
  }
  if (customPage && converting.value && form.value.routePath.trim() === routePath(form.value.builtinMenu)) {
    formError.value = '原地址由系统页面使用，转为自定义菜单请填写新的路由地址'
    return
  }
  if (roles && !/^[A-Z][A-Z0-9_]{1,47}$/.test(code.trim())) {
    formError.value = '角色编码需以大写字母开头，限 2 至 48 位大写字母、数字或下划线'
    return
  }
  if ((form.value.custom || converting.value) && !/^[a-zA-Z0-9_-]{1,64}$/.test(menuCode.value)) {
    formError.value = '编号请填写 1 至 64 位字母、数字、下划线或短横线'
    return
  }
  saving.value = true
  try {
    if (converting.value) {
      if (!await confirmAction('确认转为自定义菜单？保存后将解除原系统功能绑定，需重新授权。')) return
    } else if (!roles && id && (!enabled || (kind !== 3 && !visible))) {
      if (!await confirmAction(enabled ? '隐藏后导航不再显示，已有访问权限仍保留。确认保存？' : '停用后该节点及子项的权限均会失效。确认保存？')) return
    }
    const original = rows.value.find(row => row.id === id)
    const savedName = original && name === menuName(original) ? original.name : name.trim()
    const { icon, menuAlias, remark } = form.value
    const data = roles ? { code: code.trim() } : { parentId: parentId || null, side, sort: Number(sort), visible, kind, code: menuCode.value, icon, menuAlias, remark }
    if (customPage) data.routePath = form.value.routePath.trim()
    await system(section + '/save', { id, name: savedName, enabled, version, ...data })
    notify(!roles && !id && kind === 2 ? '菜单已保存，请在角色管理中授权' : '已保存')
    form.value = null
    if (roles) await load()
    else {
      if (parentId && !expanded.value) toggleAll()
      await refreshGrants()
    }
  } catch (e) { formError.value = e.message }
  finally { saving.value = false }
}
async function remove(items) {
  const targets = items.filter(canRemove)
  if (loading.value || !targets.length || !await confirmAction('确认删除' + targets.map(r => '「' + r.name + '」').join('、') + '？')) return
  loading.value = true
  let failure
  try {
    await system(section + '/remove', {
      ids: targets.map(item => item.id),
      versions: Object.fromEntries(targets.map(item => [item.id, item.version]))
    })
  } catch (e) {
    failure = e.status === 400 || e.status === 409 ? '未删除任何记录：' + e.message : e.message
  }
  if (roles) await load()
  else await refreshGrants()
  if (failure) error.value = failure
  else notify('删除成功')
}
onMounted(load)
</script>
