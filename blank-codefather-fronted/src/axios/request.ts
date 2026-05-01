import axios from 'axios'
import { message } from 'ant-design-vue'
import { API_BASE_URL } from '@/config/runtimeEnv'

// 创建 Axios 实例
const myAxios = axios.create({
  baseURL: API_BASE_URL,
  timeout: 60000,
  withCredentials: true,
})

// 全局请求拦截器
myAxios.interceptors.request.use(
  function (config) {
    // Do something before request is sent
    return config
  },
  function (error) {
    // Do something with request error
    return Promise.reject(error)
  },
)

// 全局响应拦截器
myAxios.interceptors.response.use(
  function (response) {
    const { data } = response
    // 未登录
    if (data.code === 40100) {
      // 判断请求的 URL 包含获取登录用户信息的接口
      const isGetLoginUserRequest =
        response.config.url?.includes('user/get/login') ||
        response.request?.responseURL?.includes('user/get/login')

      // 如果不是获取用户信息的请求，才发警告
      if (!isGetLoginUserRequest) {
        // 如果用户目前不是已经在用户登录页面，才跳转到登录页面
        if (!window.location.pathname.includes('/user/login')) {
          message.warning('请先登录')
          window.location.href = `/user/login?redirect=${window.location.href}`
        }
      }
    }
    return response
  },
  function (error) {
    // Any status codes that falls outside the range of 2xx cause this function to trigger
    // Do something with response error
    return Promise.reject(error)
  },
)

export default myAxios
