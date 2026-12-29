import request from '@/utils/request'

export function listOrders(data) {
  return request({ url: '/admin/orders', method: 'post', data })
}
