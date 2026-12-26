import { createRouter, createWebHistory } from 'vue-router'
import { auth, clearSession, updateUser } from '../stores/auth'
import { api } from '../services/api'
import LoginView from '../views/LoginView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: () => auth.user?.role === 'ADMIN' ? '/admin' : '/user' },
    { path: '/login', component: LoginView, meta: { guest: true } },
    { path: '/register', component: () => import('../views/RegisterView.vue'), meta: { guest: true } },
    {
      path: '/user', component: () => import('../views/user/UserLayout.vue'), meta: { requiresAuth: true }, children: [
        { path: '', component: () => import('../views/user/UserHome.vue') },
        { path: 'products', component: () => import('../views/user/ProductListView.vue') },
        { path: 'warehouse', component: () => import('../views/user/WarehouseView.vue') },
        { path: 'orders', component: () => import('../views/user/OrdersView.vue') },
        { path: 'assets', component: () => import('../views/user/AssetsView.vue') },
        { path: 'profile', component: () => import('../views/user/ProfileView.vue') },
        { path: 'messages', component: () => import('../views/user/MessagesView.vue') },
        { path: 'market', component: () => import('../views/user/ProductListView.vue'), props: { market: true } },
        { path: 'checkout', component: () => import('../views/user/CheckoutView.vue') },
        { path: 'market-checkout', component: () => import('../views/user/MarketCheckoutView.vue') },
      ],
    },
    { path: '/admin', component: () => import('../views/admin/AdminView.vue'), meta: { requiresAuth: true, admin: true } },
    { path: '/:pathMatch(.*)*', redirect: '/user' },
  ],
})

router.beforeEach(async (to) => {
  if (to.meta.requiresAuth && !auth.token) return { path: '/login', state: { redirect: to.path } }
  if (to.meta.requiresAuth) {
    try {
      const user = await api('/auth/me')
      updateUser(user)
      if (to.meta.admin && user.role !== 'ADMIN') return { path: '/user' }
    } catch (error) {
      if (!to.meta.admin && error.status !== 401 && error.status !== 403) return
      clearSession()
      return { path: '/login', state: { redirect: to.path } }
    }
  }
  if (to.meta.guest && auth.token) return auth.user?.role === 'ADMIN' ? '/admin' : '/user'
})

export default router
