<template>
  <div class="field-wrap pro-select-field">
    <span v-if="label">{{ label }}</span>
    <ElSelect
      class="pro-select"
      :model-value="modelValue"
      :aria-label="label || ariaLabel"
      :placeholder="placeholder || (label ? '请选择' + label : '请选择')"
      :clearable="clearable"
      :value-on-clear="() => ''"
      :empty-values="[null, undefined, '']"
      @update:model-value="$emit('update:modelValue', $event)"
    >
      <ElOption v-for="option in options" :key="option.value" :value="option.value" :label="option.label" />
    </ElSelect>
  </div>
</template>

<script setup>
import { ElSelect, ElOption } from 'element-plus'
defineProps({
  modelValue: [String, Number],
  label: String,
  ariaLabel: String,
  placeholder: String,
  options: Array,
  clearable: Boolean
})
defineEmits(['update:modelValue'])
</script>
