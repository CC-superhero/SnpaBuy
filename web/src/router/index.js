import { createRouter, createWebHistory } from 'vue-router'

export const adminRoutes = [
  {
    path: '',
    name: 'Dashboard',
    component: () => import('@/views/admin/dashboard/index.vue'),
    meta: { permission: 'dashboard:read', title: '运营概览', icon: '◫' }
  },
  {
    path: 'products',
    name: 'AdminProduct',
    component: () => import('@/views/admin/product/index.vue'),
    meta: { permission: 'product:read', title: '商品列表', icon: '✦' }
  },
  {
    path: 'users',
    name: 'AdminUser',
    component: () => import('@/views/admin/user/index.vue'),
    meta: { permission: 'user:read', title: '用户与库存', icon: '◎' }
  },
  {
    path: 'orders',
    name: 'AdminOrder',
    component: () => import('@/views/admin/order/index.vue'),
    meta: { permission: 'order:read', title: '订单管理', icon: '▤' }
  },
  {
    path: 'settings',
    name: 'AdminSettings',
    component: () => import('@/views/admin/settings/index.vue'),
    meta: { permission: 'settings:read', title: '业务设置', icon: '⚙' }
  },
  {
    path: 'logs',
    name: 'AdminLog',
    component: () => import('@/views/admin/log/index.vue'),
    meta: { permission: 'audit:read', title: '操作记录', icon: '◷' }
  },
  {
    path: 'system/roles',
    name: 'AdminRole',
    component: () => import('@/views/admin/system/index.vue'),
    meta: { permission: 'role:read', title: '角色管理', icon: '◇', section: 'roles' }
  },
  {
    path: 'system/menus',
    name: 'AdminMenu',
    component: () => import('@/views/admin/system/index.vue'),
    meta: { permission: 'menu:read', title: '菜单管理', icon: '◇', section: 'menus' }
  },
  {
    path: 'logs/login',
    name: 'AdminLoginLog',
    component: () => import('@/views/admin/diagnostics/index.vue'),
    meta: { permission: 'login-log:read', title: '登录日志', icon: '◷', section: 'login' }
  },
  {
    path: 'logs/api',
    name: 'AdminApiLog',
    component: () => import('@/views/admin/diagnostics/index.vue'),
    meta: { permission: 'log-api:read', title: '接口日志', icon: '◷', section: 'api' }
  },
  {
    path: 'logs/business',
    name: 'AdminBusinessLog',
    component: () => import('@/views/admin/diagnostics/index.vue'),
    meta: { permission: 'log-business:read', title: '业务日志', icon: '◷', section: 'business' }
  },
  {
    path: 'logs/error',
    name: 'AdminErrorLog',
    component: () => import('@/views/admin/diagnostics/index.vue'),
    meta: { permission: 'log-error:read', title: '异常日志', icon: '◷', section: 'error' }
  }
]

const productList = () => import('@/views/user/product/index.vue')

// 只加载打包时随项目发布的业务页面。数据库中的路径不会作为模块地址执行。
const pages = import.meta.glob('../views/pages/{admin,user}/**/index.vue')
function configuredPages(side) {
  const prefix = '../views/pages/' + side + '/'
  const records = Object.entries(pages).filter(([file]) => file.startsWith(prefix)).map(([file, component]) => ({
    path: file.slice(prefix.length, -'/index.vue'.length), component, sensitive: true,
    meta: { configuredPage: true }
  }))
  records.push({
    path: ':pathMatch(.*)+', component: () => import('@/views/PageUnavailable.vue'),
    meta: { configuredPage: true }
  })
  return records
}

export const constantRoutes = [
  { path: '/', name: 'Home', component: () => import('@/views/login.vue'), meta: { requiresAuth: true } },
  { path: '/login', name: 'Login', component: () => import('@/views/login.vue'), meta: { guest: true } },
  { path: '/register', name: 'Register', component: () => import('@/views/register.vue'), meta: { guest: true } },
  {
    path: '/user',
    component: () => import('@/layout/UserLayout.vue'),
    meta: { requiresAuth: true },
    children: [
      {
        path: '',
        name: 'UserHome',
        component: () => import('@/views/user/home/index.vue'),
        meta: { activeMenu: 'home' }
      },
      { path: 'products', name: 'Product', component: productList, meta: { activeMenu: 'products', permission: 'member:Product' } },
      {
        path: 'warehouse',
        name: 'Warehouse',
        component: () => import('@/views/user/warehouse/index.vue'),
        meta: { activeMenu: 'warehouse', permission: 'member:Warehouse' }
      },
      {
        path: 'orders',
        name: 'Order',
        component: () => import('@/views/user/order/index.vue'),
        meta: { activeMenu: 'orders', permission: 'member:Order' }
      },
      {
        path: 'pending',
        name: 'PendingPayments',
        component: () => import('@/views/user/order/index.vue'),
        props: { pendingOnly: true },
        meta: { activeMenu: 'orders' }
      },
      {
        path: 'assets',
        name: 'Assets',
        component: () => import('@/views/user/assets/index.vue'),
        meta: { activeMenu: 'assets', permission: 'member:Assets' }
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/user/profile/index.vue'),
        meta: { activeMenu: 'personal', permission: 'member:Profile' }
      },
      {
        path: 'messages',
        name: 'Message',
        component: () => import('@/views/user/message/index.vue'),
        meta: { activeMenu: 'personal', permission: 'member:Message' }
      },
      {
        path: 'market',
        name: 'Market',
        component: productList,
        props: { market: true },
        meta: { activeMenu: 'market', permission: 'member:Market' }
      },
      {
        path: 'checkout',
        name: 'Checkout',
        component: () => import('@/views/user/checkout/index.vue'),
        meta: { activeMenu: 'products' }
      },
      {
        path: 'market-checkout',
        name: 'MarketCheckout',
        component: () => import('@/views/user/marketCheckout/index.vue'),
        meta: { activeMenu: 'market', permission: 'member:Market' }
      },
      ...configuredPages('user')
    ]
  },
  {
    path: '/admin',
    component: () => import('@/layout/index.vue'),
    meta: { requiresAuth: true, admin: true },
    children: [...adminRoutes, {
      path: 'empty', name: 'AdminEmpty', component: () => import('@/views/admin/NoMenus.vue'),
      meta: { title: '管理端' }
    }, ...configuredPages('admin')]
  },
  { path: '/:pathMatch(.*)*', redirect: '/user' }
]

export default createRouter({
  history: createWebHistory(),
  routes: constantRoutes
})
