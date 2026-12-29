import request from '@/utils/request'

export function listOrders(data) {
  return request({ url: '/user/orders', method: 'post', data })
}

export function purchaseProduct(id, data) {
  return request({ url: '/user/products/purchase', method: 'post', data: { id, data } })
}
