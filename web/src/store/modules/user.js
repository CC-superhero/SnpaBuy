import { defineStore } from 'pinia'
import { readSession, saveSession, clearSession } from '@/utils/auth'

export default defineStore('user', {
  state: () => ({
    generation: 0,
    signingOut: false,
    restoreFailed: false,
    loginMessage: '',
    user: null,
    access: null,
    credentials: readSession()
  }),
  getters: {
    token: state => state.credentials?.token || '',
    can: state => code => Boolean(state.access?.permissions.includes(code)),
    canEnter: state => page => {
      if (!page.meta.requiresAuth || page.name === 'Home') return true
      const access = state.access
      if (!(page.meta.admin ? access?.adminAccess : access?.userAccess)) return false
      if (page.meta.configuredPage) return !!access.pagePaths?.includes(page.path)
      return !page.meta.permission || access.permissions.includes(page.meta.permission)
    },
    paymentPage() { return this.can('member:Order') ? '/user/orders' : '/user/pending' },
    fallback() {
      return page => !page.meta.admin && this.access?.userAccess ? '/user' : this.home
    },
    home: state => state.access?.home || '/user'
  },
  actions: {
    setSession(result) {
      this.credentials = saveSession(result)
      this.generation++
      this.signingOut = false
      this.loginMessage = ''
      this.restoreFailed = false
      this.user = result.user
      this.access = result.access
    },
    rotateSession(result) {
      // 页面重载时 user 还未恢复，换发凭证仍属于原会话。
      this.credentials = saveSession(result)
      this.updateContext(result)
    },
    updateContext({ user, access }) {
      if (this.signingOut) return
      if (this.access && (this.access.adminAccess !== access.adminAccess || this.access.userAccess !== access.userAccess ||
          JSON.stringify(this.access.permissions) !== JSON.stringify(access.permissions))) {
        this.generation++
      }
      this.user = user
      this.access = access
    },
    updateUser(user) {
      this.user = user
    },
    logout(message = '') {
      this.generation++
      this.signingOut = false
      this.loginMessage = message
      this.restoreFailed = false
      this.user = null
      this.access = null
      this.credentials = null
      clearSession()
    }
  }
})
