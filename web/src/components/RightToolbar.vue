<template>
  <div class="right-toolbar">
    <slot />
    <ElTooltip v-if="showSearch !== undefined" :content="searchTitle">
      <ElButton circle :icon="Search" :aria-label="searchTitle" @click="showSearch = !showSearch" />
    </ElTooltip>
    <ElTooltip content="刷新">
      <ElButton circle :icon="Refresh" :loading="loading" :disabled="disabled" aria-label="刷新" @click="$emit('refresh')" />
    </ElTooltip>
    <ElPopover v-if="columns.length" placement="bottom-end" trigger="click" title="列展示" :width="180">
      <template #reference>
        <ElButton circle :icon="Menu" aria-label="显隐列" title="显隐列" />
      </template>
      <ElCheckboxGroup v-model="visibleKeys" :min="1" class="column-options">
        <ElCheckbox v-for="col in columns" :key="col.key" :value="col.key">{{ col.label }}</ElCheckbox>
      </ElCheckboxGroup>
    </ElPopover>
  </div>
</template>

<script setup>
import { computed } from 'vue'
import { ElButton, ElCheckbox, ElCheckboxGroup, ElPopover, ElTooltip } from 'element-plus'
import { Menu, Refresh, Search } from '@element-plus/icons-vue'

defineProps({ columns: { type: Array, default: () => [] }, loading: Boolean, disabled: Boolean })
defineEmits(['refresh'])
const showSearch = defineModel('showSearch', { type: Boolean, default: undefined })
const visibleKeys = defineModel('visibleKeys', { type: Array })
const searchTitle = computed(() => (showSearch.value ? '隐藏搜索' : '显示搜索'))
</script>
