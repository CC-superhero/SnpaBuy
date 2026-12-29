import assert from 'node:assert/strict'
import { test } from 'node:test'
import { createRenderer, h, nextTick, ref } from 'vue'
import { provideUserPages, useUserPage } from '../src/composables/useUserPage.js'

// 只挂载布局和路由页的 setup，保留 Vue 真实的切页和卸载生命周期。
function mountLayout(t) {
  const renderer = createRenderer({
    createComment: () => ({}),
    insert() {},
    remove() {},
    parentNode() {},
    nextSibling() {}
  })
  const token = ref('a')
  const key = ref(0)
  let hint, page, query
  const Page = {
    setup() {
      page = useUserPage('warehouse', () => query)
      return () => null
    }
  }
  const app = renderer.createApp({
    setup() {
      hint = provideUserPages(token)
      return () => h(Page, { key: key.value })
    }
  })
  app.mount({})
  t.after(() => app.unmount())
  async function visit(number = 1) {
    query = { page: number }
    key.value++
    await nextTick()
    return page
  }
  return { hint, token, visit }
}

test('慢请求 200ms 后才提示，完成或切页时立即清除', async t => {
  t.mock.timers.enable({ apis: ['setTimeout'] })
  const { hint, visit } = mountLayout(t)
  const page = await visit()
  t.mock.timers.tick(199)
  assert.equal(hint.value, false)
  t.mock.timers.tick(1)
  assert.equal(hint.value, true)
  page.loading.value = false
  await nextTick()
  assert.equal(hint.value, false)
  page.loading.value = true
  await nextTick()
  t.mock.timers.tick(200)
  assert.equal(hint.value, true)
  await visit()
  assert.equal(hint.value, false)
})

test('相同查询静默刷新，空结果可复用，旧页回包、翻页和切换账号不串数据', async t => {
  const { token, visit } = mountLayout(t)
  const first = await visit()
  first.remember([])
  const second = await visit()
  assert.deepEqual(second.cached, [])
  assert.equal(second.loading.value, true)
  assert.equal(second.pending.value, false)
  second.remember([1])
  first.remember([2])
  assert.equal((await visit(2)).cached, undefined)
  assert.deepEqual((await visit()).cached, [1])
  token.value = 'b'
  assert.equal((await visit()).cached, undefined)
})
