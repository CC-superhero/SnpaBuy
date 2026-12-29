import request from '@/utils/request'

export function listUserInventory(id) {
  return request({ url: '/admin/users/inventory', method: 'post', data: { id } })
}

export function transferInventory(id, data) {
  return request({ url: '/admin/inventory/transfer', method: 'post', data: { id, data } })
}

export function adjustInventory(id, data) {
  return request({ url: '/admin/inventory/quantity', method: 'post', data: { id, data } })
}

export function delInventory(id) {
  return request({ url: '/admin/inventory/delete', method: 'post', data: { id } })
}

export function forceList(id) {
  return request({ url: '/admin/inventory/list', method: 'post', data: { id } })
}

export function forceUnlist(id) {
  return request({ url: '/admin/inventory/unlist', method: 'post', data: { id } })
}
