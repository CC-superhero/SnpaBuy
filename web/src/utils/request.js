import axios from 'axios'
import { setBusinessZone } from './format'
import pinia from '@/store'
import useUserStore from '@/store/modules/user'

const request = axios.create({
  baseURL: '/api',
  adapter: 'fetch',
  fetchOptions: { referrerPolicy: 'no-referrer', redirect: 'error' }
})

const messages = {
  401: '登录已失效，请重新登录',
  403: '当前账号没有访问权限',
  404: '请求的服务暂不可用',
  500: '服务器暂时无法处理请求'
}

// 商城接口只允许固定路径，业务参数统一放在 POST 请求体里。
let rotation
const publicReads = new Set(['/products', '/products/storefront', '/products/detail', '/images', '/images/original'])

export function refreshIfNeeded() {
  const store = useUserStore(pinia)
  const current = store.token
  const credentials = store.credentials
  if (!current || !credentials?.refreshToken) return
  if (rotation?.token === current) return rotation.promise
  const now = Date.now()
  if (credentials.refreshExpiresAt <= now) {
    store.logout(messages[401])
    return Promise.reject(Object.assign(new Error(messages[401]), { status: 401 }))
  }
  if (credentials.accessExpiresAt > now + 15000) return
  const promise = request.post('/auth/refresh', { refreshToken: credentials.refreshToken }, { timeout: 10000 })
    .then(result => {
      if (store.token !== current) throw new axios.CanceledError('登录账号已变更')
      store.rotateSession(result)
      return { user: result.user, access: result.access }
    })
    .catch(error => {
      if (store.token !== current) throw new axios.CanceledError('登录账号已变更')
      // 服务端可能已轮换成功，响应丢失时不能循环使用旧刷新凭证。
      if (![401, 403].includes(error.status)) {
        error = Object.assign(new Error('无法确认登录续期结果，请重新登录'), { status: 401, cause: error })
      }
      store.logout(error.message)
      throw error
    })
    .finally(() => {
      if (rotation?.token === current) rotation = null
    })
  rotation = { token: current, promise }
  return promise
}

request.interceptors.request.use(async config => {
  if (config.method !== 'post' || config.params || !/^\/[a-z]+(?:\/[a-z-]+)*$/.test(config.url)) {
    throw new Error('接口地址不能包含业务参数')
  }
  const guest = ['/auth/login', '/auth/register', '/auth/verification-code', '/auth/refresh'].includes(config.url)
  if (!guest) {
    const store = useUserStore(pinia)
    if (!store.token && !publicReads.has(config.url)) throw new axios.CanceledError('当前未登录')
    if (config.url === '/auth/logout') {
      checkSession(config)
      store.signingOut = true
    } else if (store.signingOut) throw new axios.CanceledError('正在退出登录')
    config.generation = store.generation
    const renewal = refreshIfNeeded()
    if (renewal) await renewal
    checkSession(config)
    if (store.token) config.headers.Authorization = 'Bearer ' + store.token
  }
  config.data ??= {}
  return config
})

function checkSession(config) {
  if (config.generation != null && config.generation !== useUserStore(pinia).generation) {
    throw new axios.CanceledError('登录账号已变更')
  }
}

function responseError({ status, data, config }) {
  checkSession(config)
  const message = data?.message && data.message !== 'success'
    ? data.message
    : messages[status] || '请求失败，请稍后重试'
  const store = useUserStore(pinia)
  if (config.headers.Authorization && [401, 403].includes(status)) {
    if (config.headers.Authorization !== 'Bearer ' + store.token) throw new axios.CanceledError('登录凭证已更新')
    if (status === 401 || config.url === '/auth/context') store.logout(message)
    else if (!store.signingOut) globalThis.window?.dispatchEvent(new Event('snapbuy:access-change'))
  }
  return Object.assign(new Error(message), { status })
}

request.interceptors.response.use(response => {
  checkSession(response.config)
  setBusinessZone(response.headers?.['x-time-zone'])
  if (response.config.url === '/auth/context' &&
      response.config.headers.Authorization !== 'Bearer ' + useUserStore(pinia).token) {
    throw new axios.CanceledError('登录凭证已更新')
  }
  if (response.config.responseType === 'blob' || response.config.responseType === 'stream') return response.data
  if (response.data?.code !== 0) throw responseError(response)
  return response.data.data
}, error => Promise.reject(error.response ? responseError(error.response) : error))

export default request
