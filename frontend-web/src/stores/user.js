import { defineStore } from 'pinia'
import http from '@/api/http'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('zz_web_token') || '',
    user: JSON.parse(localStorage.getItem('zz_web_user') || 'null'),
  }),
  getters: {
    isLoggedIn: (s) => !!s.token,
  },
  actions: {
    async sendCode(phone) {
      return http.post('/api/auth/code', null, { params: { phone } })
    },
    async login(phone, code) {
      const data = await http.post('/api/auth/login', { phone, code })
      this.token = data.token
      this.user = data
      localStorage.setItem('zz_web_token', data.token)
      localStorage.setItem('zz_web_user', JSON.stringify(data))
      await this.fetchMe()
      return this.user
    },
    async fetchMe() {
      if (!this.token) return null
      const me = await http.get('/api/user/me')
      this.user = { ...this.user, ...me, userId: me.id }
      localStorage.setItem('zz_web_user', JSON.stringify(this.user))
      return this.user
    },
    async logout() {
      try { await http.post('/api/auth/logout') } catch { /* ignore */ }
      this.token = ''
      this.user = null
      localStorage.removeItem('zz_web_token')
      localStorage.removeItem('zz_web_user')
    },
  },
})
