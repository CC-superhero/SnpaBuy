<template>
  <ElButton
    class="button pro-button"
    :tag="to && !disabled && !loading ? RouterLink : 'button'"
    :to="disabled || loading ? undefined : to"
    :class="[`button-${tone}`, { 'button-wide': wide }]"
    :disabled="disabled"
    :loading="loading"
    :native-type="type"
  >
    <slot />
  </ElButton>
</template>

<script setup>
import { RouterLink } from 'vue-router'
import { ElButton } from 'element-plus'

defineProps({
  tone: { type: String, default: 'primary' },
  type: { type: String, default: 'button' },
  to: [String, Object],
  wide: Boolean,
  disabled: Boolean,
  loading: Boolean
})
</script>
