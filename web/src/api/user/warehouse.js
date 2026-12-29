import request from '@/utils/request'

export function listWarehouse(data) {
  return request({ url: '/user/warehouse', method: 'post', data })
}

export function listInventory(id, data) {
  return request({ url: '/user/inventory/list', method: 'post', data: { id, data } })
}

export function unlistInventory(id) {
  return request({ url: '/user/inventory/unlist', method: 'post', data: { id } })
}
