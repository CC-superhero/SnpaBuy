<template>
  <div class="field-wrap">
    <span v-if="label" class="field-label">{{ label }}<em v-if="required">*</em></span>
    <ElDatePicker v-if="type === 'date' || type === 'datetime-local'" class="field-control"
      :type="type === 'date' ? 'date' : 'datetime'" :aria-label="ariaLabel || label"
      :format="type === 'date' ? 'YYYY-MM-DD' : 'YYYY-MM-DD HH:mm'"
      :value-format="type === 'date' ? 'YYYY-MM-DD' : 'YYYY-MM-DDTHH:mm'"
      :model-value="modelValue" :placeholder="placeholder" :disabled="disabled"
      @update:model-value="$emit('update:modelValue', $event || '')" />
    <ElInput v-else class="field-control" :aria-label="ariaLabel || label" :type="type"
      :model-value="modelValue" :placeholder="placeholder" :required="required" :disabled="disabled"
      :min="min" :max="max" :step="step" :autocomplete="autocomplete" :show-password="type === 'password'"
      @update:model-value="$emit('update:modelValue', $event)" />
  </div>
</template>

<script setup>
import { ElDatePicker, ElInput } from 'element-plus'
import 'element-plus/es/components/input/style/css'
import 'element-plus/es/components/date-picker/style/css'
defineProps({
  modelValue: { type: [String, Number], default: '' }, label: { type: String, default: '' }, ariaLabel: String,
  type: { type: String, default: 'text' }, placeholder: { type: String, default: '' },
  required: { type: Boolean, default: false }, min: { type: String, default: undefined }, max: [String, Number],
  step: { type: String, default: undefined }, autocomplete: { type: String, default: undefined }, disabled: Boolean,
})
defineEmits(['update:modelValue'])
</script>
