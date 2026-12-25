import { defineStore } from 'pinia'
import http from '@/api/http'

function readStoredUser() {
  const raw = localStorage.getItem('zz_web_user')
  if (!raw) return null
  try {
    return JSON.parse(raw)
  } catch {
    localStorage.removeItem('zz_web_user')
    localStorage.removeItem('zz_web_token')
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('zz_web_token') || '',
    user: readStoredUser(),
  }),
  getters: {
    isLoggedIn: (s) => !!s.token,
  },
  actions: {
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
