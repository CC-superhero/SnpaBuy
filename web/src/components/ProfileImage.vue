<template>
  <span ref="container" class="profile-image-root" :class="{ 'has-custom-fallback': hasCustomFallback }" :aria-busy="loading">
    <span v-if="url" class="profile-image-click-target" @click.stop="openOriginal">
      <ElImage class="profile-image-element" :src="url" :alt="alt || ''" :fit="fit"
        decoding="async" referrerpolicy="no-referrer" @load="imageLoaded" @error="imageFailed">
      <template #placeholder>
        <span class="profile-image-placeholder" aria-hidden="true">{{ hasCustomFallback ? fallback : '' }}</span>
      </template>
      </ElImage>
    </span>
    <span v-else-if="failed && !hasCustomFallback" class="profile-image-placeholder image-retry"
      role="button" tabindex="0" title="图片加载失败，点击重试" aria-label="图片加载失败，点击重试"
      @click.stop="startImage(src)" @keydown.enter.stop.prevent="startImage(src)" @keydown.space.stop.prevent="startImage(src)">
      <ElIcon><RefreshRight /></ElIcon>
      <small>加载失败</small><small class="retry-hint">点击重试</small>
    </span>
    <span v-else-if="src && !failed && !hasCustomFallback" class="profile-image-placeholder" aria-hidden="true"></span>
    <span v-else class="profile-image-placeholder">
      <ElIcon v-if="!hasCustomFallback"><Picture /></ElIcon>
      <small>{{ fallback }}</small>
    </span>
    <Teleport v-if="originalOpen && originalUrl" to="body">
      <ImagePreview :src="originalUrl" :name="alt" @close="originalOpen = false" />
    </Teleport>
  </span>
</template>

<script setup>
import { ElIcon, ElImage } from 'element-plus'
import 'element-plus/es/components/image/style/css'
import ImagePreview from './ImagePreview.vue'
import { notify } from '../services/notify'
import { Picture, RefreshRight } from '@element-plus/icons-vue'
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { loadImage } from '../services/api'

const props = defineProps({
  src: { type: [String, File], default: '' },
  alt: { type: String, default: '' },
  fallback: { type: String, default: '暂无图片' },
  fit: { type: String, default: 'cover' },
})
const container = ref(null)
const url = ref('')
const loading = ref(false)
const failed = ref(false)
const hasCustomFallback = computed(() => props.fallback !== '暂无图片')
let observer
let controller
let requestTimeout
let displayTimeout
let observerFallback
let objectUrl = ''
let loadId = 0
const originalOpen = ref(false)
const originalUrl = ref('')
let originalObjectUrl = ''

async function resolveImage(src) {
  if (observerFallback) clearTimeout(observerFallback)
  observerFallback = null
  const id = ++loadId
  const request = new AbortController()
  controller = request
  requestTimeout = setTimeout(imageFailed, 12000)
  loading.value = true
  failed.value = false
  try {
    const image = src instanceof File ? src : await loadImage(src, request.signal)
    if (id !== loadId || request.signal.aborted) return
    if (image instanceof Blob) {
      objectUrl = URL.createObjectURL(image)
      url.value = objectUrl
    } else if (image) url.value = image
    else failed.value = true
    if (url.value) displayTimeout = setTimeout(imageFailed, 12000)
  } catch {
    if (id === loadId) imageFailed()
  } finally {
    if (id === loadId) {
      clearTimeout(requestTimeout)
      requestTimeout = null
      loading.value = false
    }
  }
}

async function openOriginal() {
  if (!url.value || originalOpen.value) return
  originalOpen.value = true
  if (originalUrl.value) return
  if (props.src instanceof File || !/^\/api\/images\//.test(props.src)) {
    originalUrl.value = url.value
    return
  }
  const id = loadId
  try {
    const image = await loadImage(props.src, controller.signal, true)
    if (id !== loadId) return
    if (!(image instanceof Blob)) throw new Error('原图不可用')
    originalObjectUrl = URL.createObjectURL(image)
    originalUrl.value = originalObjectUrl
  } catch {
    if (id !== loadId) return
    originalOpen.value = false
    notify('原图加载失败，请稍后重试', 'error')
  }
}

function resetImage() {
  loadId++
  if (requestTimeout) clearTimeout(requestTimeout)
  if (displayTimeout) clearTimeout(displayTimeout)
  requestTimeout = null
  displayTimeout = null
  if (observerFallback) clearTimeout(observerFallback)
  observerFallback = null
  observer?.disconnect()
  observer = null
  controller?.abort()
  if (objectUrl) URL.revokeObjectURL(objectUrl)
  if (originalObjectUrl) URL.revokeObjectURL(originalObjectUrl)
  objectUrl = ''
  originalObjectUrl = ''
  originalUrl.value = ''
  originalOpen.value = false
  url.value = ''
  loading.value = false
  failed.value = false
}

function imageLoaded() {
  if (displayTimeout) clearTimeout(displayTimeout)
  displayTimeout = null
}

function imageFailed() {
  resetImage()
  failed.value = true
}

function startImage(src) {
  resetImage()
  if (!src) return
  // 本地预览和内置小图直接显示，大图仅在接近可视区域时请求。
  if (src instanceof File || src.startsWith('/images/') || !('IntersectionObserver' in window)) {
    resolveImage(src)
    return
  }
  const bounds = container.value?.getBoundingClientRect()
  if (bounds && bounds.bottom >= -480 && bounds.top <= window.innerHeight + 480) {
    resolveImage(src)
    return
  }
  observer = new IntersectionObserver(([entry], current) => {
    if (!entry?.isIntersecting || current !== observer) return
    current.disconnect()
    observer = null
    resolveImage(src)
  }, { rootMargin: '480px 0px', scrollMargin: '480px 0px' })
  observer.observe(container.value)
  // Some nested scrolling containers can miss an IntersectionObserver notification.
  observerFallback = setTimeout(() => {
    if (!observer) return
    const bounds = container.value?.getBoundingClientRect()
    if (!bounds || bounds.bottom < -480 || bounds.top > window.innerHeight + 480) return
    observer.disconnect()
    observer = null
    resolveImage(src)
  }, 1500)
}

onMounted(() => startImage(props.src))
watch(() => props.src, startImage, { flush: 'post' })
onBeforeUnmount(resetImage)
</script>

<style scoped>
.profile-image-root { display: block; min-width: 0; min-height: 0; overflow: hidden; }
.profile-image-placeholder { display: flex; width: 100%; height: 100%; flex-direction: column; align-items: center; justify-content: center; gap: 6px; color: #8392a8; background: #eef3f9; font-size: 12px; }
.profile-image-placeholder :deep(.el-icon) { font-size: 22px; }
.profile-image-placeholder small { font-size: inherit; }
.image-retry { cursor: pointer; color: #526782; line-height: 1.2; }
.retry-hint { color: #2563eb; }
.data-list-image .profile-image-placeholder { font-size: 10px; line-height: 1.2; gap: 3px; }
.data-list-image .profile-image-placeholder :deep(.el-icon) { font-size: 16px; }
.data-list-image .retry-hint { display: none; }
.has-custom-fallback .profile-image-placeholder { color: inherit; background: transparent; font-size: inherit; }
.has-custom-fallback > .profile-image-placeholder small { font-size: inherit; }
.profile-image-click-target { display: block; width: 100%; height: 100%; cursor: zoom-in; }
.profile-image-element { display: block; width: 100%; height: 100%; }
.profile-image-element :deep(.el-image__inner) { display: block; width: 100%; height: 100%; }
</style>
