<template>
  <component :is="as" class="spotlight-card">
    <slot />
  </component>
</template>

<script setup>
defineProps({ as: { type: [String, Object], default: 'div' } })
</script>
