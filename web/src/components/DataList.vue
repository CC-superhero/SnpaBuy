<template>
  <div class="data-list-wrap" :aria-busy="loading">
    <ElTable class="pro-table" :aria-label="label" :data="rows" :empty-text="loading ? '加载中…' : empty" stripe>
      <ElTableColumn v-for="column in columns" :key="column.key" :prop="column.key"
        :label="column.label" :min-width="column.minWidth || (column.image ? 72 : column.key === 'detail' ? 260 : 96)">
        <template #default="{ row: item }">
          <slot :name="column.key" :item="item">
            <ProfileImage v-if="column.image" class="data-list-image" :src="item[column.key]" :alt="item.productName || item.name" />
            <span v-else :class="{ 'table-tag': column.tag }">{{ column.format ? column.format(item[column.key], item) : item[column.key] ?? '—' }}</span>
          </slot>
        </template>
      </ElTableColumn>
      <ElTableColumn v-if="$slots.actions" label="操作" :min-width="actionWidth">
        <template #default="{ row }"><div class="data-actions"><slot name="actions" :item="row" /></div></template>
      </ElTableColumn>
    </ElTable>
    <ProLoading v-if="loading" />
    <ElPagination v-if="paginate && items.length" v-model:current-page="page" v-model:page-size="size"
      class="data-pagination" layout="total, sizes, prev, pager, next" :pager-count="5"
      :page-sizes="[5, 10, 20, 50]" :total="items.length" />
  </div>
</template>

<script setup>
import ProfileImage from './ProfileImage.vue'
import { computed, ref, watch } from 'vue'
import { ElTable, ElTableColumn, ElPagination } from 'element-plus'
import 'element-plus/es/components/table/style/css'
import 'element-plus/es/components/pagination/style/css'
import ProLoading from './ProLoading.vue'
const props = defineProps({
  actionWidth: { type: Number, default: 232 },
  label: String, columns: Array, items: Array, loading: Boolean,
  empty: { type: String, default: '暂无数据' },
  paginate: { type: Boolean, default: true },
  queryKey: Number,
})
const page = ref(1)
const size = ref(5)
const totalPages = computed(() => Math.max(1, Math.ceil(props.items.length / size.value)))
const rows = computed(() => props.paginate ? props.items.slice((page.value - 1) * size.value, page.value * size.value) : props.items)
watch([size, () => props.queryKey], () => { page.value = 1 })
watch(totalPages, count => { page.value = Math.min(page.value, count) })
</script>
