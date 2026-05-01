<script setup lang="ts">
import { useRouter, useRoute } from 'vue-router'
import {
  computed,
  onMounted,
  onBeforeUnmount,
  ref,
  nextTick,
  type ComponentPublicInstance,
} from 'vue'
import { useLoginUserStore } from '@/stores/loginUser'
import { LogoutOutlined } from '@ant-design/icons-vue'
import { userLogout } from '@/api/userController'
import { message } from 'ant-design-vue'
import { routes } from '@/router'
import checkAccess from '@/access/checkAccess'
import { USER_DEFAULT_AVATAR } from '@/constants/userMeta'

const router = useRouter()
const route = useRoute()
const loginUserStore = useLoginUserStore()

// ── 路由菜单 ──────────────────────────────────────────────────────
const menuItems = computed(() => {
  return routes
    .filter((item) => {
      // 过滤掉需要隐藏的页面
      if (item.meta?.hideInMenu) {
        return false
      }
      // 根据权限隐藏菜单
      const needAccess = item.meta?.access as string | undefined
      if (needAccess && !checkAccess(loginUserStore.loginUser, needAccess)) {
        return false
      }
      return true
    })
    .map((item) => {
      return {
        key: item.path,
        label: item.name,
      }
    })
})

// Auth handles
const handleLogout = async () => {
  try {
    const res = await userLogout()
    if (res.data.code === 0) {
      loginUserStore.setLoginUser({ userName: '未登录' })
      message.success('已退出登录')
      await router.push('/user/login')
    } else {
      message.error(res.data.message || '注销失败')
    }
  } catch (error) {
    message.error('操作失败')
  }
}

const selectedKeys = computed(() => [route.path])
const handleMenuClick = ({ key }: { key: string }) => {
  router.push(key)
}

// ── 粒子特效 ──────────────────────────────────────────────────────
const canvasRef = ref<HTMLCanvasElement | null>(null)
const headerRef = ref<ComponentPublicInstance | null>(null)

// 蓝调为主，辅以青/紫
const PALETTE = [
  '#4f9cff', // 主蓝
  '#82bfff', // 浅蓝
  '#1a6bff', // 深蓝
  '#00d4ff', // 青蓝
  '#7b6fff', // 蓝紫
  '#3ddcff', // 水蓝
  '#a78bfa', // 紫（点缀）
]
const COUNT = 65

interface Particle {
  // 轨道基点（随机分布在 header 内）
  bx: number
  by: number
  // 当前位置
  x: number
  y: number
  // 速度（用于鼠标旋转过渡）
  vx: number
  vy: number
  // 自转轨道参数
  angle: number
  speed: number // 自转角速度
  r: number // 轨道半径
  // 外观
  size: number
  color: string
  opacity: number
}

let ps: Particle[] = []
const mouse = { x: -1, y: -1, inside: false }
let raf = 0
let ctx: CanvasRenderingContext2D | null = null
let W = 0
let H = 0
let ro: ResizeObserver

// 建粒子
function build() {
  ps = Array.from({ length: COUNT }, () => {
    const bx = Math.random() * W
    const by = Math.random() * H
    return {
      bx,
      by,
      x: bx,
      y: by,
      vx: 0,
      vy: 0,
      angle: Math.random() * Math.PI * 2,
      speed: (Math.random() * 0.012 + 0.004) * (Math.random() < 0.5 ? 1 : -1),
      r: Math.random() * 22 + 6,
      size: Math.random() * 2.8 + 1.2,
      color: PALETTE[Math.floor(Math.random() * PALETTE.length)],
      opacity: Math.random() * 0.45 + 0.45,
    }
  })
}

// 调整画布尺寸
function resize() {
  const el = (headerRef.value?.$el ?? headerRef.value) as HTMLElement | undefined
  const cv = canvasRef.value
  if (!el || !cv) return
  W = el.offsetWidth
  H = el.offsetHeight
  cv.width = W
  cv.height = H
  build()
}

// 动画帧
function tick() {
  raf = requestAnimationFrame(tick)
  if (!ctx || W === 0) return
  ctx.clearRect(0, 0, W, H)

  const { x: mx, y: my, inside } = mouse

  for (const p of ps) {
    if (inside && mx >= 0) {
      const dx = mx - p.x
      const dy = my - p.y
      const dist = Math.hypot(dx, dy)

      if (dist < 160) {
        // 以鼠标为圆心旋转
        p.angle += p.speed * 4
        const targetR = 40 + (dist / 160) * 60
        const tx = mx + Math.cos(p.angle) * targetR
        const ty = my + Math.sin(p.angle) * targetR
        p.vx += (tx - p.x) * 0.06
        p.vy += (ty - p.y) * 0.06
      } else {
        // 远处：维持自转并整体轻微漂向鼠标
        p.angle += p.speed
        const orbX = p.bx + Math.cos(p.angle) * p.r
        const orbY = p.by + Math.sin(p.angle) * p.r
        p.vx += (orbX - p.x) * 0.04 + dx * 0.0008
        p.vy += (orbY - p.y) * 0.04 + dy * 0.0008
      }
    } else {
      // 🌀 默认自转轨道运动
      p.angle += p.speed
      const tx = p.bx + Math.cos(p.angle) * p.r
      const ty = p.by + Math.sin(p.angle) * p.r
      p.vx += (tx - p.x) * 0.06
      p.vy += (ty - p.y) * 0.06
    }

    p.vx *= 0.82
    p.vy *= 0.82
    p.x += p.vx
    p.y += p.vy

    // 画光晕粒子
    ctx.save()
    ctx.globalAlpha = p.opacity
    ctx.shadowColor = p.color
    ctx.shadowBlur = 10
    ctx.fillStyle = p.color
    ctx.beginPath()
    ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2)
    ctx.fill()
    ctx.restore()
  }

  // 粒子间连线（近邻）
  for (let i = 0; i < ps.length; i++) {
    for (let j = i + 1; j < ps.length; j++) {
      const d = Math.hypot(ps[i].x - ps[j].x, ps[i].y - ps[j].y)
      if (d < 70) {
        ctx.save()
        ctx.globalAlpha = (1 - d / 70) * 0.18
        ctx.strokeStyle = '#4f9cff'
        ctx.lineWidth = 0.7
        ctx.beginPath()
        ctx.moveTo(ps[i].x, ps[i].y)
        ctx.lineTo(ps[j].x, ps[j].y)
        ctx.stroke()
        ctx.restore()
      }
    }
  }
}

function onMouseMove(e: MouseEvent) {
  const cv = canvasRef.value
  if (!cv) return
  const rect = cv.getBoundingClientRect()
  mouse.x = e.clientX - rect.left
  mouse.y = e.clientY - rect.top
}
function onMouseEnter() {
  mouse.inside = true
}
function onMouseLeave() {
  mouse.inside = false
  mouse.x = -1
  mouse.y = -1
}

onMounted(async () => {
  await nextTick()
  const cv = canvasRef.value
  const el = (headerRef.value?.$el ?? headerRef.value) as HTMLElement | undefined
  if (!cv || !el) return
  ctx = cv.getContext('2d')!
  ro = new ResizeObserver(resize)
  ro.observe(el)
  resize()
  tick()
})

onBeforeUnmount(() => {
  cancelAnimationFrame(raf)
  ro?.disconnect()
})
</script>

<template>
  <a-layout-header
    ref="headerRef"
    class="global-header"
    @mousemove="onMouseMove"
    @mouseenter="onMouseEnter"
    @mouseleave="onMouseLeave"
  >
    <!-- 粒子画布：绝对定位在底层，pointer-events:none 不影响交互 -->
    <canvas ref="canvasRef" class="particle-canvas" />

    <!-- 左侧 Logo + 标题 -->
    <div class="header-logo">
      <img src="@/assets/logo.png" alt="logo" class="logo-img" />
      <span class="site-title">Blank AI应用生成</span>
    </div>

    <!-- 中间菜单 -->
    <a-menu
      mode="horizontal"
      :selected-keys="selectedKeys"
      class="header-menu"
      @click="handleMenuClick"
    >
      <a-menu-item v-for="item in menuItems" :key="item.key">
        {{ item.label }}
      </a-menu-item>
    </a-menu>

    <!-- 右侧用户状态 -->
    <div class="header-right">
      <div v-if="loginUserStore.loginUser?.id" class="user-info">
        <a-dropdown>
          <div class="user-dropdown-link" @click.prevent>
            <a-avatar
              :src="loginUserStore.loginUser?.userAvatar || USER_DEFAULT_AVATAR"
              :style="{ backgroundColor: '#4f9cff' }"
            >
              {{ loginUserStore.loginUser?.userName?.charAt(0) }}
            </a-avatar>
            <span class="user-name">{{ loginUserStore.loginUser?.userName }}</span>
          </div>
          <template #overlay>
            <a-menu>
              <a-menu-item @click="handleLogout">
                <LogoutOutlined />
                退出登录
              </a-menu-item>
            </a-menu>
          </template>
        </a-dropdown>
      </div>
      <a-button
        v-else
        type="primary"
        shape="round"
        size="small"
        @click="router.push('/user/login')"
      >
        登录
      </a-button>
    </div>
  </a-layout-header>
</template>

<style scoped>
.global-header {
  position: sticky;
  top: 0;
  z-index: 100;
  display: flex;
  align-items: center;
  background: #ffffff;
  padding: 0 24px;
  box-shadow: 0 2px 12px rgba(79, 156, 255, 0.12);
  height: 68px;
  overflow: hidden;
}

/* 粒子画布：铺满 header，层级最低，不遮挡交互 */
.particle-canvas {
  position: absolute;
  inset: 0;
  width: 100%;
  height: 100%;
  pointer-events: none;
  z-index: 0;
}

/* 内容都在粒子上层 */
.header-logo,
.header-menu,
.header-right {
  position: relative;
  z-index: 1;
}

.header-logo {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-shrink: 0;
  margin-right: 32px;
}

/* 放大后的 logo */
.logo-img {
  width: 48px;
  height: 48px;
  object-fit: contain;
  border-radius: 8px;
  filter: drop-shadow(0 2px 8px rgba(79, 156, 255, 0.4));
  transition:
    transform 0.3s ease,
    filter 0.3s ease;
  cursor: pointer;
}
.logo-img:hover {
  transform: scale(1.1) rotate(-4deg);
  filter: drop-shadow(0 4px 16px rgba(79, 156, 255, 0.65));
}

.site-title {
  font-size: 18px;
  font-weight: 700;
  color: #1a1a2e;
  white-space: nowrap;
  letter-spacing: 0.4px;
}

.header-menu {
  flex: 1;
  border-bottom: none !important;
  line-height: 68px;
  background: transparent;
}

.header-right {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 4px 12px;
  border-radius: 24px;
  background: rgba(79, 156, 255, 0.05);
  transition: all 0.3s ease;
}

.user-dropdown-link {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
}

.user-info:hover {
  background: rgba(79, 156, 255, 0.1);
}

.user-name {
  font-size: 14px;
  font-weight: 500;
  color: #1a1a2e;
}

@media (max-width: 576px) {
  .site-title {
    display: none;
  }
}
</style>
