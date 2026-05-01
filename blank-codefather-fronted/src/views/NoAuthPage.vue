<script setup lang="ts">
import { useRouter } from 'vue-router'

const router = useRouter()

const goHome = () => {
  router.push('/')
}

const goBack = () => {
  router.back()
}
</script>

<template>
  <div class="no-auth-page">
    <a-result status="403" title="403" sub-title="抱歉，您无权访问该页面。">
      <template #extra>
        <a-button type="primary" @click="goHome">返回首页</a-button>
        <a-button @click="goBack">返回上一页</a-button>
      </template>
    </a-result>
  </div>
</template>

<style scoped>
.no-auth-page {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: calc(100vh - 68px);
  background: #f5f7fa;
  padding: 24px;
}
</style>
