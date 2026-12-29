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
    unreadCount: 0,
    unreadByType: { ADOPTION: 0, ORDER: 0, INTERACT: 0, SYSTEM: 0 },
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
    async fetchUnread() {
      if (!this.token) {
        this.unreadCount = 0
        this.unreadByType = { ADOPTION: 0, ORDER: 0, INTERACT: 0, SYSTEM: 0 }
        return
      }
      try {
        const res = await http.get('/api/messages/unread-count', { silent: true })
        this.unreadCount = Number(res?.count || 0)
        this.unreadByType = {
          ADOPTION: 0,
          ORDER: 0,
          INTERACT: 0,
          SYSTEM: 0,
          ...(res?.byType || {}),
        }
      } catch { /* ignore */ }
    },
    async logout() {
      try { await http.post('/api/auth/logout') } catch { /* ignore */ }
      this.token = ''
      this.user = null
      this.unreadCount = 0
      this.unreadByType = { ADOPTION: 0, ORDER: 0, INTERACT: 0, SYSTEM: 0 }
      localStorage.removeItem('zz_web_token')
      localStorage.removeItem('zz_web_user')
    },
  },
})
