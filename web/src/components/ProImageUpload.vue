<template>
  <div class="image-upload-field" :class="{ compact }">
    <span class="field-label">{{ label }}</span>
    <div class="image-upload-control">
      <div class="image-upload-preview">
        <ProfileImage v-if="file || imageUrl" :src="file || imageUrl" :alt="`${label}预览`" fallback="图片加载中或不可用" />
        <span v-else>选择图片后在这里预览</span>
      </div>
      <div class="image-upload-actions">
        <ElUpload ref="upload" :auto-upload="false" :show-file-list="false" :on-change="selectFile"
          accept=".jpg,.jpeg,.png,.gif,.webp,.bmp,.avif,image/jpeg,image/png,image/gif,image/webp,image/bmp,image/avif">
          <ProButton tone="secondary" :aria-label="'选择' + label">{{ file || imageUrl ? '更换图片' : '从设备选择图片' }}</ProButton>
        </ElUpload>
        <ProButton v-if="compact && (file || imageUrl)" tone="secondary" @click="clear">移除</ProButton>
        <p>支持 JPG、PNG、GIF、WebP、BMP、AVIF，单张不超过 10 MB。</p>
        <p v-if="file || imageUrl?.name" class="image-upload-filename">已选择：{{ (file || imageUrl).name }}</p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { ElUpload } from 'element-plus'
import 'element-plus/es/components/upload/style/css'
import ProfileImage from './ProfileImage.vue'
import ProButton from './ProButton.vue'

const upload = ref(null)
defineProps({
  label: { type: String, default: '商品图片' },
  imageUrl: { type: [String, File], default: '' },
  file: { type: File, default: null },
  compact: Boolean,
})
const emit = defineEmits(['select', 'error'])
function clear() {
  emit('select', '')
  emit('error', '')
}

function selectFile({ raw: file }) {
  upload.value.clearFiles()
  if (!file) return
  if (file.size > 10 * 1024 * 1024) {
    emit('error', '图片不能超过 10 MB')
    return
  }
  if (!/\.(jpe?g|png|gif|webp|bmp|avif)$/i.test(file.name) && !/^image\/(jpeg|png|gif|webp|bmp|avif)$/i.test(file.type)) {
    emit('error', '请选择 JPG、PNG、GIF、WebP、BMP 或 AVIF 图片')
    return
  }
  emit('select', file)
  emit('error', '')
}
</script>
