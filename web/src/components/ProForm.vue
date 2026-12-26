<template>
  <ElForm @submit.prevent="$emit('submit')"><slot /></ElForm>
</template>

<script setup>
import { ElForm } from 'element-plus'
import 'element-plus/es/components/form/style/css'
defineEmits(['submit'])
</script>
