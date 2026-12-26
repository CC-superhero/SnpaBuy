<template>
  <div class="field-wrap">
    <span v-if="label" class="field-label">{{ label }}</span>
    <ElInput type="textarea" :aria-label="label" :model-value="modelValue" :placeholder="placeholder"
      :rows="3" @update:model-value="$emit('update:modelValue', $event)" />
  </div>
</template>
<script setup>
import { ElInput } from 'element-plus'
import 'element-plus/es/components/input/style/css'
defineProps({ modelValue: { type: String, default: '' }, label: { type: String, default: '' }, placeholder: { type: String, default: '' } })
defineEmits(['update:modelValue'])
</script>
