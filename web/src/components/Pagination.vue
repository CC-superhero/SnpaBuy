<template>
  <ElPagination
    v-if="total"
    v-model:current-page="page"
    v-model:page-size="size"
    class="data-pagination"
    background
    :disabled="loading"
    :layout="fixedSize ? 'total, prev, pager, next, jumper' : 'total, sizes, prev, pager, next, jumper'"
    :pager-count="5"
    :page-sizes="[5, 10, 20, 50]"
    :total="total"
  />
</template>

<script setup>
import { ElPagination } from 'element-plus'

defineProps({ total: Number, loading: Boolean, fixedSize: Boolean })
const page = defineModel('page', { type: Number, required: true })
const size = defineModel('size', { type: Number, required: true })
</script>
