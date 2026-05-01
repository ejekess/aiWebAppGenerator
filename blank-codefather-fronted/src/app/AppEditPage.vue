<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser'
import { adminGetAppById, adminUpdateApp, getMyAppById, updateApp } from '@/api/appController'
import ACCESS_ENUM from '@/access/accessEnum'
import { APP_DEPLOY_BASE_URL } from '@/config/runtimeEnv'
import { APP_DEFAULT_COVER, APP_PRIORITY_OPTIONS, getCodeGenTypeLabel } from '@/constants/appMeta'
import { USER_DEFAULT_AVATAR } from '@/constants/userMeta'

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

const appDetail = ref<API.AppVO>()
const loading = ref(false)
const submitting = ref(false)

const formState = ref({
  id: '',
  appName: '',
  cover: '',
  priority: 0,
  initPrompt: '',
})

const isAdmin = computed(() => loginUserStore.loginUser?.userRole === ACCESS_ENUM.ADMIN)
const currentUserId = computed(() => String(loginUserStore.loginUser?.id ?? ''))
const canEditByUser = computed(() => {
  if (isAdmin.value) {
    return true
  }
  return !!appDetail.value?.userId && String(appDetail.value.userId) === currentUserId.value
})
const coverPreview = computed(() => formState.value.cover || APP_DEFAULT_COVER)
const creatorName = computed(() => appDetail.value?.user?.userName || '未知')
const creatorAvatar = computed(() => appDetail.value?.user?.userAvatar || USER_DEFAULT_AVATAR)

const applyAppData = (data?: Partial<API.AppVO>) => {
  if (!data) {
    return
  }
  appDetail.value = {
    ...(appDetail.value || {}),
    ...data,
  }
  formState.value = {
    id: data.id || formState.value.id,
    appName: data.appName || '',
    cover: data.cover || '',
    priority: data.priority ?? 0,
    initPrompt: data.initPrompt || '',
  }
}

const tryLoadSnapshot = () => {
  const raw = String(route.query.snapshot || '')
  if (!raw) {
    return false
  }
  try {
    const snapshot = JSON.parse(decodeURIComponent(raw)) as Partial<API.AppVO>
    applyAppData(snapshot)
    return true
  } catch {
    return false
  }
}

const fetchAppDetail = async () => {
  const appId = String(route.params.id || '')
  if (!appId) {
    return
  }
  const hasSnapshot = tryLoadSnapshot()
  loading.value = true
  try {
    const res = isAdmin.value ? await adminGetAppById({ id: appId }) : await getMyAppById({ id: appId })
    if (res.data.code === 0 && res.data.data) {
      applyAppData(res.data.data)
      return
    }
    if (hasSnapshot) {
      message.warning('当前应用暂无编辑权限，已进入只读模式')
      return
    }
    message.error(res.data.message || '获取应用详情失败')
  } catch {
    if (hasSnapshot) {
      message.warning('当前应用暂无编辑权限，已进入只读模式')
      return
    }
    message.error('获取应用详情失败')
  } finally {
    loading.value = false
  }
}

const doSubmit = async () => {
  if (!formState.value.id) {
    return
  }
  if (!formState.value.appName.trim()) {
    message.warning('请输入应用名称')
    return
  }
  if (!canEditByUser.value) {
    message.warning('暂无编辑权限，仅支持查看')
    return
  }
  submitting.value = true
  try {
    if (isAdmin.value) {
      const res = await adminUpdateApp({
        id: formState.value.id,
        appName: formState.value.appName.trim(),
        cover: formState.value.cover.trim(),
        priority: formState.value.priority,
      })
      if (res.data.code === 0) {
        message.success('更新成功')
        await fetchAppDetail()
        return
      }
      message.error(res.data.message || '更新失败')
      return
    }
    const res = await updateApp({
      id: formState.value.id,
      appName: formState.value.appName.trim(),
    })
    if (res.data.code === 0) {
      message.success('更新成功')
      await fetchAppDetail()
      return
    }
    message.error(res.data.message || '更新失败')
  } finally {
    submitting.value = false
  }
}

const resetForm = () => {
  applyAppData(appDetail.value)
}

const gotoChat = () => {
  if (!formState.value.id) {
    return
  }
  router.push({
    path: `/app/chat/${formState.value.id}`,
    query: {
      view: '1',
    },
  })
}

const formatDateTime = (time?: string) => {
  if (!time) {
    return '-'
  }
  const date = new Date(time)
  if (Number.isNaN(date.getTime())) {
    return time
  }
  const pad = (num: number) => String(num).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

onMounted(() => {
  fetchAppDetail()
})
</script>

<template>
  <div class="app-edit-page">
    <div class="top-bar">
      <a-button type="link" class="back-btn" @click="router.back()">← 返回</a-button>
      <h1>编辑应用信息</h1>
    </div>

    <a-card :loading="loading" class="section-card">
      <template #title>基本信息</template>

      <a-alert
        v-if="!canEditByUser"
        type="warning"
        show-icon
        message="当前仅可查看，暂无编辑权限"
        class="warn"
      />

      <a-form layout="vertical">
        <a-form-item label="应用名称" required>
          <a-input
            v-model:value="formState.appName"
            :maxlength="50"
            show-count
            placeholder="请输入应用名称"
            :disabled="!canEditByUser"
          />
        </a-form-item>

        <a-form-item label="应用封面">
          <a-input
            v-model:value="formState.cover"
            placeholder="请输入封面地址"
            :disabled="!isAdmin || !canEditByUser"
          />
          <div class="cover-preview-wrap">
            <img :src="coverPreview" alt="cover-preview" class="cover-preview" />
          </div>
          <div class="form-tip">支持图片链接，建议尺寸：400x300</div>
        </a-form-item>

        <a-form-item label="优先级">
          <a-select
            v-model:value="formState.priority"
            :options="APP_PRIORITY_OPTIONS"
            :disabled="!isAdmin || !canEditByUser"
            style="width: 180px"
          />
          <div class="form-tip">仅支持普通应用和精品应用</div>
        </a-form-item>

        <a-form-item label="初始提示词">
          <a-textarea
            v-model:value="formState.initPrompt"
            :maxlength="1000"
            show-count
            :rows="6"
            disabled
            placeholder="暂无初始提示词"
          />
          <div class="form-tip">初始提示词不可修改</div>
        </a-form-item>

        <a-form-item label="生成类型">
          <a-input :value="getCodeGenTypeLabel(appDetail?.codeGenType)" disabled />
          <div class="form-tip">生成类型不可修改</div>
        </a-form-item>

        <a-form-item label="部署密钥">
          <a-input :value="appDetail?.deployKey || '-'" disabled />
          <div class="form-tip">部署密钥不可修改</div>
        </a-form-item>

        <div class="action-row">
          <a-button type="primary" :loading="submitting" :disabled="!canEditByUser" @click="doSubmit">
            保存修改
          </a-button>
          <a-button @click="resetForm">重置</a-button>
          <a-button type="link" @click="gotoChat">进入对话</a-button>
        </div>
      </a-form>
    </a-card>

    <a-card class="section-card">
      <template #title>应用信息</template>
      <div class="info-table">
        <div class="info-cell label">应用ID</div>
        <div class="info-cell">{{ appDetail?.id || '-' }}</div>
        <div class="info-cell label">创建者</div>
        <div class="info-cell creator-cell">
          <img :src="creatorAvatar" alt="creator" class="creator-avatar" />
          <span>{{ creatorName }}</span>
        </div>

        <div class="info-cell label">创建时间</div>
        <div class="info-cell">{{ formatDateTime(appDetail?.createTime) }}</div>
        <div class="info-cell label">更新时间</div>
        <div class="info-cell">{{ formatDateTime(appDetail?.updateTime) }}</div>

        <div class="info-cell label">部署时间</div>
        <div class="info-cell">{{ formatDateTime(appDetail?.deployedTime) }}</div>
        <div class="info-cell label">访问链接</div>
        <div class="info-cell">
          <a
            v-if="appDetail?.deployKey"
            :href="`${APP_DEPLOY_BASE_URL}/${appDetail.deployKey}`"
            target="_blank"
          >
            查看预览
          </a>
          <span v-else>-</span>
        </div>
      </div>
    </a-card>
  </div>
</template>

<style scoped>
.app-edit-page {
  max-width: 1280px;
  margin: 12px auto;
  padding: 0 12px 24px;
}

.top-bar {
  display: flex;
  align-items: center;
  gap: 16px;
  margin-bottom: 14px;
}

.top-bar h1 {
  margin: 0;
  font-size: 44px;
  line-height: 1.1;
  font-weight: 700;
}

.back-btn {
  padding-left: 0;
}

.section-card {
  border-radius: 12px;
  margin-bottom: 16px;
}

.warn {
  margin-bottom: 14px;
}

.cover-preview-wrap {
  margin-top: 10px;
  border: 1px solid #f0f0f0;
  border-radius: 8px;
  padding: 14px;
  background: #fafafa;
}

.cover-preview {
  width: 280px;
  max-width: 100%;
  border-radius: 6px;
  object-fit: cover;
}

.form-tip {
  color: #8c8c8c;
  margin-top: 6px;
}

.action-row {
  display: flex;
  gap: 8px;
}

.info-table {
  display: grid;
  grid-template-columns: 18% 32% 18% 32%;
  border: 1px solid #f0f0f0;
  border-radius: 10px;
  overflow: hidden;
}

.info-cell {
  padding: 18px 16px;
  border-right: 1px solid #f0f0f0;
  border-bottom: 1px solid #f0f0f0;
  background: #fff;
  font-size: 18px;
}

.info-cell:nth-child(4n) {
  border-right: none;
}

.info-cell:nth-last-child(-n + 4) {
  border-bottom: none;
}

.info-cell.label {
  background: #fafafa;
  font-weight: 600;
}

.creator-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.creator-avatar {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  object-fit: cover;
}

@media (max-width: 768px) {
  .top-bar h1 {
    font-size: 28px;
  }

  .info-table {
    grid-template-columns: 1fr 1fr;
  }

  .info-cell {
    font-size: 14px;
    padding: 12px;
  }

  .info-cell:nth-child(2n) {
    border-right: none;
  }

  .info-cell:nth-child(4n) {
    border-right: 1px solid #f0f0f0;
  }

  .info-cell:nth-last-child(-n + 4) {
    border-bottom: 1px solid #f0f0f0;
  }

  .info-cell:nth-last-child(-n + 2) {
    border-bottom: none;
  }
}
</style>
