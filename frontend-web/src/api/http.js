import axios from 'axios'

let toastFn = (m) => console.warn(m)
export function registerToast(fn) { toastFn = fn }
export function toast(msg) { toastFn(msg) }

function clearAndRedirectLogin() {
  localStorage.removeItem('zz_web_token')
  localStorage.removeItem('zz_web_user')
  toast('请先登录后再操作')
  if (location.pathname !== '/login') {
    location.href = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`
  }
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '',
  timeout: 15000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('zz_web_token')
  if (token) config.headers.Authorization = token
  return config
})

http.interceptors.response.use(
  (resp) => {
    const res = resp.data
    if (res && typeof res.code === 'number') {
      if (res.code === 200) return res.data
      if (res.code === 401) {
        clearAndRedirectLogin()
        return Promise.reject(new Error(res.message || '未登录'))
      }
      if (res.code === 403) {
        toast(res.message || '无权访问')
        return Promise.reject(new Error(res.message || '无权访问'))
      }
      toast(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (err) => {
    const status = err.response?.status
    if (status === 401) {
      clearAndRedirectLogin()
    } else {
      toast(err.response?.data?.message || err.message || '网络异常')
    }
    return Promise.reject(err)
  },
)

export default http
