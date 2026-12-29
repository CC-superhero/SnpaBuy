<template>
  <component
    :is="prop ? ElFormItem : 'div'"
    class="field-wrap"
    :prop="prop"
    :rules="prop && required ? [{ required: true, message: '请填写' + label, trigger: 'blur' }] : undefined"
  >
    <span v-if="label" class="field-label">{{ label }}<em v-if="required">*</em></span>
    <ElDatePicker
      v-if="type === 'date' || type === 'datetime-local'"
      class="field-control"
      :type="type === 'date' ? 'date' : 'datetime'"
      :aria-label="ariaLabel || label"
      :format="type === 'date' ? 'YYYY-MM-DD' : 'YYYY-MM-DD HH:mm'"
      :value-format="type === 'date' ? 'YYYY-MM-DD' : 'YYYY-MM-DDTHH:mm'"
      :default-value="usesDeviceZone() ? undefined : pickerNow()"
      :show-now="usesDeviceZone()"
      :shortcuts="type === 'datetime-local' && !usesDeviceZone() ? businessShortcuts : undefined"
      :model-value="modelValue"
      :placeholder="placeholder"
      :disabled="disabled"
      @update:model-value="$emit('update:modelValue', $event || '')"
    />
    <ElInput
      v-else
      class="field-control"
      :aria-label="ariaLabel || label"
      :type="type"
      :model-value="modelValue"
      :placeholder="placeholder"
      :required="required && !prop"
      :clearable="clearable"
      :prefix-icon="prefixIcon"
      :disabled="disabled"
      :min="min"
      :max="max"
      :step="step"
      :autocomplete="autocomplete"
      :show-password="type === 'password'"
      @update:model-value="$emit('update:modelValue', $event)"
    />
  </component>
</template>

<script setup>
import { ElDatePicker, ElFormItem, ElInput } from 'element-plus'
import { businessMinute, usesDeviceZone } from '@/utils/format'

// 选择器按设备本地刻度读取 Date；只传业务日历上的年月日和时分。
const pickerNow = () => new Date(businessMinute())
const businessShortcuts = [{ text: '此刻', value: pickerNow }]

defineProps({
  prop: String,
  prefixIcon: Object,
  clearable: Boolean,
  modelValue: { type: [String, Number], default: '' },
  label: { type: String, default: '' },
  ariaLabel: String,
  type: { type: String, default: 'text' },
  placeholder: { type: String, default: '' },
  required: { type: Boolean, default: false },
  min: { type: String, default: undefined },
  max: [String, Number],
  step: { type: String, default: undefined },
  autocomplete: { type: String, default: undefined },
  disabled: Boolean
})
defineEmits(['update:modelValue'])
</script>
