import request from '@/utils/request'

export function listProducts() {
  return request({ url: '/admin/products', method: 'post' })
}

export function addProduct(data) {
  return request({ url: '/admin/products/create', method: 'post', data })
}

export function updateProduct(id, data) {
  return request({ url: '/admin/products/update', method: 'post', data: { id, data } })
}

export function setProductOnline(id, data) {
  return request({ url: '/admin/products/online', method: 'post', data: { id, data: Number(data) } })
}

export function delProduct(id) {
  return request({ url: '/admin/products/delete', method: 'post', data: { id } })
}

export function uploadProductImage(file) {
  const data = new FormData()
  data.append('file', file)
  return request({ url: '/admin/products/image', method: 'post', data })
}
