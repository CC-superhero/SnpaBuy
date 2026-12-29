import request from '@/utils/request'

export function system(path, data = {}) {
  return request({ url: '/admin/system/' + path, method: 'post', data })
}
