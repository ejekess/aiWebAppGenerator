<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { userRegister } from '@/api/userController'

const router = useRouter()

const formState = reactive<API.UserRegisterRequest>({
  userAccount: '',
  userPassword: '',
  checkPassword: '',
})

const loading = ref(false)

const handleRegister = async () => {
  // Frontend verification: Password matching
  if (formState.userPassword !== formState.checkPassword) {
    message.error('两次输入的密码不一致！')
    return
  }

  loading.value = true
  try {
    const res = await userRegister(formState)
    if (res.data.code === 0) {
      message.success('注册成功，请登录')
      router.push({ path: '/user/login', replace: true })
    } else {
      message.error(res.data.message || '注册失败')
    }
  } catch (error: any) {
    message.error('网络错误或服务器异常')
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <div class="auth-box">
      <div class="auth-header">
        <h2 class="auth-title">创建账号</h2>
        <p class="auth-subtitle">Join us today! Please fill in your details.</p>
      </div>

      <a-form :model="formState" layout="vertical" @finish="handleRegister" class="auth-form">
        <a-form-item
          name="userAccount"
          label="账号"
          :rules="[
            { required: true, message: '请输入账号！' },
            { min: 4, message: '账号不能少于4位！' },
          ]"
        >
          <a-input
            v-model:value="formState.userAccount"
            placeholder="请输入账号"
            size="large"
            allow-clear
            class="custom-input"
          />
        </a-form-item>

        <a-form-item
          name="userPassword"
          label="密码"
          :rules="[
            { required: true, message: '请输入密码！' },
            { min: 8, message: '密码不能少于8位！' },
          ]"
        >
          <a-input-password
            v-model:value="formState.userPassword"
            placeholder="请输入密码（不少于8位）"
            size="large"
            allow-clear
            class="custom-input"
          />
        </a-form-item>

        <a-form-item
          name="checkPassword"
          label="确认密码"
          :rules="[
            { required: true, message: '请确认密码！' },
            { min: 8, message: '密码不能少于8位！' },
          ]"
        >
          <a-input-password
            v-model:value="formState.checkPassword"
            placeholder="请再次输入密码"
            size="large"
            allow-clear
            class="custom-input"
          />
        </a-form-item>

        <a-form-item>
          <a-button
            type="primary"
            html-type="submit"
            size="large"
            block
            class="submit-btn"
            :loading="loading"
          >
            注册
          </a-button>
        </a-form-item>

        <div class="auth-footer">
          <span class="text">已有账号？</span>
          <router-link to="/user/login" class="link">前往登录</router-link>
        </div>
      </a-form>
    </div>
  </div>
</template>

<style scoped>
.auth-page {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: calc(100vh - 68px); /* Adjust based on your header height */
  background: linear-gradient(135deg, #f5f7fa 0%, #e8ecf2 100%);
  padding: 24px;
}

.auth-box {
  width: 100%;
  max-width: 440px;
  background: rgba(255, 255, 255, 0.85);
  backdrop-filter: blur(12px);
  padding: 48px;
  border-radius: 20px;
  box-shadow: 0 16px 48px rgba(0, 0, 0, 0.06);
  border: 1px solid rgba(255, 255, 255, 0.4);
}

.auth-header {
  text-align: center;
  margin-bottom: 36px;
}

.auth-title {
  font-size: 28px;
  font-weight: 700;
  color: #1a1a2e;
  margin-bottom: 8px;
  background: linear-gradient(90deg, #1a6bff, #a78bfa);
  -webkit-background-clip: text;
  -webkit-text-fill-color: transparent;
}

.auth-subtitle {
  font-size: 14px;
  color: #64748b;
}

.auth-form {
  margin-top: 16px;
}

/* Customizing Ant Design inputs */
.custom-input {
  border-radius: 8px;
  border-color: #e2e8f0;
  transition: all 0.3s ease;
}

.custom-input:hover,
.custom-input:focus {
  border-color: #4f9cff;
  box-shadow: 0 0 0 2px rgba(79, 156, 255, 0.1);
}

.submit-btn {
  margin-top: 8px;
  border-radius: 8px;
  background: linear-gradient(90deg, #4f9cff, #1a6bff);
  border: none;
  font-weight: 600;
  height: 48px;
  font-size: 16px;
  transition: all 0.3s ease;
  box-shadow: 0 4px 12px rgba(26, 107, 255, 0.25);
}

.submit-btn:hover {
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgba(26, 107, 255, 0.35);
}

.auth-footer {
  text-align: center;
  margin-top: 24px;
  font-size: 14px;
}

.auth-footer .text {
  color: #64748b;
}

.auth-footer .link {
  color: #4f9cff;
  font-weight: 500;
  margin-left: 4px;
  text-decoration: none;
  transition: color 0.3s ease;
}

.auth-footer .link:hover {
  color: #1a6bff;
}

@media (max-width: 576px) {
  .auth-box {
    padding: 32px 24px;
  }
}
</style>
