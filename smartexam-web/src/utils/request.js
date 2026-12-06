import axios from 'axios'
import { ElMessage } from 'element-plus'

export const TOKEN_KEY = 'smartexam_token'
export const USER_KEY = 'smartexam_user'

const service = axios.create({
  baseURL: '/api',
  timeout: 30000
})

let redirecting = false

function goLogin() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
  if (redirecting) return
  if (window.location.pathname === '/login') return
  redirecting = true
  ElMessage.error('登录状态已失效，请重新登录')
  const redirect = encodeURIComponent(window.location.pathname + window.location.search)
  window.location.replace(`/login?redirect=${redirect}`)
}

service.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem(TOKEN_KEY)
    if (token) {
      config.headers = config.headers || {}
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

service.interceptors.response.use(
  (response) => {
    const config = response.config || {}

    // 文件流：返回完整响应，便于读取文件名
    if (config.responseType === 'blob') {
      return response
    }

    const body = response.data
    if (body && typeof body === 'object' && Object.prototype.hasOwnProperty.call(body, 'code')) {
      if (body.code === 200) {
        return body.data
      }
      if (!config.silent) {
        ElMessage.error(body.message || '请求失败')
      }
      if (body.code === 401) {
        goLogin()
      }
      return Promise.reject(new Error(body.message || '请求失败'))
    }
    return body
  },
  (error) => {
    const status = error.response && error.response.status
    const config = error.config || {}
    if (status === 401) {
      goLogin()
      return Promise.reject(error)
    }
    if (!config.silent) {
      let message = '网络异常，请稍后重试'
      if (error.response && error.response.data) {
        const data = error.response.data
        if (typeof data === 'string') {
          message = data
        } else if (data.message) {
          message = data.message
        }
      } else if (error.code === 'ECONNABORTED') {
        message = '请求超时，请稍后重试'
      }
      ElMessage.error(message)
    }
    return Promise.reject(error)
  }
)

export default service
