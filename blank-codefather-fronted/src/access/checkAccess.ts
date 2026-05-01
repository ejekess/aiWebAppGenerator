import ACCESS_ENUM from './accessEnum'
/**
 * 检查访问权限
 * @param loginUser 登录用户
 * @param needAccess 需要的权限
 * @returns 是否有权限
 */
const checkAccess = (loginUser: any, needAccess = ACCESS_ENUM.NOT_LOGIN) => {
  const loginUserAccess = loginUser?.userRole ?? ACCESS_ENUM.NOT_LOGIN
  if (needAccess == ACCESS_ENUM.NOT_LOGIN) {
    return true
  }

  if (needAccess == ACCESS_ENUM.USER && loginUserAccess == ACCESS_ENUM.NOT_LOGIN) {
    return false
  }

  if (needAccess == ACCESS_ENUM.ADMIN && loginUserAccess != ACCESS_ENUM.ADMIN) {
    return false
  }

  return true
}

export default checkAccess
