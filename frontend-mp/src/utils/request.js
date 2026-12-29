import axios from 'axios'

let toastFn = (m) => console.warn(m)
export function registerToast(fn) { toastFn = fn }
export function toast(msg) { toastFn(msg) }

export function getToken() { return localStorage.getItem('zz_mp_token') || '' }
export function setAuth(data) {
  localStorage.setItem('zz_mp_token', data.token)
  localStorage.setItem('zz_mp_user', JSON.stringify(data))
}
export function getUser() {
  try { return JSON.parse(localStorage.getItem('zz_mp_user') || 'null') } catch { return null }
}
export function clearAuth() {
  localStorage.removeItem('zz_mp_token')
  localStorage.removeItem('zz_mp_user')
}

let redirecting401 = false
function clearAndRedirectLogin() {
  clearAuth()
  window.dispatchEvent(new Event('mp-auth-expired'))
  if (redirecting401) return
  redirecting401 = true
  toast('登录已过期，请重新登录')
  if (!location.pathname.endsWith('/login')) {
    setTimeout(() => {
      redirecting401 = false
      location.href = '/pages/user/login'
    }, 300)
  } else {
    redirecting401 = false
  }
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '',
  timeout: 15000,
})

http.interceptors.request.use((config) => {
  const token = getToken()
  if (token) config.headers.Authorization = token
  return config
})

http.interceptors.response.use(
  (resp) => {
    const res = resp.data
    const silent = Boolean(resp.config?.silent)
    if (res && typeof res.code === 'number') {
      if (res.code === 200) return res.data
      if (res.code === 401) {
        if (!silent) clearAndRedirectLogin()
        else { clearAuth(); window.dispatchEvent(new Event('mp-auth-expired')) }
        return Promise.reject(new Error(res.message || '未登录'))
      }
      if (res.code === 403) {
        if (!silent) toast(res.message || '无权访问')
        return Promise.reject(new Error(res.message || '无权访问'))
      }
      if (!silent) toast(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (err) => {
    const silent = Boolean(err.config?.silent)
    if (err.response?.status === 401) {
      if (!silent) clearAndRedirectLogin()
      else { clearAuth(); window.dispatchEvent(new Event('mp-auth-expired')) }
    } else if (!silent) {
      toast(err.response?.data?.message || err.message || '网络异常')
    }
    return Promise.reject(err)
  },
)

export default http
