const SESSION_TOKEN = 'snapbuy.token'

function post(path, data = {}, signal) {
  if (!/^\/[a-z]+(?:\/[a-z-]+)*$/.test(path)) throw new Error('接口地址不能包含业务参数')
  const headers = {}
  const multipart = data instanceof FormData
  if (!multipart) headers['Content-Type'] = 'application/json'
  const token = localStorage.getItem(SESSION_TOKEN)
  if (token) headers.Authorization = `Bearer ${token}`
  return fetch(`/api${path}`, {
    method: 'POST', headers, signal, referrerPolicy: 'no-referrer', redirect: 'error',
    body: multipart ? data : JSON.stringify(data),
  })
}

export async function api(path, data, signal) {
  const response = await post(path, data, signal)
  const payload = await response.json().catch(() => ({}))
  if (!response.ok || payload.code !== 0) {
    if (response.status === 401 || response.status === 403) {
      if (response.status === 401) localStorage.removeItem(SESSION_TOKEN)
    }
    const message = payload.message && payload.message !== 'success'
      ? payload.message
      : ({ 401: '请登录后查看订单', 403: '当前账号没有访问权限', 404: '请求的服务暂不可用', 500: '服务器暂时无法处理请求' })[response.status] || '请求失败，请稍后重试'
    throw Object.assign(new Error(message), { status: response.status })
  }
  return payload.data
}

export function sendFile(file) {
  const body = new FormData()
  body.append('file', file)
  return body
}

export const profileImages = { avatarUrl: '头像', wechatCode: '微信收款码', alipayCode: '支付宝收款码' }

export function sendProfile(profile, id) {
  const data = { ...profile }
  const body = new FormData()
  for (const field of Object.keys(profileImages)) {
    if (!(data[field] instanceof File)) continue
    body.append(field, data[field])
    delete data[field]
  }
  const payload = id == null ? data : { id, data }
  if (Object.keys(profileImages).every(field => !body.has(field))) return payload
  body.append('profile', new Blob([JSON.stringify(payload)], { type: 'application/json' }))
  return body
}

// 轮播、列表和详情共享当前仍在展示的商品图，最后一个使用者离开时释放。
const productImages = new Map()

function loadProductImage(filename, signal, original = false) {
  const cacheKey = `${original ? 'original:' : ''}${filename}`
  let entry = productImages.get(cacheKey)
  if (!entry) {
    const controller = new AbortController()
    entry = { controller, users: 0 }
    entry.request = post(original ? '/images/original' : '/images', { filename }, controller.signal)
      .then(imageBlob)
      .then(blob => {
        if (!controller.signal.aborted) entry.url = URL.createObjectURL(blob)
        return entry.url
      })
      .catch(error => {
        if (productImages.get(cacheKey) === entry) productImages.delete(cacheKey)
        throw error
      })
    productImages.set(cacheKey, entry)
  }
  entry.users++
  signal.addEventListener('abort', () => {
    if (--entry.users) return
    if (productImages.get(cacheKey) === entry) productImages.delete(cacheKey)
    if (entry.url) URL.revokeObjectURL(entry.url)
    else entry.controller.abort()
  }, { once: true })
  return entry.request
}

function imageBlob(response) {
  if (!response.ok) throw new Error('图片加载失败')
  return response.blob()
}

export async function loadImage(path, signal, original = false) {
  const profile = /^\/api\/user\/profile\/images\/(\d+)\/([^/]+)$/.exec(path)
  const product = /^\/api\/images\/([^/]+)$/.exec(path)
  if (!profile && !product) return path.startsWith('/api/') ? '' : path
  if (product && original) return imageBlob(await post('/images/original', { filename: product[1] }, signal))
  if (product) return loadProductImage(product[1], signal)
  return imageBlob(await post('/user/profile/images', { id: Number(profile[1]), filename: profile[2] }, signal))
}

export function listUsers({ nickname, phone, status }, inviterId) {
  return api('/admin/users', { nickname: nickname.trim(), phone: phone.trim(), status, inviterId })
}

export function storefront(filters, page, market = false, signal) {
  const data = Object.fromEntries(Object.entries(filters).filter(([, value]) => value != null && value !== ''))
  return api(market ? '/market/page' : '/products/storefront', { ...data, page }, signal)
}
