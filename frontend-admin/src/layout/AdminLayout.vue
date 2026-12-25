<template>
  <div class="admin-shell">
    <aside class="sidebar">
      <div class="brand" @click="$router.push(homePath)">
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
        >
          <el-icon class="nav-icon"><component :is="item.icon" /></el-icon>
          <span>{{ item.label }}</span>
          <span v-if="!isPlatformAdmin && item.path === '/pet-reviews' && pendingReviews > 0" class="nav-badge">{{ pendingReviews }}</span>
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
          <el-button v-if="!isPlatformAdmin" size="small" plain @click="$router.push('/settings')">
            <el-icon><Setting /></el-icon>
          </el-button>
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
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import BrandLogo from '@/components/BrandLogo.vue'
import http from '@/api/http'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const kw = ref('')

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

const pendingReviews = ref(0)
async function refreshPendingReviews() {
  if (isPlatformAdmin.value) return
  try {
    pendingReviews.value = await http.get('/admin/pet-submissions/pending-count')
  } catch { /* ignore */ }
}
watch(() => route.path, refreshPendingReviews)
onUnmounted(() => window.removeEventListener('pet-review-changed', refreshPendingReviews))

const activePath = computed(() => route.meta.active || route.path)
const scopeLabel = computed(() => (isPlatformAdmin.value
  ? '全站治理'
  : (auth.shelter?.name || `救助站 #${auth.user?.shelterId || '-'}`)))

onMounted(() => {
  if (!isPlatformAdmin.value) {
    if (!auth.shelter) auth.fetchShelter()
    refreshPendingReviews()
    window.addEventListener('pet-review-changed', refreshPendingReviews)
  }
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
@media (max-width: 1100px) {
  .topbar { padding: 0 12px; gap: 8px; }
  .topbar-left { overflow: hidden; min-width: 0; }
  .topbar-right { gap: 6px; min-width: 0; }
  .crumb-parent, .crumb-sep { display: none; }
  .topbar-right :deep(.el-input) { width: 150px !important; }
  .content { padding: 16px 12px 24px; }
}
</style>
