import { createRouter, createWebHistory } from 'vue-router'
import { auth, clearSession, updateUser } from '../stores/auth'
import { api } from '../services/api'
import LoginView from '../views/LoginView.vue'
import RegisterView from '../views/RegisterView.vue'
import UserLayout from '../views/user/UserLayout.vue'
import UserHome from '../views/user/UserHome.vue'
import ProductListView from '../views/user/ProductListView.vue'
import WarehouseView from '../views/user/WarehouseView.vue'
import OrdersView from '../views/user/OrdersView.vue'
import AssetsView from '../views/user/AssetsView.vue'
import ProfileView from '../views/user/ProfileView.vue'
import MessagesView from '../views/user/MessagesView.vue'
import CheckoutView from '../views/user/CheckoutView.vue'
import MarketCheckoutView from '../views/user/MarketCheckoutView.vue'
import AdminView from '../views/admin/AdminView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: () => auth.user?.role === 'ADMIN' ? '/admin' : '/user' },
    { path: '/login', component: LoginView, meta: { guest: true } },
    { path: '/register', component: RegisterView, meta: { guest: true } },
    {
      path: '/user', component: UserLayout, meta: { requiresAuth: true }, children: [
        { path: '', component: UserHome },
        { path: 'products', component: ProductListView },
        { path: 'warehouse', component: WarehouseView },
        { path: 'orders', component: OrdersView },
        { path: 'assets', component: AssetsView },
        { path: 'profile', component: ProfileView },
        { path: 'messages', component: MessagesView },
        { path: 'market', component: ProductListView, props: { market: true } },
        { path: 'checkout', component: CheckoutView },
        { path: 'market-checkout', component: MarketCheckoutView },
      ],
    },
    { path: '/admin', component: AdminView, meta: { requiresAuth: true, admin: true } },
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
