import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import UserLoginPage from '@/user/UserLoginPage.vue'
import UserRegisterPage from '@/user/UserRegisterPage.vue'
import UserManagePage from '@/admin/UserManagePage.vue'
import NoAuthPage from '@/views/NoAuthPage.vue'
import ACCESS_ENUM from '@/access/accessEnum'
import AppChatPage from '@/app/AppChatPage.vue'
import AppManagePage from '@/admin/AppManagePage.vue'
import AppEditPage from '@/app/AppEditPage.vue'
import ConversationTurnManagePage from '@/admin/ConversationTurnManagePage.vue'

export const routes = [
  {
    path: '/',
    name: '主页',
    component: HomeView,
  },
  {
    path: '/about',
    name: '关于',
    component: () => import('../views/AboutView.vue'),
  },
  {
    path: '/user/login',
    name: '用户登录',
    component: UserLoginPage,
    meta: {
      hideInMenu: true,
    },
  },
  {
    path: '/user/register',
    name: '用户注册',
    component: UserRegisterPage,
    meta: {
      hideInMenu: true,
    },
  },
  {
    path: '/noAuth',
    name: '无权限',
    component: NoAuthPage,
    meta: {
      hideInMenu: true,
    },
  },
  {
    path: '/admin/userManage',
    name: '用户管理',
    component: UserManagePage,
    meta: {
      access: ACCESS_ENUM.ADMIN,
    },
  },
  {
    path: '/app/chat/:id',
    name: '应用生成',
    component: AppChatPage,
    meta: {
      hideInMenu: true,
      access: ACCESS_ENUM.USER,
    },
  },
  {
    path: '/app/edit/:id',
    name: '应用编辑',
    component: AppEditPage,
    meta: {
      hideInMenu: true,
      access: ACCESS_ENUM.USER,
    },
  },
  {
    path: '/admin/appManage',
    name: '应用管理',
    component: AppManagePage,
    meta: {
      access: ACCESS_ENUM.ADMIN,
    },
  },
  {
    path: '/admin/conversationTurnManage',
    name: '对话管理',
    component: ConversationTurnManagePage,
    meta: {
      access: ACCESS_ENUM.ADMIN,
    },
  },
]

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes,
})

export default router
