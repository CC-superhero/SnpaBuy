const sessionKey = 'snapbuy.session'
const oldTokenKey = 'snapbuy.token'
globalThis.localStorage?.removeItem(oldTokenKey)
globalThis.localStorage?.removeItem('snapbuy.user')

export function clearSession() {
  sessionStorage.removeItem(sessionKey)
  sessionStorage.removeItem(oldTokenKey)
}

export function saveSession({ token, refreshToken, accessExpiresAt, refreshExpiresAt }) {
  const credentials = { token, refreshToken, accessExpiresAt, refreshExpiresAt }
  sessionStorage.setItem(sessionKey, JSON.stringify(credentials))
  sessionStorage.removeItem(oldTokenKey)
  return credentials
}

export function readSession() {
  let data
  try {
    data = JSON.parse(sessionStorage.getItem(sessionKey))
  } catch {
    clearSession()
    return null
  }
  const token = data?.token ?? sessionStorage.getItem(oldTokenKey)
  if (typeof token !== 'string' || !token || typeof data?.refreshToken !== 'string' || !data.refreshToken ||
      !Number.isFinite(data.accessExpiresAt) || !Number.isFinite(data.refreshExpiresAt)) {
    clearSession()
    return null
  }
  // 兼容升级前当前标签页分开存储的凭证。
  return data.token ? data : saveSession({ ...data, token })
}
