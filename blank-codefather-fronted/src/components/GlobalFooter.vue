<script setup lang="ts">
// GlobalFooter: 全局底部版权信息组件
</script>

<template>
  <a-layout-footer class="global-footer">
    <span> © {{ new Date().getFullYear() }}</span>
  </a-layout-footer>
</template>

<style scoped>
.global-footer {
  text-align: center;
  background: #f0f2f5;
  color: rgba(0, 0, 0, 0.45);
  font-size: 14px;
  padding: 12px 50px;
  border-top: 1px solid #e8e8e8;
}
</style>
