// 初始数据用权限码作为操作名称；管理员自定义的名称优先。
const actionNames = {
  'contact:read': '查看交易联系方式', 'coupon:grant': '发放优惠券', 'points:grant': '发放积分',
  'inventory:adjust': '调整库存', 'inventory:list': '上架库存', 'inventory:read': '查看库存',
  'inventory:remove': '删除库存', 'inventory:transfer': '转移库存', 'inventory:unlist': '下架库存',
  'log-error:stack': '查看异常堆栈', 'menu:remove': '删除菜单或按钮', 'menu:write': '新增或编辑菜单',
  'product:create': '新增商品', 'product:delete': '删除商品', 'product:image': '上传商品图片',
  'product:online': '商品上下架', 'product:update': '编辑商品', 'role:grant': '角色授权',
  'role:remove': '删除角色', 'role:write': '新增或编辑角色', 'session:revoke': '强制下线',
  'settings:update': '修改业务设置', 'user-role:grant': '分配角色', 'user-role:read': '查看用户角色',
  'user:activate': '解封用户', 'user:ban': '封禁用户', 'user:delete': '注销用户',
  'user:detail': '用户详情', 'user:password': '重置密码', 'user:phone': '修改手机号',
  'user:sensitive': '查看敏感信息', 'user:update': '编辑用户'
}

export function menuName(row) {
  return row.kind === 3 && row.name === row.code ? actionNames[row.code] || row.name : row.name
}

// 权限上下文按「上级 / 下级」返回目录路径，只用可见页面还原导航。
export function navigationTree(pages, groups) {
  const roots = []
  const branches = new Map()
  for (const page of pages) {
    let children = roots
    let key = 'group:'
    for (const label of (groups?.[page.key] || '').split(' / ').filter(Boolean)) {
      key += ' / ' + label
      if (!branches.has(key)) {
        const branch = { key, label, children: [] }
        branches.set(key, branch)
        children.push(branch)
      }
      children = branches.get(key).children
    }
    children.push(page)
  }
  return roots
}

// 筛选只隐藏无关分支；匹配子项时保留从根到该项的路径。
export function menuTree(rows, matches = () => true) {
  const nodes = new Map(rows.map(row => [row.id, { ...row, children: [] }]))
  const roots = []
  for (const row of nodes.values()) {
    const parent = nodes.get(row.parentId)
    if (parent) parent.children.push(row)
    else roots.push(row)
  }
  function keep(row) {
    row.children = row.children.filter(keep)
    return row.children.length > 0 || matches(row)
  }
  return roots.filter(keep)
}

export function parentOptions(rows, current) {
  const menus = rows.filter(row => row.side === current.side && row.kind !== 3)
  function options(nodes) {
    return nodes.filter(node => node.id !== current.id)
      .map(node => ({ value: node.id, label: node.name, children: options(node.children) }))
  }
  return options(menuTree(menus))
}

// 只联动本次点击的页面，自动补齐的上级不扩选其他分支。
export function grantSelection(rows, checked, node, locked = new Set()) {
  const ids = new Set(checked)
  const byId = new Map(rows.map(row => [row.id, row]))
  const selecting = ids.has(node.id)
  function includeParents(id) {
    for (let p = byId.get(id); p; p = byId.get(p.parentId)) {
      if (p.kind === 2) ids.add(p.id)
    }
  }
  if (selecting) includeParents(node.id)
  if (node.kind === 2) {
    for (const row of rows) {
      for (let p = row; p; p = byId.get(p.parentId)) {
        if (selecting && (p.enabled === 0 || p.enabled === false)) break
        if (p.parentId !== node.id) continue
        if (selecting) ids.add(row.id)
        else ids.delete(row.id)
        break
      }
    }
  }
  for (const id of locked) {
    ids.add(id)
    includeParents(id)
  }
  return rows.filter(row => row.kind !== 1 && ids.has(row.id)).map(row => row.id)
}
