import request from '@/utils/request'

function getImage(url, data, signal) {
  return request({ url, method: 'post', data, responseType: 'blob', signal })
}

// 轮播、列表和详情共享当前仍在展示的商品图，最后一个使用者离开时释放。
const productImages = new Map()

function loadProductImage(filename, signal) {
  let entry = productImages.get(filename)
  if (!entry) {
    const controller = new AbortController()
    entry = { controller, users: 0 }
    entry.request = getImage('/images', { filename }, controller.signal)
      .then(blob => {
        if (!controller.signal.aborted) entry.url = URL.createObjectURL(blob)
        return entry.url
      })
      .catch(error => {
        if (productImages.get(filename) === entry) productImages.delete(filename)
        throw error
      })
    productImages.set(filename, entry)
  }
  entry.users++
  signal.addEventListener('abort', () => {
    if (--entry.users) return
    if (productImages.get(filename) === entry) productImages.delete(filename)
    if (entry.url) URL.revokeObjectURL(entry.url)
    else entry.controller.abort()
  }, { once: true })
  return entry.request
}

export async function loadImage(path, signal, original = false) {
  const profile = /^\/api\/user\/profile\/images\/(\d+)\/([^/]+)$/.exec(path)
  const product = /^\/api\/images\/([^/]+)$/.exec(path)
  if (!profile && !product) return path.startsWith('/api/') ? '' : path
  if (product && original) return getImage('/images/original', { filename: product[1] }, signal)
  if (product) return loadProductImage(product[1], signal)
  return getImage('/user/profile/images', { id: profile[1], filename: profile[2] }, signal)
}
