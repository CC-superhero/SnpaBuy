import request from '@/utils/request'

export function getSettings() {
  return request({ url: '/admin/settings', method: 'post' })
}

export function updateSettings(data) {
  return request({ url: '/admin/settings/update', method: 'post', data })
}
