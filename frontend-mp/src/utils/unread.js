import { reactive } from 'vue'
import http, { getToken } from '@/utils/request'

export const unreadState = reactive({
  count: 0,
  byType: { ADOPTION: 0, ORDER: 0, INTERACT: 0, SYSTEM: 0 },
})

export function resetUnread() {
  unreadState.count = 0
  unreadState.byType = { ADOPTION: 0, ORDER: 0, INTERACT: 0, SYSTEM: 0 }
}

export async function refreshUnread() {
  if (!getToken()) {
    resetUnread()
    return
  }
  try {
    const res = await http.get('/api/messages/unread-count', { silent: true })
    unreadState.count = Number(res?.count || 0)
    unreadState.byType = {
      ADOPTION: 0,
      ORDER: 0,
      INTERACT: 0,
      SYSTEM: 0,
      ...(res?.byType || {}),
    }
  } catch { /* ignore */ }
}
