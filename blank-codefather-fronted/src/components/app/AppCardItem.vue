<script setup lang="ts">
const props = defineProps<{
  app: API.AppVO
  defaultCover: string
  description: string
}>()

const emit = defineEmits<{
  (e: 'view-chat', app: API.AppVO): void
  (e: 'view-work', app: API.AppVO): void
}>()

const onViewChat = () => emit('view-chat', props.app)
const onViewWork = () => emit('view-work', props.app)
</script>

<template>
  <a-card hoverable class="app-card-item">
    <template #cover>
      <img :src="app.cover || defaultCover" alt="cover" class="app-cover" />
    </template>
    <a-card-meta :title="app.appName || '未命名应用'" :description="description" />
    <div class="app-actions">
      <a-button size="small" @click="onViewChat">查看对话</a-button>
      <a-button v-if="app.deployKey" size="small" type="primary" @click="onViewWork">查看作品</a-button>
    </div>
  </a-card>
</template>

<style scoped>
.app-card-item {
  position: relative;
  border-radius: 12px;
  background: #fff;
  border: 1px solid rgba(15, 23, 42, 0.1);
  transition: transform 0.28s cubic-bezier(0.16, 1, 0.3, 1);
}

.app-card-item:hover {
  transform: translateY(-4px);
}

.app-cover {
  width: 100%;
  height: 180px;
  object-fit: cover;
  background: #eef2ff;
}

.app-actions {
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: 12px;
  display: flex;
  gap: 8px;
  justify-content: flex-end;
  opacity: 0;
  transform: translateY(8px);
  transition: all 0.24s cubic-bezier(0.16, 1, 0.3, 1);
  pointer-events: none;
}

.app-card-item:hover .app-actions {
  opacity: 1;
  transform: translateY(0);
  pointer-events: auto;
}

.app-actions :deep(.ant-btn) {
  box-shadow: 0 4px 14px rgba(15, 23, 42, 0.12);
}

@media (max-width: 768px) {
  .app-actions {
    position: static;
    margin-top: 12px;
    opacity: 1;
    transform: none;
    pointer-events: auto;
  }
}
</style>
