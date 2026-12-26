<template>
  <ElDropdown trigger="click" placement="bottom-end" max-height="58vh">
    <button type="button" :class="triggerClass" :aria-label="label">
      <slot name="trigger" />
      <svg class="select-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="m6 9 6 6 6-6" /></svg>
    </button>
    <template #dropdown>
      <ElDropdownMenu class="account-options"><slot /></ElDropdownMenu>
    </template>
  </ElDropdown>
</template>

<script setup>
import { ElDropdown, ElDropdownMenu } from 'element-plus'
import 'element-plus/es/components/dropdown/style/css'
defineProps({ label: String, triggerClass: String })
</script>
