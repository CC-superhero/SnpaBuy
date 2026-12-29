import request from '@/utils/request'

export function getProduct(id, signal) {
  return request({ url: '/products/detail', method: 'post', data: { id }, signal })
}

export function getMarketItem(id) {
  return request({ url: '/market/detail', method: 'post', data: { id } })
}

export function listProducts(filters, page, market = false, signal) {
  const data = Object.fromEntries(Object.entries(filters).filter(([, value]) => value != null && value !== ''))
  return request({
    url: market ? '/market/page' : '/products/storefront',
    method: 'post',
    data: { ...data, page },
    signal
  })
}
