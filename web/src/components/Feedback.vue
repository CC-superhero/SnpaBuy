<template>
  <ElAlert v-if="message" :title="message" :type="error ? 'error' : 'success'" show-icon :closable="closable" />
</template>

<script setup>
import { ElAlert } from 'element-plus'
defineProps({ message: { type: String, default: '' }, error: Boolean, closable: Boolean })
</script>
