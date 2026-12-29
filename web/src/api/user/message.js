import request from '@/utils/request'

export function listMessages() {
  return request({ url: '/user/messages', method: 'post' })
}

export function readMessage(id) {
  return request({ url: '/user/messages/read', method: 'post', data: { id } })
}
