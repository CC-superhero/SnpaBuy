<template>
  <p v-if="message" class="feedback" :class="{ 'feedback-error': error }">{{ message }}</p>
</template>
<script setup>
defineProps({ message: { type: String, default: '' }, error: Boolean })
</script>
