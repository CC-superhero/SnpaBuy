<template>
  <ElButton class="button" :class="[`button-${tone}`, { 'button-wide': wide }]"
    :disabled="disabled || loading" :loading="loading" :native-type="type">
    <slot />
  </ElButton>
</template>

<script setup>
import { ElButton } from 'element-plus'
import 'element-plus/es/components/button/style/css'
defineProps({ tone: { type: String, default: 'primary' }, wide: Boolean, disabled: Boolean, loading: Boolean, type: { type: String, default: 'button' } })
</script>
