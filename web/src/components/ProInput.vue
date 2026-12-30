<template>
  <component
    :is="prop ? ElFormItem : 'div'"
    class="field-wrap"
    @focusin="ensureInputFocus"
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
      ref="inputRef"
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
      :maxlength="maxlength"
      :step="step"
      :autocomplete="autocomplete"
      :show-password="type === 'password'"
      @click="ensureInputFocus"
      @update:model-value="$emit('update:modelValue', $event)"
    >
      <template v-if="prepend" #prepend>{{ prepend }}</template>
    </ElInput>
  </component>
</template>

<script setup>
import { ref } from 'vue'
import { ElDatePicker, ElFormItem, ElInput } from 'element-plus'
import { businessMinute, usesDeviceZone } from '@/utils/format'

const inputRef = ref(null)

// 点击内边距时，焦点可能停在 ElInput 的外层而非可编辑元素。
function ensureInputFocus() {
  const field = inputRef.value?.ref
  if (field && !field.disabled && document.activeElement !== field) field.focus({ preventScroll: true })
}

// 选择器按设备本地刻度读取 Date；只传业务日历上的年月日和时分。
const pickerNow = () => new Date(businessMinute())
const businessShortcuts = [{ text: '此刻', value: pickerNow }]

defineProps({
  prop: String,
  prefixIcon: Object,
  prepend: String,
  maxlength: Number,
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
