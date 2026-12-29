import assert from 'node:assert/strict'
import { after, beforeEach, test } from 'node:test'
import { File } from 'node:buffer'
import { createServer } from 'vite'

const vite = await createServer({
  server: { middlewareMode: true, hmr: false, watch: null },
  optimizeDeps: { noDiscovery: true }
})
after(() => vite.close())

const { default: request } = await vite.ssrLoadModule('/src/utils/request.js')
const { dateTime, businessMinute } = await vite.ssrLoadModule('/src/utils/format.js')
const { default: pinia } = await vite.ssrLoadModule('/src/store/index.js')
const { default: useUserStore } = await vite.ssrLoadModule('/src/store/modules/user.js')
const { purchaseProduct } = await vite.ssrLoadModule('/src/api/user/order.js')
const { sendProfile } = await vite.ssrLoadModule('/src/utils/profile.js')
const { getContext, signOut } = await vite.ssrLoadModule('/src/api/login.js')

const storage = new Map()
globalThis.sessionStorage = {
  getItem: key => storage.get(key) ?? null,
  setItem: (key, value) => storage.set(key, value),
  removeItem: key => storage.delete(key)
}
globalThis.File ??= File
const store = useUserStore(pinia)
beforeEach(() => store.logout())

test('同一时刻按接口指定的业务时区跨日显示，表单与列表一致', async () => {
  const stamp = '2026-12-31T16:05:06.123456Z'
  for (const [zone, form, shown] of [
    ['America/Los_Angeles', '2026-12-31T08:05', '2026/12/31 08:05:06'],
    ['Asia/Shanghai', '2027-01-01T00:05', '2027/1/1 00:05:06']
  ]) {
    request.defaults.adapter = async config => ({
      config, status: 200, headers: { 'x-time-zone': zone }, data: { code: 0, data: stamp }
    })
    const value = await request.post('/products')
    assert.equal(businessMinute(value), form)
    assert.equal(dateTime('2027-01-01T00:05:06.123456+08:00'), shown)
  }
})

function session(token, expires = Date.now() + 60000) {
  return {
    token, refreshToken: token + '-refresh', accessExpiresAt: expires, refreshExpiresAt: Date.now() + 120000,
    user: { id: '2000000000000000001', role: 'USER' },
    access: { home: '/admin/orders', permissions: ['order:read'] }
  }
}

test('刷新页面后访问令牌已过期：并发恢复身份和订单只换发一次，不再查 context', async () => {
  store.setSession(session('old', Date.now() - 1))
  store.$reset()
  assert.equal(store.user, null)
  const calls = []
  request.defaults.adapter = async config => {
    calls.push(config.url)
    if (config.url === '/auth/refresh') {
      assert.equal(config.headers.Authorization, undefined)
      assert.deepEqual(JSON.parse(config.data), { refreshToken: 'old-refresh' })
      return { config, status: 200, data: { code: 0, data: session('new') } }
    }
    assert.equal(config.headers.Authorization, 'Bearer new')
    return { config, status: 200, data: { code: 0, data: [] } }
  }
  const [context] = await Promise.all([getContext(), getContext(), request.post('/user/orders')])
  assert.equal(context.user.id, store.user.id)
  assert.equal(store.home, '/admin/orders')
  assert.deepEqual(calls, ['/auth/refresh', '/user/orders'])
})

test('抢购使用固定 POST 路径，保留请求编号并解包响应', async () => {
  store.setSession({ token: 'test', user: { role: 'USER' } })
  const data = { requestId: 'order-1', quantity: 2 }
  request.defaults.adapter = async config => {
    assert.equal(config.baseURL, '/api')
    assert.equal(config.url, '/user/products/purchase')
    assert.equal(config.method, 'post')
    assert.equal(config.headers.Authorization, 'Bearer test')
    assert.deepEqual(JSON.parse(config.data), { id: 42, data })
    return { config, status: 200, data: { code: 0, data: { quantity: 2 } } }
  }
  assert.deepEqual(await purchaseProduct(42, data), { quantity: 2 })
})

test('拒绝路径和查询串中的业务参数', async () => {
  await assert.rejects(request.post('/products/42'), /业务参数/)
  await assert.rejects(request.post('/products', {}, { params: { page: 1 } }), /业务参数/)
})

test('业务错误保留提示与 HTTP 状态', async () => {
  store.setSession(session('valid'))
  request.defaults.adapter = async config => ({ config, status: 200, data: { code: 1, message: '库存不足' } })
  await assert.rejects(purchaseProduct(42, {}), { message: '库存不足', status: 200 })
})

test('403 保留登录状态，401 同时清空 Pinia 和本地会话', async () => {
  store.setSession({ ...session('test'), access: { home: '/admin', permissions: ['dashboard:read'] } })
  assert.equal(store.home, '/admin')
  for (const status of [403, 401]) {
    request.defaults.adapter = config => Promise.reject({ response: { config, status } })
    await assert.rejects(request.post('/auth/me'), { status })
    assert.equal(store.token, status === 403 ? 'test' : '')
  }
  assert.equal(store.user, null)
  assert.equal(storage.size, 0)
})

test('资料按需使用 multipart，图片与管理员编辑参数分别提交', async () => {
  const profile = { nickname: '测试用户' }
  assert.deepEqual(sendProfile(profile), profile)
  const file = new File(['image'], 'avatar.png', { type: 'image/png' })
  const body = sendProfile({ ...profile, avatarUrl: file }, 3)
  assert.equal(body.get('avatarUrl').name, file.name)
  assert.deepEqual(JSON.parse(await body.get('profile').text()), { id: 3, data: profile })
})

test('多请求并发续期只轮换一次，退出使用新凭证，写操作不重放', async () => {
  store.setSession(session('old', 0))
  const calls = []
  request.defaults.adapter = async config => {
    calls.push(config.url)
    const refresh = config.url === '/auth/refresh'
    if (!refresh) assert.equal(config.headers.Authorization, 'Bearer new')
    const data = refresh ? session('new') : {}
    return { config, status: 200, data: { code: 0, data } }
  }
  await Promise.all([request.post('/user/orders'), request.post('/user/payments/pay'), signOut(), signOut()])
  assert.deepEqual(calls.sort(), ['/auth/logout', '/auth/refresh', '/user/orders', '/user/payments/pay'])
  assert.equal(store.token, '')
  assert.equal(storage.size, 0)
})

test('账号切换后不接收原账号迟到的订单', async () => {
  store.setSession({ token: 'first', user: { id: '2000000000000000001' } })
  let done
  const ready = new Promise(resolve => {
    request.defaults.adapter = config => new Promise(finish => {
      done = () => finish({ config, status: 200, data: { code: 0, data: ['旧订单'] } })
      resolve()
    })
  })
  const orders = request.post('/user/orders')
  await ready
  store.logout()
  store.setSession({ token: 'second', user: { id: '2000000000000000002' } })
  done()
  await assert.rejects(orders, { code: 'ERR_CANCELED' })
  assert.equal(store.token, 'second')
})

test('同一标签页仅存一份凭证，有效时只查一次身份，清空或损坏后不恢复', async () => {
  const { user, access, ...credentials } = session('valid')
  store.setSession({ user, access, ...credentials })
  assert.equal(storage.size, 1)
  assert.deepEqual(JSON.parse(storage.get('snapbuy.session')), credentials)
  store.$reset()
  let count = 0
  request.defaults.adapter = async config => {
    count++
    assert.equal(config.url, '/auth/context')
    assert.equal(config.headers.Authorization, 'Bearer valid')
    return { config, status: 200, data: { code: 0, data: { user, access } } }
  }
  const [result] = await Promise.all([getContext(), getContext()])
  assert.deepEqual(result, { user, access })
  assert.equal(count, 1)
  storage.set('snapbuy.session', '{broken')
  store.$reset()
  assert.equal(store.token, '')
  assert.equal(storage.size, 0)
  store.$reset()
  assert.equal(store.token, '')
})

test('刷新凭证到期不再请求；换发断网、失效或受限均不重复换发、不发送支付', async () => {
  for (const status of ['expired', 'offline', 401, 403]) {
    const data = session('old', 0)
    if (status === 'expired') data.refreshExpiresAt = Date.now() - 1
    store.setSession(data)
    const calls = []
    request.defaults.adapter = async config => {
      calls.push(config.url)
      if (status === 'offline') throw new Error('network error')
      throw { response: { config, status } }
    }
    const results = await Promise.allSettled([getContext(), request.post('/user/payments/pay')])
    assert.ok(results.every(r => r.status === 'rejected'))
    assert.deepEqual(calls, status === 'expired' ? [] : ['/auth/refresh'])
    assert.equal(store.token, '')
    assert.ok(store.loginMessage)
    assert.equal(storage.size, 0)
  }
})

test('退出开始后阻止新写入，即使退出断网仍清除本地身份', async () => {
  store.setSession(session('current'))
  const calls = []
  request.defaults.adapter = async config => {
    calls.push(config.url)
    throw new Error('network error')
  }
  await Promise.all([
    assert.rejects(signOut(), /network error/),
    assert.rejects(request.post('/user/payments/pay'), { code: 'ERR_CANCELED' })
  ])
  assert.deepEqual(calls, ['/auth/logout'])
  assert.equal(store.user, null)
  assert.equal(storage.size, 0)
})

test('同账号重新登录或字段权限撤销后，丢弃旧权限下的在途数据', async () => {
  for (const renew of [true, false]) {
    store.setSession(session('first'))
    let release
    const waiting = new Promise(resolve => { release = resolve })
    request.defaults.adapter = async config => {
      await waiting
      return { config, status: 200, data: { code: 0, data: ['old'] } }
    }
    const pending = request.post('/admin/orders')
    await new Promise(resolve => setImmediate(resolve))
    if (renew) store.setSession(session('second'))
    else store.updateContext({ user: store.user, access: { home: '/user', permissions: [] } })
    release()
    await assert.rejects(pending, { code: 'ERR_CANCELED' })
  }
})

test('续期后迟到的旧身份、401 都不能覆盖新会话', async () => {
  for (const status of [200, 401]) {
    store.setSession(session('old'))
    let release
    const waiting = new Promise(resolve => { release = resolve })
    request.defaults.adapter = async config => {
      await waiting
      if (status === 401) throw { response: { config, status } }
      return { config, status, data: { code: 0, data: session('old') } }
    }
    const pending = getContext()
    await new Promise(resolve => setImmediate(resolve))
    store.rotateSession(session('new'))
    release()
    await assert.rejects(pending, { code: 'ERR_CANCELED' })
    assert.equal(store.token, 'new')
  }
})

test('退出请求尚未发出时切换账号，不撤销新会话', async () => {
  store.setSession(session('old'))
  let count = 0
  request.defaults.adapter = async config => {
    count++
    return { config, status: 200, data: { code: 0 } }
  }
  const pending = signOut()
  store.setSession(session('new'))
  await assert.rejects(pending, { code: 'ERR_CANCELED' })
  assert.equal(count, 0)
  assert.equal(store.token, 'new')
})
