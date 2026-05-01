import defaultAppCoverPng from '@/assets/defaultAppCover.png'

export const APP_CODE_GEN_TYPE = {
  HTML: 'html',
  MULTI_FILE: 'multi-file',
  VUE_PROJECT: 'vue_project',
} as const

export const APP_DEFAULT_COVER = defaultAppCoverPng

export const APP_PRIORITY = {
  NORMAL: 0,
  FEATURED: 99,
} as const

export const APP_CODE_GEN_TYPE_OPTIONS = [
  { label: 'HTML', value: APP_CODE_GEN_TYPE.HTML },
  { label: 'Multi File', value: APP_CODE_GEN_TYPE.MULTI_FILE },
  { label: 'Vue Project', value: APP_CODE_GEN_TYPE.VUE_PROJECT },
]

export const APP_PRIORITY_OPTIONS = [
  { label: '普通应用', value: APP_PRIORITY.NORMAL },
  { label: '精品应用', value: APP_PRIORITY.FEATURED },
]

export const getCodeGenTypeLabel = (value?: string) => {
  if (value === APP_CODE_GEN_TYPE.HTML) {
    return 'HTML'
  }
  if (value === APP_CODE_GEN_TYPE.MULTI_FILE) {
    return 'Multi File'
  }
  if (value === APP_CODE_GEN_TYPE.VUE_PROJECT) {
    return 'Vue'
  }
  return value || '-'
}

export const getPriorityLabel = (value?: number) => {
  if (value === APP_PRIORITY.FEATURED) {
    return '精品应用'
  }
  if (value === APP_PRIORITY.NORMAL) {
    return '普通应用'
  }
  return '-'
}
