<template>
  <ElForm ref="formRef" :model="model" scroll-to-error @submit.prevent="submit">
    <slot />
  </ElForm>
</template>

<script setup>
import { ref } from 'vue'
import { ElForm } from 'element-plus'

const props = defineProps({ model: Object })
const emit = defineEmits(['submit'])
const formRef = ref(null)

async function validateField(field) {
  return formRef.value.validateField(field).catch(() => false)
}

async function submit() {
  if (!props.model || (await validateField())) emit('submit')
}

defineExpose({ validateField })
</script>
