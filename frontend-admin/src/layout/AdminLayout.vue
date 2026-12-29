<template>
  <div class="admin-shell">
    <div v-if="mobileMenuOpen" class="mobile-mask" @click="mobileMenuOpen = false"></div>
    <aside class="sidebar" :class="{ open: mobileMenuOpen }">
      <div class="brand" @click="mobileMenuOpen = false; $router.push(homePath)">
        <BrandLogo :size="36" />
        <div class="brand-text">
          <div class="brand-name">爪爪星球 <span class="admin-pill">{{ isPlatformAdmin ? 'PLATFORM' : 'ADMIN' }}</span></div>
          <div class="brand-sub">{{ isPlatformAdmin ? '平台治理中心' : '后台管理系统' }}</div>
        </div>
      </div>

      <nav class="nav-list">
        <router-link
          v-for="item in menus"
          :key="item.path"
          :to="item.path"
          class="nav-item"
          :class="{ active: activePath === item.path }"
          @click="mobileMenuOpen = false"
        >
          <el-icon class="nav-icon"><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
          <span v-if="badgeCount(item.path) > 0" class="nav-badge" :title="`待处理 ${badgeCount(item.path)} 项`">{{ fmtBadge(badgeCount(item.path)) }}</span>
        </router-link>
      </nav>

      <div class="sidebar-footer">
        <div class="shelter-row">
          <el-icon><House /></el-icon>
          <span class="truncate">{{ scopeLabel }}</span>
        </div>
        <div class="user-row">
          <span class="avatar-dot">{{ (auth.user?.nickname || '管').slice(0, 1) }}</span>
          <span class="truncate">{{ auth.user?.nickname || '管理员' }}</span>
          <el-icon class="logout-icon" title="退出登录" @click="onLogout"><SwitchButton /></el-icon>
        </div>
      </div>
    </aside>

    <div class="main-wrap">
      <header class="topbar">
        <div class="topbar-left">
          <el-button class="mobile-menu-btn" text size="small" aria-label="展开菜单" @click="mobileMenuOpen = !mobileMenuOpen">
            <el-icon><component :is="mobileMenuOpen ? 'Fold' : 'Expand'" /></el-icon>
          </el-button>
          <span class="crumb-parent">{{ $route.meta.title }}</span>
          <span class="crumb-sep">/</span>
          <span class="crumb-curr">{{ $route.meta.sub }}</span>
          <span class="shelter-badge">
            <el-icon><LocationFilled /></el-icon>
            {{ scopeLabel }}
          </span>
        </div>
        <div class="topbar-right">
          <el-input
            v-if="!isPlatformAdmin"
            v-model="kw"
            placeholder="搜索宠物/申请/订单..."
            size="small"
            clearable
            style="width: 210px"
            @keyup.enter="onSearch"
          >
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-tooltip v-if="!isPlatformAdmin" content="救助站设置" placement="bottom">
            <el-button size="small" plain aria-label="救助站设置" @click="$router.push('/settings')">
              <el-icon><Setting /></el-icon>
            </el-button>
          </el-tooltip>
          <div class="top-user">
            <span class="avatar-dot sm">{{ (auth.user?.nickname || '管').slice(0, 1) }}</span>
            <div class="top-user-meta">
              <div class="top-user-name">{{ auth.user?.nickname || '管理员' }}</div>
              <div class="top-user-role">{{ isPlatformAdmin ? '平台超管' : '救助站管理员' }}</div>
            </div>
          </div>
          <el-button size="small" plain @click="onLogout">退出登录</el-button>
        </div>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import BrandLogo from '@/components/BrandLogo.vue'
import http from '@/api/http'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const kw = ref('')
const mobileMenuOpen = ref(false)

const isPlatformAdmin = computed(() => auth.user?.role === 'PLATFORM_ADMIN')
const homePath = computed(() => (isPlatformAdmin.value ? '/platform/certs' : '/dashboard'))

const shelterMenus = [
  { path: '/dashboard', label: '工作台', icon: 'HomeFilled' },
  { path: '/pets', label: '宠物管理', icon: 'Guide' },
  { path: '/pet-reviews', label: '送养审核', icon: 'Stamp' },
  { path: '/adoptions', label: '领养申请', icon: 'DocumentChecked' },
  { path: '/notice', label: '领养须知', icon: 'Reading' },
  { path: '/products', label: '公益商品', icon: 'Goods' },
  { path: '/activities', label: '抢购活动', icon: 'Lightning' },
  { path: '/orders', label: '订单管理', icon: 'Tickets' },
  { path: '/supply-orders', label: '用品订单', icon: 'ShoppingBag' },
  { path: '/community', label: '社区管理', icon: 'ChatDotRound' },
  { path: '/users', label: '用户管理', icon: 'User' },
  { path: '/stats', label: '数据统计', icon: 'TrendCharts' },
  { path: '/settings', label: '救助站设置', icon: 'Setting' },
]

const platformMenus = [
  { path: '/platform/certs', label: '机构认证审批', icon: 'Stamp' },
  { path: '/platform/users', label: '全站用户治理', icon: 'User' },
  { path: '/community', label: '社区内容治理', icon: 'ChatDotRound' },
  { path: '/platform/audit-logs', label: '操作审计日志', icon: 'Tickets' },
]

const menus = computed(() => (isPlatformAdmin.value ? platformMenus : shelterMenus))

const pendingCounts = reactive({
  '/pet-reviews': 0,
  '/adoptions': 0,
  '/orders': 0,
  '/supply-orders': 0,
  '/community': 0,
  '/platform/certs': 0,
})
let pollTimer = null

function badgeCount(path) {
  return pendingCounts[path] || 0
}
function fmtBadge(n) {
  return n > 99 ? '99+' : String(n)
}

async function refreshPending() {
  if (!auth.token) return
  try {
    if (isPlatformAdmin.value) {
      const rows = await http.get('/admin/platform/shelters/certs', { params: { certStatus: 1 }, silent: true })
      pendingCounts['/platform/certs'] = Array.isArray(rows) ? rows.length : 0
    } else {
      const d = await http.get('/admin/dashboard', { silent: true })
      pendingCounts['/pet-reviews'] = Number(d?.pendingSubmissions || 0)
      pendingCounts['/adoptions'] = Number(d?.pendingApplications || 0)
      pendingCounts['/orders'] = Number(d?.toShipOrders || 0)
      pendingCounts['/supply-orders'] = Number(d?.toShipSupplyOrders || 0)
      pendingCounts['/community'] = Number(d?.pendingReports || 0)
    }
  } catch { /* ignore */ }
}

function onVisibility() {
  if (!document.hidden) refreshPending()
}

function onAuthExpired() {
  auth.token = ''
  auth.user = null
  auth.shelter = null
  router.replace('/login')
}

watch(() => route.path, () => { mobileMenuOpen.value = false; refreshPending() })
onUnmounted(() => {
  window.removeEventListener('admin-pending-changed', refreshPending)
  window.removeEventListener('pet-review-changed', refreshPending)
  window.removeEventListener('admin-auth-expired', onAuthExpired)
  window.removeEventListener('focus', refreshPending)
  document.removeEventListener('visibilitychange', onVisibility)
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
})

const activePath = computed(() => route.meta.active || route.path)
const scopeLabel = computed(() => (isPlatformAdmin.value
  ? '全站治理'
  : (auth.shelter?.name || `救助站 #${auth.user?.shelterId || '-'}`)))

onMounted(() => {
  if (!isPlatformAdmin.value && !auth.shelter) auth.fetchShelter()
  refreshPending()
  window.addEventListener('admin-pending-changed', refreshPending)
  window.addEventListener('pet-review-changed', refreshPending)
  window.addEventListener('admin-auth-expired', onAuthExpired)
  window.addEventListener('focus', refreshPending)
  document.addEventListener('visibilitychange', onVisibility)
  pollTimer = setInterval(() => {
    if (!document.hidden) refreshPending()
  }, 30000)
})

function onSearch() {
  if (!kw.value.trim()) return
  router.push({ path: '/pets', query: { keyword: kw.value.trim() } })
}

async function onLogout() {
  await auth.logout()
  router.push('/login')
}
</script>

<style scoped>
.admin-shell {
  display: flex;
  min-height: 100vh;
}
.sidebar {
  width: var(--layout-admin-sidebar-w);
  flex-shrink: 0;
  background: var(--color-bg-surface);
  border-right: 1px solid var(--color-border-default);
  display: flex;
  flex-direction: column;
  position: fixed;
  top: 0;
  left: 0;
  bottom: 0;
  z-index: var(--z-nav);
}
.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 16px;
  cursor: pointer;
  border-bottom: 1px solid var(--color-border-default);
}
.logo {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: var(--color-primary-soft);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
}
.brand-name {
  font-weight: 700;
  font-size: 15px;
  color: var(--color-text-primary);
  display: flex;
  align-items: center;
  gap: 6px;
}
.admin-pill {
  font-size: 10px;
  padding: 2px 7px;
  border-radius: 999px;
  background: var(--color-brand-green);
  color: #fff;
  font-weight: 600;
}
.brand-sub {
  font-size: 11px;
  color: var(--color-text-muted);
}
.nav-list {
  flex: 1;
  overflow-y: auto;
  padding: 12px 10px;
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.nav-badge {
  margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 9px;
  background: #DF534B; color: #fff; font-size: 11px; line-height: 18px; text-align: center; font-weight: 600;
}
.nav-item.active .nav-badge {
  box-shadow: 0 0 0 1.5px rgba(255, 255, 255, 0.7);
}
.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 40px;
  padding: 0 12px;
  border-radius: var(--radius-sm);
  color: var(--color-text-secondary);
  text-decoration: none;
  font-size: var(--font-size-base);
  transition: all var(--transition-fast);
}
.nav-item:hover {
  background: var(--color-bg-subtle);
  color: var(--color-text-primary);
}
.nav-item.active {
  background: var(--color-brand-green);
  color: #fff;
  font-weight: 500;
}
.nav-icon {
  font-size: 16px;
}
.sidebar-footer {
  border-top: 1px solid var(--color-border-default);
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 12px;
  color: var(--color-text-secondary);
}
.shelter-row, .user-row {
  display: flex;
  align-items: center;
  gap: 8px;
}
.truncate {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  flex: 1;
}
.avatar-dot {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: var(--color-primary-soft);
  color: var(--color-primary-active);
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
  font-size: 12px;
  flex-shrink: 0;
}
.avatar-dot.sm {
  width: 30px;
  height: 30px;
}
.logout-icon {
  cursor: pointer;
  color: var(--color-text-muted);
}
.logout-icon:hover {
  color: var(--color-danger);
}
.main-wrap {
  flex: 1;
  margin-left: var(--layout-admin-sidebar-w);
  display: flex;
  flex-direction: column;
  min-width: 0;
}
.topbar {
  height: var(--layout-admin-topbar-h);
  background: var(--color-bg-surface);
  border-bottom: 1px solid var(--color-border-default);
  padding: 0 24px;
  display: flex;
  align-items: center;
  justify-content: space-between;
  position: sticky;
  top: 0;
  z-index: var(--z-sticky);
  gap: 16px;
}
.topbar-left {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
  flex-shrink: 0;
}
.crumb-parent {
  color: var(--color-text-secondary);
}
.crumb-sep {
  color: var(--color-text-muted);
}
.crumb-curr {
  font-weight: 600;
  color: var(--color-text-primary);
}
.topbar-right {
  display: flex;
  align-items: center;
  gap: 10px;
  white-space: nowrap;
  flex-shrink: 0;
}
.top-user {
  display: flex;
  align-items: center;
  gap: 8px;
}
.top-user-meta {
  line-height: 1.2;
}
.top-user-name {
  font-size: 13px;
  font-weight: 600;
}
.top-user-role {
  font-size: 11px;
  color: var(--color-text-muted);
}
.content {
  padding: 20px 24px 32px;
  flex: 1;
}
.mobile-menu-btn { display: none; }
.mobile-mask { display: none; }
@media (max-width: 1100px) {
  .topbar { padding: 0 12px; gap: 8px; }
  .topbar-left { overflow: hidden; min-width: 0; }
  .topbar-right { gap: 6px; min-width: 0; }
  .crumb-parent, .crumb-sep { display: none; }
  .topbar-right :deep(.el-input) { width: 150px !important; }
  .content { padding: 16px 12px 24px; }
}
@media (max-width: 860px) {
  .mobile-menu-btn { display: inline-flex; padding: 4px; }
  .mobile-mask {
    display: block; position: fixed; inset: 0; background: rgba(0, 0, 0, 0.35); z-index: calc(var(--z-nav) - 1);
  }
  .sidebar { transform: translateX(-100%); transition: transform var(--transition-base); }
  .sidebar.open { transform: translateX(0); box-shadow: var(--shadow-lg); }
  .main-wrap { margin-left: 0; }
  .top-user-meta { display: none; }
}
</style>
