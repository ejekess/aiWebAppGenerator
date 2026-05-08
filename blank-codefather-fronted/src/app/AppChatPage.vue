<script setup lang="ts">
import { computed, h, nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import hljs from 'highlight.js'
import 'highlight.js/styles/github-dark.css'
import MarkdownIt from 'markdown-it'
import {
  adminDeleteApp,
  chatStream,
  deleteMyApp,
  deployApp,
  downloadAppCode,
  getMyAppById,
} from '@/api/appController'
import { listConversationTurnByPage } from '@/api/conversationTurnController'
import { getCodeGenTypeLabel } from '@/constants/appMeta'
import { message, Modal } from 'ant-design-vue'
import {
  UserOutlined,
  SendOutlined,
  RocketOutlined,
  DownloadOutlined,
  InfoCircleOutlined,
  CheckCircleFilled,
  DownOutlined,
  RightOutlined,
} from '@ant-design/icons-vue'
import aiAvatarPng from '@/assets/aiAvatar.png'
import { useLoginUserStore } from '@/stores/loginUser'
import { APP_PREVIEW_BASE_URL } from '@/config/runtimeEnv'
import AppDetailPopover from '@/components/app/AppDetailPopover.vue'
import { APP_CODE_GEN_TYPE } from '@/constants/appMeta'

type ChatRole = 'user' | 'assistant'
type PreviewInteractionMode = 'PREVIEW' | 'VISUAL_EDIT'

interface ChatMessage {
  id: string
  role: ChatRole
  mode: string
  blocks: API.ConversationBlock[]
  content: string
  createTime?: string
  thinkingContent: string
  thinkingExpanded: boolean
}

interface SelectedVisualElementInfo {
  elementTag: string
  elementText: string
  cssSelector: string
  domPath: string
  outerHtml: string
  containerSelector: string
  containerTextSummary: string
  pagePath: string
  sourceFilePath?: string
}

interface StreamFrame {
  type?: string
  turnId?: string
  role?: string
  mode?: string
  index?: number
  block?: API.ConversationBlock
  text?: string
  code?: string
  message?: string
}

const route = useRoute()
const router = useRouter()
const loginUserStore = useLoginUserStore()

const appId = computed(() => String(route.params.id || ''))
const appInfo = ref<API.AppVO>()
const loading = ref(false)
const streaming = ref(false)
const previewReady = ref(false)

const previewRefreshKey = ref(Date.now())
const inputMessage = ref('')
const previewFrameRef = ref<HTMLIFrameElement>()
const previewInteractionMode = ref<PreviewInteractionMode>('PREVIEW')
const previewBridgeReady = ref(false)
const selectedElement = ref<SelectedVisualElementInfo>()
const latestPreviewUrl = ref('')

const markdown = new MarkdownIt({
  html: false,
  breaks: true,
  linkify: true,
  highlight(code: string, language: string) {
    const normalizedLanguage = language?.trim()
    if (normalizedLanguage && hljs.getLanguage(normalizedLanguage)) {
      return `<pre class="hljs"><code>${hljs.highlight(code, { language: normalizedLanguage }).value}</code></pre>`
    }
    return `<pre class="hljs"><code>${hljs.highlightAuto(code).value}</code></pre>`
  },
})

const defaultLinkOpen =
  markdown.renderer.rules.link_open ||
  ((tokens: any[], idx: number, options: any, _env: any, self: any) =>
    self.renderToken(tokens, idx, options))

markdown.renderer.rules.link_open = (
  tokens: any[],
  idx: number,
  options: any,
  env: any,
  self: any,
) => {
  const token = tokens[idx]
  token.attrSet('target', '_blank')
  token.attrSet('rel', 'noopener noreferrer')
  return defaultLinkOpen(tokens, idx, options, env, self)
}

const messages = ref<ChatMessage[]>([])
const historyLoading = ref(false)
const hasMoreHistory = ref(false)
const historyTotal = ref(0)

const deploying = ref(false)
const deleting = ref(false)
const downloading = ref(false)

const messageListRef = ref<HTMLElement>()
const streamAbortControllerRef = ref<AbortController>()
const currentUserId = computed(() => String(loginUserStore.loginUser?.id ?? ''))
const appOwnerId = computed(() => String(appInfo.value?.userId ?? ''))
const canEditChat = computed(() => !!currentUserId.value && currentUserId.value === appOwnerId.value)
const isAdmin = computed(() => loginUserStore.loginUser?.userRole === 'admin')
const canManageApp = computed(() => canEditChat.value || isAdmin.value)

const previewUrl = computed(() => {
  if (!appInfo.value?.id || !appInfo.value.codeGenType) {
    return ''
  }

  const baseUrl = `${APP_PREVIEW_BASE_URL}/${appInfo.value.codeGenType}_${appInfo.value.id}/`
  if (appInfo.value.codeGenType === APP_CODE_GEN_TYPE.VUE_PROJECT) {
    return `${baseUrl}dist/index.html`
  }
  return baseUrl
})

const activePreviewUrl = computed(() => latestPreviewUrl.value || previewUrl.value)
const resolvedPreviewUrl = computed(() => {
  if (!activePreviewUrl.value) {
    return ''
  }
  try {
    return new URL(activePreviewUrl.value, window.location.origin).toString()
  } catch {
    return ''
  }
})
const previewFrameSrc = computed(() => {
  if (!resolvedPreviewUrl.value) {
    return ''
  }
  const url = new URL(resolvedPreviewUrl.value)
  url.searchParams.set('t', String(previewRefreshKey.value))
  return url.toString()
})
const previewOrigin = computed(() => {
  if (!resolvedPreviewUrl.value) {
    return ''
  }
  try {
    return new URL(resolvedPreviewUrl.value).origin
  } catch {
    return ''
  }
})
const appCodeGenTypeLabel = computed(() => getCodeGenTypeLabel(appInfo.value?.codeGenType))
const supportsVisualEdit = computed(
  () =>
    canEditChat.value &&
    [APP_CODE_GEN_TYPE.HTML, APP_CODE_GEN_TYPE.MULTI_FILE, APP_CODE_GEN_TYPE.VUE_PROJECT].includes(
      appInfo.value?.codeGenType as typeof APP_CODE_GEN_TYPE[keyof typeof APP_CODE_GEN_TYPE],
    ),
)
const isVisualEditMode = computed(() => previewInteractionMode.value === 'VISUAL_EDIT')
const selectedElementSummary = computed(() => {
  if (!selectedElement.value) {
    return ''
  }
  return `${selectedElement.value.elementTag || 'element'} · ${
    selectedElement.value.cssSelector || selectedElement.value.domPath || '未识别选择器'
  }`
})
const inputPlaceholder = computed(() => {
  if (isVisualEditMode.value) {
    if (!supportsVisualEdit.value) {
      return '当前应用类型暂不支持页面片段编辑'
    }
    if (!selectedElement.value) {
      return '请先在右侧预览中点击要修改的页面元素'
    }
    return '请描述你想如何修改这个页面区域，例如：把标题改成“我叫李鱼皮”'
  }
  return '请描述你想生成的网站，越详细效果越好哦。'
})
const inputTooltipTitle = computed(() => {
  if (!canEditChat.value) {
    return '无法在别人的作品下对话哦'
  }
  if (isVisualEditMode.value && !selectedElement.value) {
    return '请先在右侧预览中选择页面元素'
  }
  return ''
})

const openPreviewUrl = () => {
  if (resolvedPreviewUrl.value) {
    window.open(resolvedPreviewUrl.value, '_blank')
  }
}

const scrollToBottom = async () => {
  await nextTick()
  if (!messageListRef.value) {
    return
  }
  messageListRef.value.scrollTop = messageListRef.value.scrollHeight
}

const closeStream = () => {
  if (streamAbortControllerRef.value) {
    streamAbortControllerRef.value.abort()
    streamAbortControllerRef.value = undefined
  }
}

const markStreamFinished = () => {
  streaming.value = false
  closeStream()
  if (activePreviewUrl.value) {
    previewReady.value = true
    previewRefreshKey.value = Date.now()
  }
}

const fetchAppInfo = async () => {
  if (!appId.value) {
    return
  }
  loading.value = true
  try {
    const res = await getMyAppById({ id: appId.value })
    if (res.data.code === 0 && res.data.data) {
      appInfo.value = res.data.data
      latestPreviewUrl.value = ''
      return
    }
    message.error(res.data.message || '获取应用信息失败')
  } finally {
    loading.value = false
  }
}

const extractDownloadFileName = (response: Response) => {
  const disposition = response.headers.get('content-disposition') || ''
  const utf8Match = disposition.match(/filename\*=UTF-8''([^;]+)/i)
  if (utf8Match?.[1]) {
    return decodeURIComponent(utf8Match[1])
  }
  const plainMatch = disposition.match(/filename="([^"]+)"/i)
  if (plainMatch?.[1]) {
    return plainMatch[1]
  }
  return `app-${appId.value}-source.zip`
}

const downloadCurrentAppCode = async () => {
  if (!appId.value || downloading.value || !canEditChat.value) {
    if (!canEditChat.value) {
      message.warning('只能下载自己应用的源码')
    }
    return
  }

  downloading.value = true
  try {
    const response = await downloadAppCode(appId.value)
    if (!response.ok) {
      throw new Error(`下载失败: ${response.status}`)
    }

    const blob = await response.blob()
    const downloadFileName = extractDownloadFileName(response)
    const objectUrl = URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = objectUrl
    link.download = downloadFileName
    document.body.appendChild(link)
    link.click()
    link.remove()
    URL.revokeObjectURL(objectUrl)
    message.success('代码下载成功')
  } catch (error) {
    console.error('下载失败：', error)
    message.error('下载失败，请重试')
  } finally {
    downloading.value = false
  }
}

const syncMessageFields = (chatMessage: ChatMessage) => {
  chatMessage.content = renderVisibleContent(chatMessage)
  chatMessage.thinkingContent = renderThinkingContent(chatMessage.blocks)
}

const renderThinkingContent = (blocks: API.ConversationBlock[]) =>
  blocks
    .filter((block) => block.type === 'thinking')
    .map((block) => block.text || '')
    .join('')
    .trim()

const renderVisibleContent = (chatMessage: ChatMessage) => {
  const lines: string[] = []
  const hasContext = chatMessage.blocks.some((block) => block.type === 'context')
  if (chatMessage.role === 'user' && hasContext) {
    lines.push('[页面片段编辑]')
  }
  chatMessage.blocks.forEach((block) => {
    switch (block.type) {
      case 'text':
        if (block.text) {
          lines.push(block.text)
        }
        break
      case 'tool_call':
        lines.push(`[选择工具] ${block.name || 'tool'}`)
        break
      case 'tool_result':
        if (block.text) {
          lines.push(block.text)
        }
        break
      case 'context':
        if (chatMessage.role === 'user') {
          lines.push(...renderContextLines(block.data || {}))
        }
        break
      case 'result':
        lines.push(
          ['[系统结果]', `- 状态：${block.status || '-'}`, `- 摘要：${block.summary || ''}`].join('\n'),
        )
        break
      default:
        break
    }
  })
  return lines.filter(Boolean).join('\n').trim()
}

const renderContextLines = (data: Record<string, unknown>) => {
  const lines: string[] = []
  if (data.elementTag) {
    lines.push(`标签: ${String(data.elementTag)}`)
  }
  if (data.cssSelector || data.domPath) {
    lines.push(`选择器: ${String(data.cssSelector || data.domPath)}`)
  }
  if (data.containerTextSummary) {
    lines.push(`区块摘要: ${String(data.containerTextSummary)}`)
  }
  return lines
}

const createLocalMessage = (
  role: ChatRole,
  mode: string,
  blocks: API.ConversationBlock[],
  id = `local-${role}-${Date.now()}-${Math.random()}`,
): ChatMessage => {
  const chatMessage: ChatMessage = {
    id,
    role,
    mode,
    blocks: structuredClone(blocks),
    content: '',
    thinkingContent: '',
    thinkingExpanded: role === 'assistant',
  }
  syncMessageFields(chatMessage)
  return chatMessage
}

const normalizeHistoryMessage = (record: API.ConversationTurnVO): ChatMessage => {
  return createLocalMessage(
    record.role === 'user' ? 'user' : 'assistant',
    record.mode || 'chat',
    record.blocks || [],
    record.id || `history-${Date.now()}-${Math.random()}`,
  )
}

const fetchConversationTurns = async () => {
  if (!appId.value) {
    return
  }
  historyLoading.value = true
  try {
    const firstMsgTimestamp =
      messages.value.length > 0 && messages.value[0] && messages.value[0].createTime
        ? messages.value[0].createTime
        : undefined

    const res = await listConversationTurnByPage({
      appId: appId.value,
      pageSize: 10,
      lastCreateTime: firstMsgTimestamp,
    })

    if (res.data.code === 0 && res.data.data) {
      const records = res.data.data.records ?? []
      hasMoreHistory.value = records.length >= 10
      historyTotal.value += records.length

      const loadedMessages = records
        .map((record) => {
          const chatMessage = normalizeHistoryMessage(record)
          chatMessage.createTime = record.createdAt
          chatMessage.thinkingExpanded = false
          return chatMessage
        })
        .reverse()

      if (messages.value.length === 0) {
        messages.value = loadedMessages
        await scrollToBottom()
        if (historyTotal.value >= 2 && activePreviewUrl.value) {
          previewReady.value = true
          previewRefreshKey.value = Date.now()
        }
      } else {
        const oldScrollHeight = messageListRef.value?.scrollHeight || 0
        messages.value = [...loadedMessages, ...messages.value]
        await nextTick()
        if (messageListRef.value) {
          messageListRef.value.scrollTop = messageListRef.value.scrollHeight - oldScrollHeight
        }
      }
    } else {
      message.error(res.data.message || '获取对话历史失败')
    }
  } finally {
    historyLoading.value = false
  }
}

const buildRequestBlocks = (content: string, elementInfo?: SelectedVisualElementInfo): API.ConversationBlock[] => {
  const blocks: API.ConversationBlock[] = [{ type: 'text', text: content }]
  if (isVisualEditMode.value && elementInfo) {
    blocks.push({
      type: 'context',
      kind: 'visual_edit_selection',
      data: {
        elementTag: elementInfo.elementTag,
        elementText: elementInfo.elementText,
        cssSelector: elementInfo.cssSelector,
        domPath: elementInfo.domPath,
        outerHtml: elementInfo.outerHtml,
        containerSelector: elementInfo.containerSelector,
        containerTextSummary: elementInfo.containerTextSummary,
        pagePath: elementInfo.pagePath,
        sourceFilePath: elementInfo.sourceFilePath,
      },
    })
  }
  return blocks
}

const handleResultBlock = async (block: API.ConversationBlock) => {
  const status = String(block.status || '')
  const summary = String(block.summary || '')

  if (status === 'success') {
    previewReady.value = true
    previewRefreshKey.value = Date.now()
    previewBridgeReady.value = false
    if (summary) {
      message.success(summary)
    }
  } else if (status === 'rolled_back' || status === 'rollback_failed' || status === 'failed') {
    previewReady.value = true
    previewRefreshKey.value = Date.now()
    if (summary) {
      message.error(summary)
    }
  }

  await scrollToBottom()
}

const ensureAssistantBlock = (assistantMessage: ChatMessage, index: number, block?: API.ConversationBlock) => {
  while (assistantMessage.blocks.length <= index) {
    assistantMessage.blocks.push({ type: 'text', text: '' })
  }
  if (block) {
    assistantMessage.blocks[index] = structuredClone(block)
  }
}

const handleStreamFrame = async (frame: StreamFrame, assistantMessage: ChatMessage) => {
  switch (frame.type) {
    case 'start':
      assistantMessage.id = frame.turnId || assistantMessage.id
      assistantMessage.mode = frame.mode || assistantMessage.mode
      return
    case 'block':
      if (typeof frame.index !== 'number' || !frame.block) {
        return
      }
      ensureAssistantBlock(assistantMessage, frame.index, frame.block)
      syncMessageFields(assistantMessage)
      if (frame.block.type === 'thinking') {
        assistantMessage.thinkingExpanded = true
      }
      if (frame.block.type === 'result') {
        await handleResultBlock(frame.block)
      }
      await scrollToBottom()
      return
    case 'delta':
      if (typeof frame.index !== 'number') {
        return
      }
      ensureAssistantBlock(assistantMessage, frame.index)
      const block = assistantMessage.blocks[frame.index]
      block.text = `${block.text || ''}${frame.text || ''}`
      if (block.type === 'thinking') {
        assistantMessage.thinkingExpanded = true
      }
      syncMessageFields(assistantMessage)
      await scrollToBottom()
      return
    case 'error':
      if (!assistantMessage.content && frame.message) {
        assistantMessage.blocks.push({ type: 'text', text: frame.message })
        syncMessageFields(assistantMessage)
      }
      assistantMessage.thinkingExpanded = false
      if (frame.message) {
        message.error(frame.message)
      }
      markStreamFinished()
      return
    case 'done':
      assistantMessage.thinkingExpanded = false
      markStreamFinished()
      return
    default:
      return
  }
}

const consumeNdjsonStream = async (response: Response, assistantMessage: ChatMessage) => {
  const reader = response.body?.getReader()
  if (!reader) {
    throw new Error('当前浏览器不支持流式读取')
  }
  const decoder = new TextDecoder()
  let buffer = ''
  while (true) {
    const { value, done } = await reader.read()
    if (done) {
      break
    }
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() || ''
    for (const line of lines) {
      const trimmed = line.trim()
      if (!trimmed) {
        continue
      }
      await handleStreamFrame(JSON.parse(trimmed) as StreamFrame, assistantMessage)
    }
  }
  const tail = buffer.trim()
  if (tail) {
    await handleStreamFrame(JSON.parse(tail) as StreamFrame, assistantMessage)
  }
  if (streaming.value) {
    assistantMessage.thinkingExpanded = false
    markStreamFinished()
  }
}

const sendMessage = async (messageText?: string) => {
  const content = (messageText ?? inputMessage.value).trim()
  if (!content || !appId.value || streaming.value || !canEditChat.value) {
    if (!canEditChat.value) {
      message.warning('无法在别人的作品下对话哦')
    }
    return
  }

  const elementInfo = selectedElement.value ? { ...selectedElement.value } : undefined
  if (isVisualEditMode.value) {
    if (!supportsVisualEdit.value) {
      message.warning('当前应用类型暂不支持页面片段编辑')
      return
    }
    if (!elementInfo) {
      message.warning('请先在右侧预览中点击要修改的页面元素')
      return
    }
  }

  inputMessage.value = ''
  if (!isVisualEditMode.value) {
    previewReady.value = false
  }
  streaming.value = true
  closeStream()

  const requestBlocks = buildRequestBlocks(content, elementInfo)
  messages.value.push(createLocalMessage('user', isVisualEditMode.value ? 'visual_edit' : 'chat', requestBlocks))

  const assistantMessage = createLocalMessage(
    'assistant',
    isVisualEditMode.value ? 'visual_edit' : 'chat',
    [],
  )
  messages.value.push(assistantMessage)
  await scrollToBottom()

  const abortController = new AbortController()
  streamAbortControllerRef.value = abortController

  try {
    const response = await chatStream({
      appId: appId.value,
      mode: isVisualEditMode.value ? 'visual_edit' : 'chat',
      blocks: requestBlocks,
    })
    if (!response.ok) {
      throw new Error(`请求失败: ${response.status}`)
    }
    await consumeNdjsonStream(response, assistantMessage)
  } catch (error) {
    if ((error as Error).name === 'AbortError') {
      return
    }
    if (!assistantMessage.content) {
      assistantMessage.blocks.push({
        type: 'text',
        text: isVisualEditMode.value ? '页面片段修改中断，请重试。' : '生成中断，请重试。',
      })
      syncMessageFields(assistantMessage)
    }
    assistantMessage.thinkingExpanded = false
    markStreamFinished()
  }
}

const deployCurrentApp = async () => {
  if (!appId.value || deploying.value) {
    return
  }
  deploying.value = true
  try {
    const res = await deployApp({ appId: appId.value })
    if (res.data.code !== 0 || !res.data.data) {
      message.error(res.data.message || '部署失败')
      return
    }
    const deployUrl = res.data.data
    Modal.confirm({
      title: '网站部署成功！',
      icon: h(CheckCircleFilled, { style: 'color: #52c41a; font-size: 22px;' }),
      content: deployUrl,
      okText: '复制链接',
      cancelText: '一键直达',
      centered: true,
      onOk: async () => {
        await navigator.clipboard.writeText(deployUrl)
        message.success('链接已复制')
      },
      onCancel: () => {
        window.open(deployUrl, '_blank')
      },
    })
    await fetchAppInfo()
  } finally {
    deploying.value = false
  }
}

const gotoEditPage = () => {
  if (!appInfo.value?.id) {
    return
  }
  const snapshot = encodeURIComponent(
    JSON.stringify({
      id: appInfo.value.id,
      appName: appInfo.value.appName,
      cover: appInfo.value.cover,
      priority: appInfo.value.priority,
      initPrompt: appInfo.value.initPrompt,
      userId: appInfo.value.userId,
      createTime: appInfo.value.createTime,
    }),
  )
  router.push({
    path: `/app/edit/${appInfo.value.id}`,
    query: {
      from: 'chat',
      snapshot,
    },
  })
}

const deleteCurrentApp = () => {
  if (!appInfo.value?.id || deleting.value || !canManageApp.value) {
    return
  }
  Modal.confirm({
    title: '确认删除该应用？',
    content: '删除后不可恢复',
    okText: '确认删除',
    okType: 'danger',
    cancelText: '取消',
    async onOk() {
      deleting.value = true
      try {
        const req = isAdmin.value
          ? adminDeleteApp({ id: appInfo.value?.id })
          : deleteMyApp({ id: appInfo.value?.id })
        const res = await req
        if (res.data.code === 0) {
          message.success('删除成功')
          router.push('/')
          return
        }
        message.error(res.data.message || '删除失败')
      } finally {
        deleting.value = false
      }
    },
  })
}

const toggleThinking = (item: ChatMessage) => {
  item.thinkingExpanded = !item.thinkingExpanded
}

const hasThinking = (item: ChatMessage) =>
  item.role === 'assistant' && !!item.thinkingContent?.trim()

const renderMarkdown = (content: string) => markdown.render(content || '')

const handlePreviewWindowMessage = (event: MessageEvent) => {
  if (!previewOrigin.value || event.origin !== previewOrigin.value) {
    return
  }

  const payload = event.data as
    | { type?: string; enabled?: boolean }
    | { type?: string; payload?: SelectedVisualElementInfo }

  if (payload?.type === 'BC_VISUAL_EDIT_BRIDGE_READY') {
    previewBridgeReady.value = true
    return
  }

  if (payload?.type === 'BC_VISUAL_ELEMENT_SELECTED' && 'payload' in payload && payload.payload) {
    selectedElement.value = {
      elementTag: payload.payload.elementTag,
      elementText: payload.payload.elementText,
      cssSelector: payload.payload.cssSelector,
      domPath: payload.payload.domPath,
      outerHtml: payload.payload.outerHtml,
      containerSelector: payload.payload.containerSelector,
      containerTextSummary: payload.payload.containerTextSummary,
      pagePath: payload.payload.pagePath,
      sourceFilePath: payload.payload.sourceFilePath,
    }
  }
}

const syncPreviewEditorMode = () => {
  const frameWindow = previewFrameRef.value?.contentWindow
  if (!frameWindow || !previewOrigin.value) {
    return
  }
  frameWindow.postMessage(
    {
      type: 'BC_VISUAL_EDIT_MODE',
      enabled: isVisualEditMode.value && supportsVisualEdit.value,
    },
    previewOrigin.value,
  )
}

const handlePreviewFrameLoad = () => {
  previewBridgeReady.value = false
  nextTick(() => {
    syncPreviewEditorMode()
  })
}

const switchPreviewInteractionMode = (nextMode: PreviewInteractionMode) => {
  if (nextMode === 'VISUAL_EDIT' && !supportsVisualEdit.value) {
    message.warning('当前应用类型暂不支持页面片段编辑')
    previewInteractionMode.value = 'PREVIEW'
    return
  }
  previewInteractionMode.value = nextMode
}

const handleKeydown = (e: KeyboardEvent) => {
  if (!canEditChat.value) {
    return
  }
  if (e.key === 'Enter' && !e.shiftKey) {
    e.preventDefault()
    sendMessage()
  }
}

watch(
  () => previewInteractionMode.value,
  () => {
    if (!isVisualEditMode.value) {
      selectedElement.value = undefined
    }
    nextTick(() => {
      syncPreviewEditorMode()
    })
  },
)

watch(
  () => activePreviewUrl.value,
  () => {
    previewBridgeReady.value = false
    nextTick(() => {
      syncPreviewEditorMode()
    })
  },
)

onMounted(async () => {
  window.addEventListener('message', handlePreviewWindowMessage)
  await fetchAppInfo()
  await fetchConversationTurns()
  const initPrompt = String(route.query.initPrompt || '').trim()
  if (initPrompt && canEditChat.value && historyTotal.value === 0) {
    await sendMessage(initPrompt)
  }
})

onBeforeUnmount(() => {
  closeStream()
  window.removeEventListener('message', handlePreviewWindowMessage)
})
</script>

<template>
  <div class="chat-page">
    <a-spin :spinning="loading">
      <div class="chat-header">
        <div class="header-title">
          <h2>{{ appInfo?.appName || `应用 #${appId}` }}</h2>
          <a-tag v-if="appInfo?.codeGenType" color="blue" class="code-gen-type-tag">
            {{ appCodeGenTypeLabel }}
          </a-tag>
        </div>
        <div class="header-actions">
          <a-popover trigger="click" placement="bottomRight">
            <template #content>
              <AppDetailPopover
                :app="appInfo"
                :can-manage="canManageApp"
                :deleting="deleting"
                @edit="gotoEditPage"
                @delete="deleteCurrentApp"
              />
            </template>
            <a-button :icon="h(InfoCircleOutlined)">应用详情</a-button>
          </a-popover>

          <a-button
            :icon="h(DownloadOutlined)"
            @click="downloadCurrentAppCode"
            :loading="downloading"
            :disabled="!canEditChat"
          >
            下载代码
          </a-button>

          <a-button
            type="primary"
            :icon="h(RocketOutlined)"
            @click="deployCurrentApp"
            :disabled="!canEditChat"
          >
            部署
          </a-button>
        </div>
      </div>

      <div class="chat-content">
        <div class="chat-left">
          <div ref="messageListRef" class="message-list">
            <div v-if="hasMoreHistory" class="history-more-row">
              <a-button
                type="link"
                size="small"
                :loading="historyLoading"
                @click="fetchConversationTurns"
              >
                加载更多
              </a-button>
            </div>
            <div
              v-for="(item, index) in messages"
              :key="item.id || `${item.role}-${index}`"
              class="message-row"
              :class="item.role"
            >
              <div class="avatar">
                <img
                  v-if="item.role === 'assistant'"
                  :src="aiAvatarPng"
                  alt="assistant"
                  class="assistant-avatar-img"
                />
                <UserOutlined v-else />
              </div>
              <div class="bubble" :class="{ 'assistant-bubble': item.role === 'assistant' }">
                <div v-if="hasThinking(item)" class="thinking-card">
                  <button class="thinking-toggle" type="button" @click="toggleThinking(item)">
                    <span class="thinking-toggle-icon">
                      <DownOutlined v-if="item.thinkingExpanded" />
                      <RightOutlined v-else />
                    </span>
                    <span class="thinking-toggle-text">
                      {{ item.thinkingExpanded ? '已完成思考' : '展开思考过程' }}
                    </span>
                  </button>
                  <div v-if="item.thinkingExpanded" class="thinking-panel">
                    <div class="thinking-status">已完成</div>
                    <div class="thinking-content">{{ item.thinkingContent }}</div>
                  </div>
                </div>
                <div
                  v-if="item.role === 'assistant' && item.content"
                  class="bubble-content markdown-body"
                  v-html="renderMarkdown(item.content)"
                />
                <div v-else class="bubble-content">
                  {{ item.content || (streaming && item.role === 'assistant' ? '正在生成中...' : '') }}
                </div>
              </div>
            </div>
          </div>
          <a-tooltip :title="inputTooltipTitle">
            <div class="input-box" :class="{ disabled: !canEditChat }">
              <div
                v-if="isVisualEditMode"
                class="selected-component-bar"
                :class="{ empty: !selectedElement }"
              >
                <template v-if="selectedElement">
                  当前修改区域：
                  <span class="selected-component-name">{{ selectedElement.elementTag || 'element' }}</span>
                  <span class="selected-component-path">
                    {{ selectedElement.cssSelector || selectedElement.domPath }}
                  </span>
                </template>
                <template v-else>请先在右侧预览中点击要修改的页面元素</template>
              </div>
              <a-textarea
                v-model:value="inputMessage"
                :auto-size="{ minRows: 3, maxRows: 6 }"
                :placeholder="inputPlaceholder"
                :disabled="!canEditChat"
                @pressEnter.prevent="sendMessage()"
                @keydown="handleKeydown"
              />
              <div class="send-row">
                <a-button
                  type="primary"
                  shape="circle"
                  :icon="h(SendOutlined)"
                  :loading="streaming"
                  :disabled="!canEditChat || (isVisualEditMode && !selectedElement)"
                  @click="sendMessage()"
                />
              </div>
            </div>
          </a-tooltip>
        </div>

        <div class="chat-right">
          <div class="preview-header">
            <div class="preview-title-group">
              <span>网页预览</span>
              <a-tag v-if="isVisualEditMode" color="processing">页面片段编辑模式</a-tag>
            </div>
            <div class="preview-header-actions">
              <a-radio-group
                :value="previewInteractionMode"
                size="small"
                @update:value="switchPreviewInteractionMode"
              >
                <a-radio-button value="PREVIEW">预览</a-radio-button>
                <a-radio-button value="VISUAL_EDIT" :disabled="!supportsVisualEdit">
                  编辑
                </a-radio-button>
              </a-radio-group>
              <a-button
                type="link"
                size="small"
                @click="openPreviewUrl"
                :disabled="!resolvedPreviewUrl || !previewReady"
              >
                在新窗口打开
              </a-button>
            </div>
          </div>

          <div v-if="isVisualEditMode" class="component-edit-tip">
            <div class="component-edit-main">
              <template v-if="supportsVisualEdit">
                <span v-if="selectedElementSummary">{{ selectedElementSummary }}</span>
                <span v-else>请在预览区域中点击要修改的页面元素</span>
              </template>
              <template v-else>当前应用类型暂不支持页面片段编辑</template>
            </div>
            <div v-if="!previewBridgeReady" class="component-edit-sub">
              <template v-if="supportsVisualEdit">等待预览桥接就绪...</template>
              <template v-else>请先生成支持预览的应用后再使用此能力</template>
            </div>
            <div v-if="selectedElement" class="selected-element-card">
              <div class="selected-element-row">
                <span class="selected-element-label">标签</span>
                <span>{{ selectedElement.elementTag || '-' }}</span>
              </div>
              <div class="selected-element-row">
                <span class="selected-element-label">文本</span>
                <span>{{ selectedElement.elementText || '-' }}</span>
              </div>
              <div class="selected-element-row">
                <span class="selected-element-label">选择器</span>
                <span>{{ selectedElement.cssSelector || selectedElement.domPath || '-' }}</span>
              </div>
              <div class="selected-element-row">
                <span class="selected-element-label">区块摘要</span>
                <span>{{ selectedElement.containerTextSummary || '-' }}</span>
              </div>
            </div>
          </div>

          <a-empty v-if="!previewReady" description="等待生成完成后展示网页效果" />
          <iframe
            v-else
            ref="previewFrameRef"
            :key="previewRefreshKey"
            :src="previewFrameSrc"
            title="preview"
            class="preview-frame"
            @load="handlePreviewFrameLoad"
          />
        </div>
      </div>
    </a-spin>
  </div>
</template>

<style scoped>
.chat-page {
  background: #fff;
  border-radius: 12px;
  padding: 10px;
}

.chat-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
  gap: 12px;
}

.header-title {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.header-actions {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.chat-header h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.code-gen-type-tag {
  margin-inline-end: 0;
}

.chat-content {
  height: calc(100dvh - 190px);
  min-height: 620px;
  display: grid;
  grid-template-columns: 2fr 3fr;
  gap: 8px;
}

.chat-left {
  border: 1px solid #f0f0f0;
  border-radius: 10px;
  padding: 8px;
  display: flex;
  flex-direction: column;
  min-height: 0;
  overflow: hidden;
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding-right: 6px;
}

.history-more-row {
  display: flex;
  justify-content: center;
  margin-bottom: 12px;
}

.message-row {
  display: flex;
  margin-bottom: 8px;
  gap: 10px;
}

.message-row.user {
  justify-content: flex-end;
}

.message-row.user .avatar {
  order: 2;
  background: #3b82f6;
}

.message-row.user .bubble {
  order: 1;
  background: #eff6ff;
}

.avatar {
  width: 60px;
  height: 60px;
  border-radius: 50%;
  background: #111827;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.assistant-avatar-img {
  width: 100%;
  height: 100%;
  border-radius: 50%;
  object-fit: cover;
}

.avatar :deep(svg) {
  font-size: 20px;
}

.bubble {
  max-width: calc(100% - 48px);
  background: #f7f7f8;
  border-radius: 8px;
  padding: 12px 14px;
  font-size: 15px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
}

.assistant-bubble {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.bubble-content {
  white-space: pre-wrap;
  word-break: break-word;
}

.markdown-body {
  white-space: normal;
}

.bubble-content :deep(p) {
  margin: 0 0 12px;
}

.bubble-content :deep(p:last-child) {
  margin-bottom: 0;
}

.bubble-content :deep(h1),
.bubble-content :deep(h2),
.bubble-content :deep(h3),
.bubble-content :deep(h4) {
  margin: 0 0 14px;
  color: #111827;
  line-height: 1.35;
}

.bubble-content :deep(h1) {
  font-size: 24px;
}

.bubble-content :deep(h2) {
  font-size: 20px;
}

.bubble-content :deep(h3) {
  font-size: 17px;
}

.bubble-content :deep(ul),
.bubble-content :deep(ol) {
  margin: 0 0 12px;
  padding-left: 22px;
}

.bubble-content :deep(li) {
  margin-bottom: 6px;
}

.bubble-content :deep(a) {
  color: #2563eb;
  text-decoration: none;
}

.bubble-content :deep(a:hover) {
  text-decoration: underline;
}

.bubble-content :deep(code) {
  padding: 2px 6px;
  border-radius: 6px;
  background: #e9eef8;
  color: #1e3a5f;
  font-size: 0.92em;
  font-family: 'SFMono-Regular', Consolas, 'Liberation Mono', Menlo, monospace;
}

.bubble-content :deep(pre) {
  margin: 0 0 14px;
  padding: 14px 16px;
  border-radius: 12px;
  background: #f8fafc;
  color: #e2e8f0;
  overflow-x: auto;
  box-shadow: inset 0 0 0 1px rgba(148, 163, 184, 0.15);
}

.bubble-content :deep(pre.hljs) {
  padding: 14px 16px;
  border-radius: 12px;
  background: #f8fafc;
}

.bubble-content :deep(pre code) {
  padding: 0;
  background: transparent;
  color: inherit;
  font-size: 13px;
  line-height: 1.7;
}

.bubble-content :deep(pre.hljs code) {
  display: block;
  overflow-x: auto;
}

.bubble-content :deep(blockquote) {
  margin: 0 0 14px;
  padding: 4px 0 4px 14px;
  border-left: 3px solid #c7d4e7;
  color: #5a677a;
}

.bubble-content :deep(hr) {
  margin: 16px 0;
  border: none;
  border-top: 1px solid #dde5f0;
}

.thinking-card {
  border-radius: 12px;
  background: linear-gradient(180deg, #f4f6fb 0%, #eef2f7 100%);
  border: 1px solid #dde5f0;
  overflow: hidden;
}

.thinking-toggle {
  width: 100%;
  border: none;
  background: transparent;
  padding: 12px 14px;
  display: flex;
  align-items: center;
  gap: 8px;
  color: #516074;
  font-size: 14px;
  cursor: pointer;
  text-align: left;
}

.thinking-toggle:hover {
  background: rgba(255, 255, 255, 0.48);
}

.thinking-toggle-icon {
  display: inline-flex;
  align-items: center;
  color: #7b8aa1;
}

.thinking-toggle-text {
  font-weight: 600;
  letter-spacing: 0.01em;
}

.thinking-panel {
  padding: 0 14px 14px;
}

.thinking-status {
  display: inline-flex;
  align-items: center;
  padding: 4px 10px;
  margin-bottom: 10px;
  border-radius: 999px;
  background: #ffffff;
  color: #4b5a6f;
  font-size: 12px;
  font-weight: 600;
}

.thinking-content {
  margin-left: 8px;
  padding-left: 14px;
  border-left: 1px solid #cfd8e3;
  color: #5a677a;
  font-size: 14px;
  line-height: 1.75;
  white-space: pre-wrap;
  word-break: break-word;
}

.input-box {
  margin-top: 8px;
  border: 1px solid #f0f0f0;
  border-radius: 8px;
  padding: 8px;
}

.input-box.disabled {
  cursor: not-allowed;
  background: #fafafa;
}

.selected-component-bar {
  margin-bottom: 8px;
  padding: 8px 10px;
  border-radius: 8px;
  background: #f5f8ff;
  color: #1e3a5f;
  font-size: 13px;
  line-height: 1.5;
}

.selected-component-bar.empty {
  background: #fff7e6;
  color: #ad6800;
}

.selected-component-name {
  font-weight: 600;
}

.selected-component-path {
  margin-left: 8px;
  color: #5b6b82;
}

.send-row {
  margin-top: 8px;
  display: flex;
  justify-content: flex-end;
}

.chat-right {
  border: 1px solid #f0f0f0;
  border-radius: 10px;
  padding: 8px;
  background: #fafafa;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  align-items: stretch;
  justify-content: center;
}

.preview-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 4px 8px;
  margin-bottom: 8px;
  font-weight: 500;
  color: #1f2937;
  background: #fff;
  border-radius: 6px;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.02);
  gap: 12px;
}

.preview-title-group {
  display: flex;
  align-items: center;
  gap: 8px;
}

.preview-header-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.component-edit-tip {
  margin-bottom: 8px;
  padding: 10px 12px;
  border-radius: 8px;
  background: #eef6ff;
  border: 1px solid #dbeafe;
}

.component-edit-main {
  font-weight: 600;
  color: #1d4ed8;
}

.component-edit-sub {
  margin-top: 4px;
  color: #516074;
  font-size: 13px;
  line-height: 1.5;
}

.selected-element-card {
  margin-top: 10px;
  padding: 10px;
  border-radius: 8px;
  background: #ffffff;
  border: 1px solid #dbeafe;
}

.selected-element-row {
  display: grid;
  grid-template-columns: 72px 1fr;
  gap: 8px;
  margin-bottom: 6px;
  font-size: 13px;
  color: #334155;
}

.selected-element-row:last-child {
  margin-bottom: 0;
}

.selected-element-label {
  color: #64748b;
}

.preview-frame {
  width: 100%;
  flex: 1;
  min-height: 0;
  border: none;
  background: #fff;
  border-radius: 8px;
}

@media (max-width: 1024px) {
  .chat-header {
    align-items: flex-start;
    flex-direction: column;
  }

  .header-title {
    flex-wrap: wrap;
  }

  .header-actions {
    width: 100%;
  }

  .chat-content {
    height: auto;
    min-height: 0;
    grid-template-columns: 1fr;
  }

  .chat-right {
    min-height: 60vh;
  }

  .preview-header {
    flex-direction: column;
    align-items: flex-start;
  }

  .preview-header-actions {
    width: 100%;
    justify-content: space-between;
  }

  .selected-element-row {
    grid-template-columns: 1fr;
    gap: 4px;
  }
}
</style>
