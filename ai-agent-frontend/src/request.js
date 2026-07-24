import axios from 'axios'
import { BASE_URL } from './config'

/**
 * axios 通用请求实例（用于非流式接口）
 * 流式 SSE 接口不走这里，见 src/api/ai.js
 */
const request = axios.create({
  baseURL: BASE_URL,
  timeout: 60000,
  withCredentials: true
})

// 响应拦截器
request.interceptors.response.use(
  (response) => response.data,
  (error) => {
    console.error('请求失败', error)
    return Promise.reject(error)
  }
)

export default request
