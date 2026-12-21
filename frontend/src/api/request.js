import axios from 'axios'
import { ElMessage } from 'element-plus'
import { clearAuth, getToken } from '@/utils/auth'
import router from '@/router'

const request = axios.create({
  baseURL: '/api',
  timeout: 20000
})

// 请求拦截器：自动携带 JWT Token
request.interceptors.request.use((config) => {
  const token = getToken()
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

// 响应拦截器：统一拆包 Result { code, msg, data }
request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res && typeof res.code === 'number') {
      if (res.code === 200) {
        return res.data
      }
      if (res.code === 401) {
        handleUnauthorized(res.msg)
        return Promise.reject(new Error(res.msg || '未登录'))
      }
      ElMessage.error(res.msg || '请求失败')
      return Promise.reject(new Error(res.msg || '请求失败'))
    }
    return res
  },
  (error) => {
    const status = error?.response?.status
    const msg = error?.response?.data?.msg || error.message || '网络异常，请检查后端服务是否启动'
    if (status === 401) {
      handleUnauthorized(msg)
    } else {
      ElMessage.error(msg)
    }
    return Promise.reject(error)
  }
)

let redirecting = false
function handleUnauthorized(msg) {
  clearAuth()
  if (!redirecting) {
    redirecting = true
    ElMessage.warning(msg || '登录已过期，请重新登录')
    router.replace('/login').finally(() => {
      setTimeout(() => {
        redirecting = false
      }, 500)
    })
  }
}

export default request
