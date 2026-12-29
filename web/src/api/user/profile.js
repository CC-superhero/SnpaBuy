import request from '@/utils/request'
import { sendProfile } from '@/utils/profile'

export function getProfile() {
  return request({ url: '/user/profile', method: 'post' })
}

export function updateProfile(form) {
  return request({ url: '/user/profile/update', method: 'post', data: sendProfile(form) })
}

export function listCoupons() {
  return request({ url: '/user/coupons', method: 'post' })
}

export function listPoints() {
  return request({ url: '/user/points', method: 'post' })
}

export function getSettings() {
  return request({ url: '/user/settings', method: 'post' })
}
