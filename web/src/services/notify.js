import { ElMessage } from 'element-plus'
import 'element-plus/es/components/message/style/css'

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
