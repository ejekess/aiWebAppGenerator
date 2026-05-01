package com.ljy.blankcodefather.service;

import com.ljy.blankcodefather.model.dto.user.LoginUserVO;
import com.ljy.blankcodefather.model.dto.user.UserQueryRequest;
import com.ljy.blankcodefather.model.dto.user.UserVO;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import com.ljy.blankcodefather.model.entity.User;
import jakarta.servlet.http.HttpServletRequest;

import java.util.List;

/**
 * 用户 服务层。
 *
 * @author blank for ljy
 */
public interface UserService extends IService<User> {
    long userRegister(String userAccount, String userPassword, String checkPassword);
    String getEncryptPassword(String usePassword);
    LoginUserVO getLoginUserVO(User user);
    LoginUserVO userLogin(String userAccount, String userPassword, HttpServletRequest request);
    User getLoginUser(HttpServletRequest request);

    /**
     * 用户登出
     * @param request
     * @return
     */
    boolean userLogout(HttpServletRequest request);
    UserVO getUserVO(User user);
    List<UserVO> getUserVOList(List<User> userList);
    QueryWrapper getQueryWrapper(UserQueryRequest userQueryRequest);
}
