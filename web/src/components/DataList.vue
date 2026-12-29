<template>
  <div class="data-list-wrap" :class="{ 'data-list-tree': Boolean(rowKey) }" :aria-busy="loading">
    <RightToolbar
      v-if="refresh"
      v-model:show-search="showSearch"
      v-model:visible-keys="visibleKeys"
      :columns="columns"
      :loading="mask && loading"
      :disabled="!mask && loading"
      @refresh="refresh()"
    >
      <slot name="toolbar" />
    </RightToolbar>
    <ElTable :key="rowKey ? queryKey : undefined" :row-key="rowKey" :default-expand-all="Boolean(rowKey) && expandAll"
      :tree-props="{ children: 'children' }"
      v-loading="mask && loading" class="pro-table" :aria-label="label" :data="rows" element-loading-text="正在加载…"
    >
      <template #empty>
        <span>{{ mask && loading ? '' : empty }}</span>
      </template>
      <ElTableColumn v-if="selectable" width="44" align="center">
        <template #header>
          <ElCheckbox :model-value="allSelected" :indeterminate="someSelected" :disabled="!selectableItems.length"
            aria-label="全选" @change="toggleAll" />
        </template>
        <template #default="{ row: item }">
          <ElCheckbox :model-value="selectedKeys.has(keyOf(item))" :disabled="!selectable(item)"
            :aria-label="'选择' + (item.name || item.nickname || item.id)" @click.stop
            @change="toggleRow(item, $event)" />
        </template>
      </ElTableColumn>
      <ElTableColumn v-if="numbered && rowKey" type="index" label="#" width="44" align="center">
        <template #default><span class="tree-row-number" /></template>
      </ElTableColumn>
      <ElTableColumn v-else-if="numbered" type="index" label="#" width="50" align="center" :index="(page - 1) * size + 1" />
      <ElTableColumn
        v-for="column in visibleColumns"
        :key="column.key"
        :prop="column.key"
        :label="column.label"
        :align="column.align || 'center'"
        :show-overflow-tooltip="column.ellipsis"
        :min-width="column.minWidth || (column.image ? 72 : column.key === 'detail' ? 260 : 96)"
      >
        <template #default="{ row: item }">
          <slot :name="column.key" :item="item">
            <ProfileImage
              v-if="column.image"
              class="data-list-image"
              :src="item[column.key]"
              :alt="item.productName || item.name"
            />
            <span v-else :class="{ 'table-tag': column.tag }">{{
              column.format ? column.format(item[column.key], item) : (item[column.key] ?? '—')
            }}</span>
          </slot>
        </template>
      </ElTableColumn>
      <ElTableColumn v-if="$slots.actions" label="操作" align="center" :min-width="actionWidth" :fixed="fixedActions ? 'right' : false">
        <template #default="{ row }">
          <div class="data-actions"><slot name="actions" :item="row" /></div>
        </template>
      </ElTableColumn>
    </ElTable>
    <Pagination v-if="paginate" v-model:page="page" v-model:size="size" :total="items.length" :loading="loading" />
  </div>
</template>

<script setup>
import RightToolbar from './RightToolbar.vue'
import Pagination from './Pagination.vue'
import ProfileImage from './ProfileImage.vue'
import { computed, ref, watch } from 'vue'
import { ElCheckbox, ElTable, ElTableColumn } from 'element-plus'
const emit = defineEmits(['selection-change'])
const props = defineProps({
  selectable: Function,
  numbered: Boolean,
  fixedActions: Boolean,
  expandAll: { type: Boolean, default: true },
  rowKey: String,
  actionWidth: { type: Number, default: 232 },
  label: String,
  columns: Array,
  items: Array,
  loading: Boolean,
  mask: { type: Boolean, default: true },
  empty: { type: String, default: '暂无数据' },
  paginate: { type: Boolean, default: true },
  queryKey: Number,
  refresh: Function
})
const showSearch = defineModel('showSearch', { type: Boolean, default: undefined })
const visibleKeys = ref(props.columns.map((column) => column.key))
const visibleColumns = computed(() => props.columns.filter((column) => visibleKeys.value.includes(column.key)))
const page = ref(1)
const size = ref(5)
const totalPages = computed(() => Math.max(1, Math.ceil(props.items.length / size.value)))
const rows = computed(() =>
  props.paginate ? props.items.slice((page.value - 1) * size.value, page.value * size.value) : props.items
)
const selectionItems = computed(() => {
  const result = []
  const visit = list => {
    for (const item of list || []) {
      result.push(item)
      visit(item.children)
    }
  }
  visit(props.items)
  return result
})
const selectedKeys = ref(new Set())
const keyOf = item => props.rowKey ? item[props.rowKey] : item.id
const selectableItems = computed(() => selectionItems.value.filter(item => props.selectable(item)))
const allSelected = computed(() => selectableItems.value.length > 0 &&
  selectableItems.value.every(item => selectedKeys.value.has(keyOf(item))))
const someSelected = computed(() => !allSelected.value && selectableItems.value.some(item => selectedKeys.value.has(keyOf(item))))
function emitSelection() {
  emit('selection-change', selectionItems.value.filter(item => selectedKeys.value.has(keyOf(item))))
}
function setSelection(next) {
  selectedKeys.value = next
  emitSelection()
}
function toggleRow(item, checked) {
  const next = new Set(selectedKeys.value)
  if (checked) next.add(keyOf(item))
  else next.delete(keyOf(item))
  setSelection(next)
}
function toggleAll(checked) {
  const next = new Set(selectedKeys.value)
  for (const item of selectableItems.value) {
    if (checked) next.add(keyOf(item))
    else next.delete(keyOf(item))
  }
  setSelection(next)
}
function clearSelection() {
  if (selectedKeys.value.size) setSelection(new Set())
}
watch([size, () => props.queryKey], () => {
  page.value = 1
  clearSelection()
})
watch(totalPages, (count) => {
  page.value = Math.min(page.value, count)
})
watch(() => props.items, clearSelection)
</script>
