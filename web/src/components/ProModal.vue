<template>
  <ElDialog
    :model-value="open"
    class="modal-panel"
    :class="{ compact }"
    :title="title"
    append-to-body
    destroy-on-close
    :transition="{ name: 'dialog-fade', css: false }"
    draggable
    :close-on-click-modal="false"
    :show-close="!busy"
    :close-on-press-escape="!busy"
    @update:model-value="(value) => !value && $emit('close')"
  >
    <div class="modal-body" :class="{ 'is-loading': loading }" :aria-busy="loading">
      <slot />
      <ProLoading v-if="loading" class="modal-loading" />
    </div>
  </ElDialog>
</template>

<script setup>
import { ElDialog } from 'element-plus'
import ProLoading from './ProLoading.vue'
defineProps({ open: Boolean, title: String, loading: Boolean, busy: Boolean, compact: Boolean })
defineEmits(['close'])
</script>
