<script setup lang="ts">
import { computed } from 'vue'
import { getCodeGenTypeLabel } from '@/constants/appMeta'
import { USER_DEFAULT_AVATAR } from '@/constants/userMeta'

const props = defineProps<{
  app?: API.AppVO
  canManage: boolean
  deleting: boolean
}>()

const emit = defineEmits<{
  (e: 'edit'): void
  (e: 'delete'): void
}>()

const creatorAvatar = computed(() => props.app?.user?.userAvatar || USER_DEFAULT_AVATAR)
const creatorName = computed(() => props.app?.user?.userName || '未知用户')
const codeGenTypeLabel = computed(() => getCodeGenTypeLabel(props.app?.codeGenType))

const formatDateTime = (time?: string) => {
  if (!time) {
    return '-'
  }
  const date = new Date(time)
  if (Number.isNaN(date.getTime())) {
    return time
  }
  const pad = (num: number) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`
}
</script>

<template>
  <div class="app-detail-popover">
    <div class="detail-block">
      <div class="detail-title">应用基础信息</div>
      <div class="creator-row">
        <img :src="creatorAvatar" alt="creator" class="creator-avatar" />
        <span>{{ creatorName }}</span>
      </div>
      <div class="meta-row">生成类型：{{ codeGenTypeLabel }}</div>
      <div class="meta-row">创建时间：{{ formatDateTime(app?.createTime) }}</div>
    </div>

    <div v-if="canManage" class="detail-block">
      <div class="detail-title">操作栏</div>
      <div class="op-row">
        <a-button size="small" @click="emit('edit')">修改</a-button>
        <a-button size="small" danger :loading="deleting" @click="emit('delete')">删除</a-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.app-detail-popover {
  min-width: 280px;
}

.detail-block + .detail-block {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px solid #f0f0f0;
}

.detail-title {
  font-size: 13px;
  color: #64748b;
  margin-bottom: 8px;
}

.creator-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
  color: #0f172a;
}

.creator-avatar {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  object-fit: cover;
}

.meta-row {
  font-size: 13px;
  color: #334155;
}

.op-row {
  display: flex;
  gap: 8px;
}
</style>

