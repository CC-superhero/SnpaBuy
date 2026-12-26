import { reactive } from 'vue'

const saved = localStorage.getItem('snapbuy.user')
export const auth = reactive({
  token: localStorage.getItem('snapbuy.token') || '',
  user: saved ? JSON.parse(saved) : null,
})

export function setSession(result) {
  auth.token = result.token
  auth.user = result.user
  localStorage.setItem('snapbuy.token', result.token)
  localStorage.setItem('snapbuy.user', JSON.stringify(result.user))
}

export function updateUser(user) {
  auth.user = user
  localStorage.setItem('snapbuy.user', JSON.stringify(user))
}

export function clearSession() {
  auth.token = ''
  auth.user = null
  localStorage.removeItem('snapbuy.token')
  localStorage.removeItem('snapbuy.user')
}
