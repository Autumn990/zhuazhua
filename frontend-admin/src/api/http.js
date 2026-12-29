import axios from 'axios'
import { ElMessage } from 'element-plus'

let redirecting401 = false

function clearAndRedirectLogin(silent = false) {
  localStorage.removeItem('zz_admin_token')
  localStorage.removeItem('zz_admin_user')
  window.dispatchEvent(new Event('admin-auth-expired'))
  if (silent || redirecting401) return
  redirecting401 = true
  if (location.pathname !== '/login') {
    location.href = '/login'
  } else {
    redirecting401 = false
  }
}

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE || '',
  timeout: 15000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('zz_admin_token')
  if (token) {
    config.headers.Authorization = token
  }
  return config
})

http.interceptors.response.use(
  (resp) => {
    const res = resp.data
    const silent = Boolean(resp.config?.silent)
    if (res instanceof Blob) {
      return res
    }
    if (res && typeof res.code === 'number') {
      if (res.code === 200) {
        return res.data
      }
      if (res.code === 401) {
        clearAndRedirectLogin(silent)
        return Promise.reject(new Error(res.message || '未登录'))
      }
      if (res.code === 403) {
        if (!silent) ElMessage.error(res.message || '无权访问管理后台（仅限救助站管理员）')
        return Promise.reject(new Error(res.message || '无权访问'))
      }
      if (!silent) ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (err) => {
    const silent = Boolean(err.config?.silent)
    const status = err.response?.status
    if (status === 401) {
      clearAndRedirectLogin(silent)
    } else if (status === 403) {
      if (!silent) ElMessage.error('无权访问管理后台（仅限救助站管理员）')
    } else if (!silent) {
      ElMessage.error(err.response?.data?.message || err.message || '网络异常')
    }
    return Promise.reject(err)
  },
)

export default http
