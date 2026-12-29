import request from '@/utils/request'
import { sendProfile } from '@/utils/profile'

export function listUsers(data) {
  return request({ url: '/admin/users', method: 'post', data })
}

export function getUser(id) {
  return request({ url: '/admin/users/detail', method: 'post', data: { id } })
}

export function updateUser(id, form) {
  return request({ url: '/admin/users/update', method: 'post', data: sendProfile(form, id) })
}

export function delUser(id) {
  return request({ url: '/admin/users/delete', method: 'post', data: { id } })
}

export function banUser(id) {
  return request({ url: '/admin/users/ban', method: 'post', data: { id } })
}

export function activateUser(id) {
  return request({ url: '/admin/users/activate', method: 'post', data: { id } })
}

export function grantPoints(id, data) {
  return request({ url: '/admin/users/points', method: 'post', data: { id, data } })
}

export function grantCoupon(id, data) {
  return request({ url: '/admin/users/coupons', method: 'post', data: { id, data } })
}
