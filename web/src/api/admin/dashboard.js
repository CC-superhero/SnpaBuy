import request from '@/utils/request'

export function getDashboard() {
  return request({ url: '/admin/dashboard', method: 'post' })
}

export function getCharts() {
  return request({ url: '/admin/dashboard/charts', method: 'post' })
}

export function listOperations() {
  return request({ url: '/admin/operations', method: 'post' })
}
