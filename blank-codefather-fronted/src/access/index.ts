import router from '@/router'
import { useLoginUserStore } from '@/stores/loginUser'
import { message } from 'ant-design-vue'
import ACCESS_ENUM from './accessEnum'
import checkAccess from './checkAccess'

let fisrtFetchUser = true

router.beforeEach(async (to, from, next) => {
  const loginUserStore = useLoginUserStore()
  let loginUser = loginUserStore.loginUser
  const needAccess = (to.meta?.access as string) ?? ACCESS_ENUM.NOT_LOGIN
  if (!loginUser || !loginUser.userRole) {
    await loginUserStore.fetchLoginUser()
    loginUser = loginUserStore.loginUser
  }

  if (needAccess !== ACCESS_ENUM.NOT_LOGIN) {
    if (!loginUser || !loginUser.userRole || loginUser.userRole === ACCESS_ENUM.NOT_LOGIN) {
      {
        message.warning('请先登录')
        next(`/user/login?redirect=${to.fullPath}`)
        return
      }
    }

    if (!checkAccess(loginUser, needAccess)) {
      message.warning('无权限')
      next(`/noAuth`)
      return
    }
  }
  next()
})
