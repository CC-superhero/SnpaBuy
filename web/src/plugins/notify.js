import { ElMessage, ElMessageBox } from 'element-plus'

let current

export function notify(message, type = 'success') {
  current?.close()
  const handle = ElMessage({
    message, type, customClass: 'operation-message',
    offset: window.innerWidth > 650 ? 24 : Math.min(108, Math.round(window.innerHeight * 0.12)),
    duration: type === 'success' ? 3500 : 6000,
    showClose: true,
    onClose: () => { if (current === handle) current = null },
  })
  current = handle
}

export function confirmAction(message) {
  return ElMessageBox.confirm(message, '系统提示', {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
    closeOnClickModal: false
  }).then(() => true, () => false)
}
