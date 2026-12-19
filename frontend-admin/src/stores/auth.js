import { defineStore } from 'pinia'
import http from '@/api/http'

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('zz_admin_token') || '',
    user: JSON.parse(localStorage.getItem('zz_admin_user') || 'null'),
    shelter: null,
  }),
  getters: {
    isLoggedIn: (s) => !!s.token && s.user?.role === 'SHELTER_ADMIN',
  },
  actions: {
    async sendCode(phone) {
      return http.post('/api/auth/code', null, { params: { phone } })
    },
    async login(phone, code) {
      const data = await http.post('/api/auth/login', { phone, code })
      if (data.role !== 'SHELTER_ADMIN') {
        throw new Error('该账号不是救助站管理员，请使用管理员账号登录')
      }
      this.token = data.token
      this.user = data
      localStorage.setItem('zz_admin_token', data.token)
      localStorage.setItem('zz_admin_user', JSON.stringify(data))
      await this.fetchShelter()
      return data
    },
    async fetchShelter() {
      if (!this.token) return null
      try {
        this.shelter = await http.get('/admin/shelter')
      } catch {
        this.shelter = null
      }
      return this.shelter
    },
    async logout() {
      try {
        await http.post('/api/auth/logout')
      } catch {
        // ignore
      }
      this.token = ''
      this.user = null
      this.shelter = null
      localStorage.removeItem('zz_admin_token')
      localStorage.removeItem('zz_admin_user')
    },
  },
})
