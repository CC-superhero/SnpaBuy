<template>
  <span ref="container" class="profile-image-root" :class="{ 'has-custom-fallback': hasCustomFallback }" :aria-busy="loading">
    <span v-if="url" class="profile-image-click-target" @click.stop="openOriginal">
      <ElImage class="profile-image-element" :src="url" :alt="alt || ''" :fit="fit"
        decoding="async" referrerpolicy="no-referrer" @load="imageLoaded" @error="imageFailed">
      <template #placeholder>
        <span class="profile-image-placeholder" aria-hidden="true">
          <ElIcon><Picture /></ElIcon><small>图片加载中</small>
        </span>
      </template>
      <template #error>
        <span class="profile-image-placeholder">
          <ElIcon v-if="!hasCustomFallback"><Picture /></ElIcon><small>{{ fallback }}</small>
        </span>
      </template>
      </ElImage>
    </span>
    <span v-else class="profile-image-placeholder" :class="{ 'is-loading': loading }">
      <ElIcon v-if="!hasCustomFallback"><Picture /></ElIcon>
      <small>{{ loading || (props.src && !failed) ? '图片加载中' : fallback }}</small>
    </span>
  </span>
  <ElImageViewer v-if="originalOpen && originalUrl" :url-list="[originalUrl]" teleported
    :zoom-rate="1.2" :min-scale="0.2" :max-scale="7" @close="originalOpen = false" />
</template>

<script setup>
import { ElIcon, ElImage, ElImageViewer } from 'element-plus'
import 'element-plus/es/components/image/style/css'
import 'element-plus/es/components/image-viewer/style/css'
import { notify } from '../services/notify'
import { Picture } from '@element-plus/icons-vue'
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
  requestTimeout = setTimeout(() => request.abort(), 12000)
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
    if (url.value) displayTimeout = setTimeout(() => imageFailed(), 12000)
  } catch {
    if (id === loadId) {
      url.value = ''
      failed.value = true
    }
  } finally {
    if (id === loadId) {
      clearTimeout(requestTimeout)
      requestTimeout = null
      loading.value = false
    }
  }
}

async function openOriginal() {
  if (!props.src) return
  originalOpen.value = true
  if (originalUrl.value) return
  if (props.src instanceof File) {
    originalObjectUrl = URL.createObjectURL(props.src)
    originalUrl.value = originalObjectUrl
    return
  }
  if (!/^\/api\/images\//.test(props.src)) {
    originalUrl.value = props.src
    return
  }
  const request = new AbortController()
  try {
    const image = await loadImage(props.src, request.signal, true)
    if (!(image instanceof Blob)) throw new Error('原图不可用')
    originalObjectUrl = URL.createObjectURL(image)
    originalUrl.value = originalObjectUrl
  } catch {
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
  if (displayTimeout) clearTimeout(displayTimeout)
  displayTimeout = null
  failed.value = true
  url.value = ''
  if (objectUrl) URL.revokeObjectURL(objectUrl)
  objectUrl = ''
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
.profile-image-root { display: block; width: 100%; min-width: 0; min-height: 0; overflow: hidden; }
.profile-image-placeholder { display: flex; width: 100%; height: 100%; flex-direction: column; align-items: center; justify-content: center; gap: 6px; color: #8392a8; background: #eef3f9; font-size: 12px; }
.profile-image-placeholder :deep(.el-icon) { font-size: 22px; }
.profile-image-placeholder small { font-size: inherit; }
.has-custom-fallback > .profile-image-placeholder { color: inherit; background: transparent; }
.has-custom-fallback > .profile-image-placeholder small { font-size: inherit; }
.is-loading { color: #8b98aa; }
.profile-image-click-target { display: block; width: 100%; height: 100%; cursor: zoom-in; }
.profile-image-element { display: block; width: 100%; height: 100%; }
.profile-image-element :deep(.el-image__inner) { display: block; width: 100%; height: 100%; }
</style>
