import axios from 'axios'
import { ElMessage } from 'element-plus'

function clearAndRedirectLogin() {
  localStorage.removeItem('zz_admin_token')
  localStorage.removeItem('zz_admin_user')
  if (location.pathname !== '/login') {
    location.href = '/login'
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
    if (res instanceof Blob) {
      return res
    }
    if (res && typeof res.code === 'number') {
      if (res.code === 200) {
        return res.data
      }
      if (res.code === 401) {
        clearAndRedirectLogin()
        return Promise.reject(new Error(res.message || '未登录'))
      }
      if (res.code === 403) {
        ElMessage.error(res.message || '无权访问管理后台（仅限救助站管理员）')
        return Promise.reject(new Error(res.message || '无权访问'))
      }
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || '请求失败'))
    }
    return res
  },
  (err) => {
    const status = err.response?.status
    if (status === 401) {
      clearAndRedirectLogin()
    } else if (status === 403) {
      ElMessage.error('无权访问管理后台（仅限救助站管理员）')
    } else {
      ElMessage.error(err.response?.data?.message || err.message || '网络异常')
    }
    return Promise.reject(err)
  },
)

export default http
