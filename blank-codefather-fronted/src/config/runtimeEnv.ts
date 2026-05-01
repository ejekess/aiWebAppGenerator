const env = import.meta.env

export const API_BASE_URL = env.VITE_API_BASE_URL || 'http://localhost:8123/api'
export const APP_PREVIEW_BASE_URL = env.VITE_APP_PREVIEW_BASE_URL || 'http://localhost:8123/api/static'
export const APP_DEPLOY_BASE_URL = env.VITE_APP_DEPLOY_BASE_URL || 'http://localhost'
