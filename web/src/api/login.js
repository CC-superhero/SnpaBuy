import useUserStore from '@/store/modules/user'
import pinia from '@/store'
import request, { refreshIfNeeded } from '@/utils/request'
import { sendProfile } from '@/utils/profile'

export function login(data) {
  return request({ url: '/auth/login', method: 'post', data })
}

export function getInfo() {
  return request({ url: '/auth/me', method: 'post' })
}

export async function refreshPoints() {
  const store = useUserStore(pinia)
  const current = store.user
  const latest = await getInfo()
  // 切换账号或支付回执已更新余额时，不用较早发出的请求覆盖新值。
  if (current && store.user === current && current.id === latest.id) {
    store.updateUser({ ...current, points: latest.points })
  }
}

export function register(form) {
  return request({ url: '/auth/register', method: 'post', data: sendProfile(form) })
}

export function sendVerificationCode(phone, signal) {
  return request({ url: '/auth/verification-code', method: 'post', data: { phone }, signal })
}


const pending = new Map()
function once(path, send) {
  const key = path + ':' + useUserStore(pinia).generation
  if (!pending.has(key)) {
    pending.set(key, send().finally(() => pending.delete(key)))
  }
  return pending.get(key)
}
export const getContext = () => once('/auth/context', () =>
  refreshIfNeeded() || request.post('/auth/context', {}, { timeout: 10000 }))

export async function watchAccess(signal, receive) {
  const stream = await request.post('/auth/access-events', {}, {
    signal, responseType: 'stream', headers: { Accept: 'text/event-stream' }
  })
  const reader = stream.getReader()
  const decoder = new TextDecoder()
  let buffer = ''
  try {
    while (!signal.aborted) {
      const { done, value } = await reader.read()
      if (done) break
      const lines = (buffer + decoder.decode(value, { stream: true })).split('\n')
      buffer = lines.pop()
      for (const line of lines) if (line.startsWith('data:')) receive(line.slice(5).trim())
    }
  } finally {
    await reader.cancel().catch(() => {})
  }
}

export const signOut = () => once('/auth/logout', async () => {
  const store = useUserStore(pinia)
  const generation = store.generation
  try {
    await request.post('/auth/logout', {}, { timeout: 10000, generation })
  } finally {
    if (generation === store.generation) store.logout()
  }
})
