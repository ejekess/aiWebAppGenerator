<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { addApp, listGoodAppByPage, listMyAppByPage } from '@/api/appController'
import { message } from 'ant-design-vue'
import { useLoginUserStore } from '@/stores/loginUser'
import { useRouter } from 'vue-router'
import { APP_DEPLOY_BASE_URL } from '@/config/runtimeEnv'
import { APP_DEFAULT_COVER } from '@/constants/appMeta'
import AppCardItem from '@/components/app/AppCardItem.vue'

const router = useRouter()
const loginUserStore = useLoginUserStore()
const prompt = ref('')
const creating = ref(false)

const myApps = ref<API.AppVO[]>([])
const goodApps = ref<API.AppVO[]>([])
const myTotal = ref(0)
const goodTotal = ref(0)

// 防止同一个页面中多次点击创建按钮
const myLoading = ref(false)
const goodLoading = ref(false)

const myQuery = ref<API.AppQueryRequest>({
  pageNum: 1,
  pageSize: 6,
  appName: '',
})
const goodQuery = ref<API.AppQueryRequest>({
  pageNum: 1,
  pageSize: 6,
  appName: '',
})

const canCreate = computed(() => !!loginUserStore.loginUser?.id)
const defaultCover = APP_DEFAULT_COVER
const panelRefs = ref<HTMLElement[]>([])
const activePanel = ref(0)
const switchingPanel = ref(false)
const quickPrompts = [
  '帮我创建一个个人博客网站，首页包含个人介绍、技术栈、项目经历和联系方式，支持深色模式切换，文章列表按时间倒序展示，并提供文章详情页、标签筛选、关键词搜索与阅读量统计功能。',
  '帮我生成一个企业官网，包含品牌故事、核心产品、客户案例、新闻动态和联系我们页面，整体风格简洁商务，支持中英双语切换，首页有轮播 Banner，表单提交后给出成功提示并支持防重复提交。',
  '帮我做一个在线课程展示网站，包含课程分类、课程详情、讲师介绍、用户评价和购买咨询模块，首页突出热门课程和限时活动，支持按难度和方向筛选课程，移动端也能保持良好阅读和交互体验。',
  '帮我创建一个餐饮门店官网，包含门店介绍、菜单展示、特色推荐、营业时间和到店导航，支持菜品分类浏览、图片预览和在线预约功能，页面风格偏温暖活力，并在首页突出新品和优惠活动信息。',
]
let unlockTimer: number | null = null

const formatTime = (time?: string) => {
  if (!time) {
    return '刚刚'
  }
  const date = new Date(time).getTime()
  if (Number.isNaN(date)) {
    return time
  }
  const diff = Date.now() - date
  if (diff < 60 * 1000) {
    return '刚刚'
  }
  if (diff < 60 * 60 * 1000) {
    return `${Math.floor(diff / (60 * 1000))} 分钟前`
  }
  if (diff < 24 * 60 * 60 * 1000) {
    return `${Math.floor(diff / (60 * 60 * 1000))} 小时前`
  }
  return `${Math.floor(diff / (24 * 60 * 60 * 1000))} 天前`
}

const fetchMyApps = async () => {
  // 【关键优化】如果正在加载中，直接阻止后续逻辑

  if (!canCreate.value) {
    myApps.value = []
    myTotal.value = 0
    return
  }

  if (myLoading.value) {
    return
  }
  myLoading.value = true
  try {
    const res = await listMyAppByPage({
      ...myQuery.value,
      pageSize: Math.min(myQuery.value.pageSize ?? 6, 12),
    })
    if (res.data.code === 0 && res.data.data) {
      myApps.value = res.data.data.records ?? []
      myTotal.value = res.data.data.totalRow ?? 0
    } else {
      message.error(res.data.message || '获取我的应用失败')
    }
  } finally {
    myLoading.value = false
  }
}

const fetchGoodApps = async () => {
  // 【关键优化】如果正在加载中，直接阻止后续逻辑
  if (goodLoading.value) {
    return
  }
  goodLoading.value = true
  try {
    const res = await listGoodAppByPage({
      ...goodQuery.value,
      pageSize: Math.min(goodQuery.value.pageSize ?? 6, 20),
    })
    if (res.data.code === 0 && res.data.data) {
      goodApps.value = res.data.data.records ?? []
      goodTotal.value = res.data.data.totalRow ?? 0
    } else {
      message.error(res.data.message || '获取精选应用失败')
    }
  } finally {
    goodLoading.value = false
  }
}

const handleCreateApp = async () => {
  const initPrompt = prompt.value.trim()
  if (!initPrompt) {
    message.warning('请输入提示词')
    return
  }
  if (!canCreate.value) {
    message.warning('请先登录')
    router.push('/user/login')
    return
  }
  creating.value = true
  try {
    const res = await addApp({
      initPrompt,
    })
    if (res.data.code === 0 && res.data.data) {
      const appId = res.data.data
      message.success('应用创建成功，正在进入对话页')
      router.push({
        path: `/app/chat/${appId}`,
        query: {
          initPrompt,
        },
      })
      return
    }
    message.error(res.data.message || '创建应用失败')
  } finally {
    creating.value = false
  }
}

const gotoChat = (app?: API.AppVO) => {
  if (!app?.id) {
    return
  }
  router.push({
    path: `/app/chat/${app.id}`,
  })
}

const viewWork = (app?: API.AppVO) => {
  if (!app?.deployKey) {
    return
  }
  window.open(`${APP_DEPLOY_BASE_URL}/${app.deployKey}`, '_blank')
}

const applyQuickPrompt = (text: string) => {
  prompt.value = text
}

const registerPanel = (el: Element | null, index: number) => {
  if (el instanceof HTMLElement) {
    panelRefs.value[index] = el
  }
}

const switchPanel = (index: number) => {
  const safeIndex = Math.max(0, Math.min(index, panelRefs.value.length - 1))
  const target = panelRefs.value[safeIndex]
  if (!target || safeIndex === activePanel.value || switchingPanel.value) {
    return
  }
  switchingPanel.value = true
  activePanel.value = safeIndex
  target.scrollIntoView({
    behavior: 'smooth',
    block: 'start',
  })
  if (unlockTimer) {
    window.clearTimeout(unlockTimer)
  }
  unlockTimer = window.setTimeout(() => {
    switchingPanel.value = false
  }, 620)
}

const handleWheel = (event: WheelEvent) => {
  if (window.innerWidth <= 768) {
    return
  }
  if (Math.abs(event.deltaY) < 20 || switchingPanel.value) {
    return
  }
  event.preventDefault()
  const direction = event.deltaY > 0 ? 1 : -1
  switchPanel(activePanel.value + direction)
}

const handleKeydown = (event: KeyboardEvent) => {
  if (window.innerWidth <= 768) {
    return
  }
  if (event.key === 'ArrowDown' || event.key === 'PageDown') {
    event.preventDefault()
    switchPanel(activePanel.value + 1)
    return
  }
  if (event.key === 'ArrowUp' || event.key === 'PageUp') {
    event.preventDefault()
    switchPanel(activePanel.value - 1)
  }
}

const syncCurrentPanel = () => {
  if (!panelRefs.value.length) {
    return
  }
  let nearestIndex = activePanel.value
  let nearestDistance = Number.POSITIVE_INFINITY
  panelRefs.value.forEach((panel, index) => {
    const distance = Math.abs(panel.getBoundingClientRect().top)
    if (distance < nearestDistance) {
      nearestDistance = distance
      nearestIndex = index
    }
  })
  activePanel.value = nearestIndex
}

onMounted(async () => {
  await Promise.all([fetchMyApps(), fetchGoodApps()])
  window.addEventListener('wheel', handleWheel, { passive: false })
  window.addEventListener('keydown', handleKeydown)
  window.addEventListener('scroll', syncCurrentPanel, { passive: true })
})

onBeforeUnmount(() => {
  window.removeEventListener('wheel', handleWheel)
  window.removeEventListener('keydown', handleKeydown)
  window.removeEventListener('scroll', syncCurrentPanel)
  if (unlockTimer) {
    window.clearTimeout(unlockTimer)
  }
})
</script>

<template>
  <div class="home-page">
    <section :ref="(el) => registerPanel(el, 0)" class="screen-panel hero-panel">
      <div class="hero-grid">
        <a-card class="prompt-card glitch-card" :bordered="false">
          <div class="prompt-title">
            <img src="@/assets/logo.png" alt="logo" class="hero-logo" />
            <div>
              <h1>AI 应用生成平台</h1>
              <p>一句话轻松创建网站应用</p>
            </div>
          </div>
          <a-textarea
            v-model:value="prompt"
            :auto-size="{ minRows: 6, maxRows: 8 }"
            placeholder="帮我创建个人博客网站。"
          />
          <div class="quick-prompt-wrap">
            <a-button
              v-for="(item, index) in quickPrompts"
              :key="index"
              class="quick-prompt-item"
              size="small"
              @click="applyQuickPrompt(item)"
            >
              {{ item }}
            </a-button>
          </div>
          <div class="prompt-action">
            <span class="scroll-tip">滚轮下滑切换整屏内容</span>
            <a-button type="primary" shape="round" :loading="creating" @click="handleCreateApp">
              开始生成
            </a-button>
          </div>
        </a-card>
      </div>
    </section>

    <section :ref="(el) => registerPanel(el, 1)" class="screen-panel content-panel">
      <div class="section glitch-card">
        <div class="section-header">
          <h2>我的应用</h2>
          <a-input-search
            v-model:value="myQuery.appName"
            placeholder="按应用名称搜索"
            allow-clear
            @search="fetchMyApps"
          />
        </div>
        <a-spin :spinning="myLoading">
          <a-empty v-if="!myApps.length" description="暂无应用" />
          <a-row v-else :gutter="[16, 16]">
            <a-col v-for="item in myApps" :key="item.id" :xs="24" :sm="12" :md="8">
              <AppCardItem
                :app="item"
                :default-cover="defaultCover"
                :description="formatTime(item.createTime)"
                @view-chat="gotoChat"
                @view-work="viewWork"
              />
            </a-col>
          </a-row>
        </a-spin>
        <div class="pagination-wrap">
          <a-pagination
            v-model:current="myQuery.pageNum"
            v-model:page-size="myQuery.pageSize"
            :total="myTotal"
            :page-size-options="['6', '12', '20']"
            show-size-changer
            @change="fetchMyApps"
          />
        </div>
      </div>
    </section>

    <section :ref="(el) => registerPanel(el, 2)" class="screen-panel content-panel">
      <div class="section glitch-card">
        <div class="section-header">
          <h2>精选应用</h2>
          <a-input-search
            v-model:value="goodQuery.appName"
            placeholder="按应用名称搜索"
            allow-clear
            @search="fetchGoodApps"
          />
        </div>
        <a-spin :spinning="goodLoading">
          <a-empty v-if="!goodApps.length" description="暂无精选应用" />
          <a-row v-else :gutter="[16, 16]">
            <a-col v-for="item in goodApps" :key="item.id" :xs="24" :sm="12" :md="8">
              <AppCardItem
                :app="item"
                :default-cover="defaultCover"
                :description="item.user?.userName || 'BlankCode 官方'"
                @view-chat="gotoChat"
                @view-work="viewWork"
              />
            </a-col>
          </a-row>
        </a-spin>
        <div class="pagination-wrap">
          <a-pagination
            v-model:current="goodQuery.pageNum"
            v-model:page-size="goodQuery.pageSize"
            :total="goodTotal"
            :page-size-options="['6', '12', '20']"
            show-size-changer
            @change="fetchGoodApps"
          />
        </div>
      </div>
    </section>
  </div>
</template>

<style scoped>
.home-page {
  width: 100%;
  --bg: #f6f8fc;
  --line: rgba(15, 23, 42, 0.12);
  --text: #0f172a;
  --muted: #64748b;
  --accent: #1677ff;
  background:
    radial-gradient(circle at 10% 8%, rgba(22, 119, 255, 0.22), transparent 38%),
    radial-gradient(circle at 88% 12%, rgba(6, 182, 212, 0.2), transparent 32%),
    radial-gradient(circle at 75% 82%, rgba(30, 64, 175, 0.18), transparent 40%),
    linear-gradient(120deg, #f4f9ff 0%, #eef5ff 42%, #f8fbff 100%), var(--bg);
  color: var(--text);
}

.screen-panel {
  min-height: 100dvh;
  display: flex;
  align-items: center;
  padding: 28px clamp(16px, 3.2vw, 40px);
  scroll-margin-top: 0;
}

.hero-panel {
  position: relative;
}

.content-panel {
  align-items: flex-start;
  padding-top: clamp(70px, 9vw, 96px);
}

.hero-grid {
  width: min(900px, 100%);
  margin: 0 auto;
  display: block;
}

.prompt-title {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  margin-bottom: 14px;
}

.hero-logo {
  width: 52px;
  height: 52px;
  border-radius: 14px;
  box-shadow: 0 0 0 1px rgba(255, 255, 255, 0.12);
}

.prompt-title h1 {
  margin: 0;
  font-size: clamp(30px, 4vw, 42px);
  line-height: 1.1;
  letter-spacing: -0.04em;
  font-weight: 700;
}

.prompt-title p {
  margin: 0;
  color: var(--muted);
  font-size: 14px;
}

.scroll-tip {
  display: inline-flex;
  align-items: center;
  padding: 6px 10px;
  font-size: 12px;
  color: #1d4ed8;
  border: 1px solid rgba(29, 78, 216, 0.22);
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.78);
}

.glitch-card {
  position: relative;
  overflow: hidden;
  border: 1px solid var(--line);
  background: rgba(255, 255, 255, 0.9);
  box-shadow:
    inset 0 1px 0 rgba(255, 255, 255, 0.65),
    0 12px 36px rgba(15, 23, 42, 0.08);
}

.glitch-card::before {
  content: none;
}

.prompt-card {
  border-radius: 18px;
  padding: clamp(18px, 2.5vw, 28px);
  border: none;
}

.prompt-action {
  display: flex;
  align-items: center;
  gap: 12px;
  justify-content: flex-end;
  margin-top: 16px;
}

.quick-prompt-wrap {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 10px;
  margin-top: 14px;
}

.quick-prompt-item {
  height: auto;
  text-align: left;
  white-space: normal;
  line-height: 1.6;
  padding: 10px 12px;
  border-radius: 10px;
  border: 1px solid rgba(14, 116, 144, 0.2);
  background: rgba(255, 255, 255, 0.72);
  color: #0f172a;
}

.quick-prompt-item:hover {
  border-color: rgba(22, 119, 255, 0.45);
  background: rgba(240, 247, 255, 0.95);
}

.section {
  width: min(1280px, 100%);
  margin: 0 auto;
  border-radius: 16px;
  padding: clamp(16px, 2vw, 24px);
}

.section-header {
  margin-bottom: 16px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
}

.section-header h2 {
  margin: 0;
  font-size: clamp(26px, 3.5vw, 42px);
  font-weight: 700;
  color: var(--text);
  letter-spacing: -0.02em;
}

.section-header :deep(.ant-input-search) {
  max-width: 360px;
}

.pagination-wrap {
  margin-top: 16px;
  display: flex;
  justify-content: flex-end;
}

:deep(.ant-card) {
  background: transparent;
}

:deep(.ant-card-head),
:deep(.ant-card-body),
:deep(.ant-card-meta-title),
:deep(.ant-card-meta-description),
:deep(.ant-typography),
:deep(.ant-empty-description),
:deep(.ant-pagination-item a),
:deep(.ant-pagination-total-text),
:deep(.ant-input),
:deep(.ant-input-textarea-show-count::after) {
  color: var(--text) !important;
}

:deep(.ant-input),
:deep(.ant-input-affix-wrapper),
:deep(.ant-input-search .ant-input-group .ant-input-affix-wrapper:not(:last-child)),
:deep(.ant-input-search-button) {
  border-color: rgba(15, 23, 42, 0.18) !important;
  background: rgba(255, 255, 255, 0.95) !important;
}

:deep(.prompt-card .ant-input) {
  border: none !important;
  box-shadow: none !important;
  background: rgba(244, 249, 255, 0.75) !important;
  border-radius: 12px;
}

:deep(.ant-btn-primary) {
  background: linear-gradient(90deg, #1677ff, #0ea5e9) !important;
  border-color: transparent !important;
  color: #fff !important;
  font-weight: 700;
}

:deep(.ant-btn-primary:hover) {
  filter: brightness(1.05);
}

@media (max-width: 768px) {
  .screen-panel {
    min-height: auto;
    padding: 16px 12px;
  }

  .hero-grid {
    width: 100%;
  }

  .prompt-title h1 {
    font-size: 34px;
  }

  .prompt-title p {
    font-size: 14px;
  }

  .scroll-tip {
    margin-top: 4px;
  }

  .section-header {
    flex-direction: column;
    align-items: flex-start;
  }

  .section-header :deep(.ant-input-search) {
    max-width: 100%;
    width: 100%;
  }

  .quick-prompt-wrap {
    grid-template-columns: 1fr;
  }
}
</style>
