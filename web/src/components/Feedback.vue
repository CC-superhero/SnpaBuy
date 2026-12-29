<template>
  <ElAlert v-if="message" :title="message" :type="error ? 'error' : 'success'" show-icon :closable="false" />
</template>

<script setup>
import { ElAlert } from 'element-plus'
defineProps({ message: { type: String, default: '' }, error: Boolean })
</script>
