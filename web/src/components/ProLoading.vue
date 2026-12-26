<template>
  <div class="pro-loading" role="status">
    <span v-loading="true" class="loading-spinner" element-loading-background="transparent" aria-hidden="true"></span>
    <slot>加载中…</slot>
  </div>
</template>

<script setup>
import { ElLoading } from 'element-plus'
import 'element-plus/es/components/loading/style/css'
const vLoading = ElLoading.directive
</script>
