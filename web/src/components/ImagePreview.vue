<template>
  <div class="image-preview-host">
    <ElDialog :model-value="true" title="图片预览" class="image-preview" modal-class="image-preview-mask"
      align-center @closed="$emit('close')"
      @keydown.up.prevent="zoomBy(1.2)" @keydown.down.prevent="zoomBy(1 / 1.2)" @keydown.space.self.prevent="fit">
      <template #header>
        <ElIcon><Picture /></ElIcon>
        <strong>图片预览</strong>
        <span v-if="name" class="image-preview-name" :title="name">{{ name }}</span>
      </template>
      <div ref="stage" class="image-preview-stage" @wheel.prevent="zoomBy($event.deltaY < 0 ? 1.2 : 1 / 1.2)"
        @pointerdown="startDrag" @pointermove="drag" @lostpointercapture="origin = null">
        <span v-if="failed">原图加载失败，请关闭后重试</span>
        <img v-else :src="src" :alt="name" :width="displayWidth" draggable="false"
          @load="ready" @error="failed = true" />
      </div>
      <template #footer>
        <div class="image-preview-tools" role="group" aria-label="图片操作">
          <ElButton circle text :icon="ZoomOut" title="缩小" aria-label="缩小" :disabled="!scale || zoom <= 0.2" @click="zoomBy(1 / 1.2)" />
          <span>{{ scale ? Math.round(scale * zoom * 100) + '%' : '—' }}</span>
          <ElButton circle text :icon="ZoomIn" title="放大" aria-label="放大" :disabled="!scale || zoom >= 7" @click="zoomBy(1.2)" />
          <i></i>
          <ElButton circle text :icon="FullScreen" title="适应画面" aria-label="适应画面" :disabled="!scale" @click="fit" />
          <i></i>
          <ElButton circle text :icon="RefreshLeft" title="向左旋转" aria-label="向左旋转" :disabled="!scale" @click="rotate(-90)" />
          <ElButton circle text :icon="RefreshRight" title="向右旋转" aria-label="向右旋转" :disabled="!scale" @click="rotate(90)" />
        </div>
      </template>
    </ElDialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, ref } from 'vue'
import { ElButton, ElDialog, ElIcon } from 'element-plus'
import { FullScreen, Picture, RefreshLeft, RefreshRight, ZoomIn, ZoomOut } from '@element-plus/icons-vue'
import 'element-plus/es/components/button/style/css'
import 'element-plus/es/components/dialog/style/css'

defineProps({ src: { type: String, required: true }, name: String })
defineEmits(['close'])

const stage = ref(null)
const failed = ref(false)
const scale = ref(0)
const zoom = ref(1)
const angle = ref(0)
const x = ref(0)
const y = ref(0)
const displayWidth = ref(0)
const transform = computed(() => `translate(${x.value}px, ${y.value}px) rotate(${angle.value}deg) scale(${zoom.value})`)
let origin
let observer
let image

function ready(event) {
  image = event.target
  observer = new ResizeObserver(fit)
  observer.observe(stage.value)
  fit()
}

function fit() {
  if (!stage.value || !image) return
  const { naturalWidth: w, naturalHeight: h } = image
  const sideways = angle.value % 180 !== 0
  scale.value = Math.min(stage.value.clientWidth / (sideways ? h : w), stage.value.clientHeight / (sideways ? w : h))
  displayWidth.value = Math.round(w * scale.value)
  zoom.value = 1
  x.value = y.value = 0
}

function rotate(degrees) {
  angle.value += degrees
  fit()
}

function zoomBy(factor) {
  if (!scale.value) return
  const next = Math.min(7, Math.max(0.2, zoom.value * factor))
  x.value *= next / zoom.value
  y.value *= next / zoom.value
  zoom.value = next
}

function startDrag(event) {
  if (!event.isPrimary || event.button !== 0 || !scale.value) return
  stage.value.setPointerCapture(event.pointerId)
  origin = { x: event.clientX - x.value, y: event.clientY - y.value }
}

function drag(event) {
  if (!origin || !stage.value.hasPointerCapture(event.pointerId)) return
  x.value = event.clientX - origin.x
  y.value = event.clientY - origin.y
}

onBeforeUnmount(() => observer?.disconnect())
</script>

<style>
.image-preview-stage img { transform: v-bind(transform); }
</style>
