import axios from 'axios'

let toastFn = (m) => console.warn(m)
export function registerToast(fn) { toastFn = fn }
export function toast(msg) { toastFn(msg) }

const http = axios.create({ timeout: 15000 })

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
      toast(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (err) => {
    const status = err.response?.status
    if (status === 401) {
      localStorage.removeItem('zz_web_token')
      localStorage.removeItem('zz_web_user')
      toast('请先登录后再操作')
      if (location.pathname !== '/login') {
        location.href = `/login?redirect=${encodeURIComponent(location.pathname + location.search)}`
      }
    } else {
      toast(err.response?.data?.message || err.message || '网络异常')
    }
    return Promise.reject(err)
  },
)

export default http
