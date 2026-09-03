import axios from 'axios'
import { ElMessage } from 'element-plus'
import { getToken, removeToken } from './auth'
import router from '../router'

// 统一响应结构: Result<T> { code, msg, data }
const service = axios.create({
  baseURL: '/api',
  timeout: 15000
})

// 请求拦截: 自动带 token
service.interceptors.request.use(
  (config) => {
    const token = getToken()
    if (token) {
      config.headers['Authorization'] = 'Bearer ' + token
    }
    return config
  },
  (error) => Promise.reject(error)
)

// 响应拦截: 统一解包 + 401/403 处理
service.interceptors.response.use(
  (response) => {
    // 文件下载(blob): 直接把原始响应体连同响应头交回调用方, 不走 Result 解包
    if (response.config && response.config.responseType === 'blob') {
      return { blob: response.data, headers: response.headers }
    }
    const res = response.data
    // 业务成功(code === 200) 直接返回 data
    if (res && res.code === 200) {
      return res.data
    }
    // 业务失败: 提示错误信息
    const msg = (res && res.msg) || '请求失败'
    ElMessage.error(msg)
    // 未登录 -> 跳登录
    if (res && (res.code === 1000 || res.code === 401)) {
      removeToken()
      router.replace('/login')
    }
    return Promise.reject(new Error(msg))
  },
  (error) => {
    const status = error.response && error.response.status
    if (status === 403) {
      ElMessage.error('无权访问该资源(越权)')
    } else if (status === 401) {
      removeToken()
      router.replace('/login')
    } else {
      ElMessage.error(error.message || '网络异常')
    }
    return Promise.reject(error)
  }
)

export default service
