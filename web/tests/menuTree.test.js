import test from 'node:test'
import assert from 'node:assert/strict'
import { menuTree, menuName, navigationTree, parentOptions, grantSelection } from '../src/utils/menuTree.js'

const directory = { id: '9007199254740992', kind: 1 }
const page = { id: '9007199254740993', parentId: directory.id, kind: 2 }
const action = { id: '9007199254740994', parentId: page.id, kind: 3 }
const other = { id: '9007199254740995', kind: 2 }
const rows = [action, page, other, directory]

test('导航按可见页面顺序构建多级菜单，同名子目录按上级区分', () => {
  const pages = ['home', 'a', 'b', 'c', 'd'].map(key => ({ key }))
  const tree = navigationTree(pages, {
    a: '系统 / 日志', b: '系统', c: '业务 / 日志', d: '系统 / 日志', hidden: '隐藏'
  })
  assert.deepEqual(tree.map(item => item.label || item.key), ['home', '系统', '业务'])
  assert.deepEqual(tree[1].children.map(item => item.label || item.key), ['日志', 'b'])
  assert.deepEqual(tree[1].children[0].children, [pages[1], pages[4]])
  assert.deepEqual(tree[2].children[0].children, [pages[3]])
  assert.notEqual(tree[1].children[0].key, tree[2].children[0].key)
  assert.deepEqual(navigationTree(pages), pages)
})

test('移动目录时排除自身、后代和另一端目录，保留同级目录的完整路径', () => {
  const root = { ...directory, side: 2, name: '交易' }
  const current = { ...root, id: 'a', name: '商品', parentId: root.id }
  const sibling = { ...current, id: 'b', name: '订单' }
  const tree = [current, { ...current, id: 'c', parentId: 'a' }, sibling, { ...root, id: 'd', side: 1 }, root]
  assert.deepEqual(parentOptions(tree, current), [
    { value: root.id, label: '交易', children: [{ value: 'b', label: '订单', children: [] }] }
  ])
})

test('页面可继续挂菜单，按钮不能作为上级；深层授权和取消包含完整路径', () => {
  const nested = [{ ...other, name: '二级菜单', parentId: page.id }, directory, page, { ...action, parentId: other.id }]
  const sub = parentOptions(nested, {})[0].children[0].children
  assert.deepEqual(sub, [{ value: other.id, label: '二级菜单', children: [] }])
  assert.deepEqual(grantSelection(nested, [page.id], page), [other.id, page.id, action.id])
  assert.deepEqual(grantSelection(nested, [action.id], action), [other.id, page.id, action.id])
  assert.deepEqual(grantSelection(nested, [other.id, action.id], page), [])
})

test('操作权限默认显示中文，管理员改名优先', () => {
  const node = { ...action, name: 'inventory:adjust', code: 'inventory:adjust' }
  assert.equal(menuName(node), '调整库存')
  assert.equal(menuName({ ...node, name: '库存校正' }), '库存校正')
})

test('筛选操作时保留两级路径，不修改原菜单', () => {
  const tree = menuTree(rows, row => row.id === action.id)
  assert.equal(tree.length, 1)
  assert.equal(tree[0].children[0].children[0].id, action.id)
  assert.equal(directory.children, undefined)
})

test('勾选页面全选子项，单选子项只补齐上级，取消页面不影响其他页面', () => {
  const sibling = { ...action, id: 'sibling' }
  const menus = [...rows, sibling]
  assert.deepEqual(grantSelection(menus, [page.id], page), [action.id, page.id, sibling.id])
  assert.deepEqual(grantSelection(menus, [action.id], action), [action.id, page.id])
  assert.deepEqual(grantSelection(menus, [page.id, sibling.id], action), [page.id, sibling.id])
  assert.deepEqual(grantSelection(rows, [directory.id, action.id, other.id], page), [other.id])
})

test('全选跳过停用权限和停用分支，撤销保留必选项', () => {
  const branch = { ...other, parentId: page.id, enabled: 0 }
  const menus = [action, page, branch, { ...action, id: 'off', enabled: false },
    { ...action, id: 'child', parentId: branch.id, enabled: 1 }]
  assert.deepEqual(grantSelection(menus, [page.id], page), [action.id, page.id])
  assert.deepEqual(grantSelection(menus, [action.id], page, new Set([action.id])), [action.id, page.id])
})
