import { defineStore } from 'pinia'
import http from '@/api/http'

function readStoredUser() {
  const raw = localStorage.getItem('zz_admin_user')
  if (!raw) return null
  try { return JSON.parse(raw) } catch {
    localStorage.removeItem('zz_admin_user')
    localStorage.removeItem('zz_admin_token')
    return null
  }
}

export const useAuthStore = defineStore('auth', {
  state: () => ({
    token: localStorage.getItem('zz_admin_token') || '',
    user: readStoredUser(),
    shelter: null,
  }),
  getters: {
    isLoggedIn: (s) => !!s.token && (s.user?.role === 'SHELTER_ADMIN' || s.user?.role === 'PLATFORM_ADMIN'),
  },
  actions: {
    async fetchShelter() {
      if (!this.token || this.user?.role !== 'SHELTER_ADMIN') return null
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
