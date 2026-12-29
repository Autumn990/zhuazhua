<template>
  <div class="web-app">
    <header class="web-header">
      <div class="container header-inner">
        <router-link to="/" class="brand">
          <BrandLogo :size="38" />
          <div>
            <div class="brand-name">爪爪星球</div>
            <div class="brand-slogan">让每一份相遇，都成为温暖的开始。</div>
          </div>
        </router-link>

        <button class="hdr-city" aria-label="选择城市" @click="showCity = true">
          <span>📍 {{ currentCity }}</span>
          <span class="caret">▾</span>
        </button>

        <nav class="main-nav">
          <router-link to="/">首页</router-link>
          <router-link to="/pets">宠物领养</router-link>
          <router-link to="/mall">公益商城</router-link>
          <router-link to="/supplies">宠物用品</router-link>
          <router-link to="/community">同城社区</router-link>
        </nav>

        <div class="header-right">
          <div class="search-box">
            <input v-model="kw" placeholder="搜索宠物、救助站、物资..." @keyup.enter="onSearch" />
          </div>
          <router-link
            v-if="userStore.isLoggedIn"
            to="/profile?tab=messages"
            class="bell-link"
            :title="userStore.unreadCount > 0 ? `有 ${userStore.unreadCount} 条未读消息` : '消息中心'"
            aria-label="消息中心"
          >
            <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
            <span v-if="userStore.unreadCount > 0" class="hdr-badge">{{ userStore.unreadCount > 99 ? '99+' : userStore.unreadCount }}</span>
          </router-link>
          <router-link v-if="userStore.isLoggedIn" to="/profile" class="user-chip">
            <span class="u-dot">
              <img v-if="userStore.user?.avatar" :src="userStore.user.avatar" alt="" class="u-av-img" @error="(e) => (e.target.style.display = 'none')" />
              <template v-else>{{ (userStore.user?.nickname || '爪').slice(0, 1) }}</template>
              <span v-if="userStore.unreadCount > 0" class="chip-dot"></span>
            </span>
            <span class="u-name-txt">{{ userStore.user?.nickname || '个人中心' }}</span>
          </router-link>
          <router-link v-else to="/login" class="btn btn-primary btn-sm">登录 / 注册</router-link>
          <button class="mobile-nav-btn" aria-label="展开菜单" @click="mobileNavOpen = !mobileNavOpen">
            {{ mobileNavOpen ? '✕' : '☰' }}
          </button>
        </div>
      </div>
      <div v-if="mobileNavOpen" class="mobile-drawer">
        <div class="container md-inner">
          <input v-model="kw" class="input" placeholder="搜索宠物、救助站、物资..." @keyup.enter="onSearch(); mobileNavOpen = false" />
          <div class="md-links">
            <router-link to="/" @click="mobileNavOpen = false">首页</router-link>
            <router-link to="/pets" @click="mobileNavOpen = false">宠物领养</router-link>
            <router-link to="/mall" @click="mobileNavOpen = false">公益商城</router-link>
            <router-link to="/supplies" @click="mobileNavOpen = false">宠物用品</router-link>
            <router-link to="/community" @click="mobileNavOpen = false">同城社区</router-link>
          </div>
        </div>
      </div>
    </header>

    <main class="main-body">
      <router-view />
    </main>

    <footer class="web-footer">
      <div class="container">
        <div>🐾 爪爪星球 · 宠物领养、流浪动物公益救助与同城社交平台</div>
        <div class="muted" style="font-size:12px;margin-top:4px">让每一份相遇，都成为温暖的开始。</div>
      </div>
    </footer>

    <div v-if="toastMsg" class="toast-tip">{{ toastMsg }}</div>
    <CityPicker v-if="showCity" :city="currentCity" @select="pickCity" @close="showCity = false" />
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import BrandLogo from '@/components/BrandLogo.vue'
import CityPicker from '@/components/CityPicker.vue'
import http, { registerToast, toast } from '@/api/http'
import { currentCity, setCurrentCity } from '@/utils/city'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const kw = ref('')
const toastMsg = ref('')
const showCity = ref(false)
const mobileNavOpen = ref(false)
let timer = null
let unreadTimer = null

function onAuthExpired() {
  userStore.token = ''
  userStore.user = null
  userStore.unreadCount = 0
  userStore.unreadByType = { ADOPTION: 0, ORDER: 0, INTERACT: 0, SYSTEM: 0 }
}

function refreshUnread() {
  if (userStore.isLoggedIn) {
    userStore.fetchUnread()
  }
}
function onVisibility() {
  if (!document.hidden) refreshUnread()
}

watch(() => userStore.isLoggedIn, (loggedIn) => {
  if (loggedIn) userStore.fetchUnread()
})
watch(() => route.fullPath, () => {
  mobileNavOpen.value = false
  refreshUnread()
})

onMounted(() => {
  refreshUnread()
  window.addEventListener('web-auth-expired', onAuthExpired)
  window.addEventListener('focus', refreshUnread)
  document.addEventListener('visibilitychange', onVisibility)
  unreadTimer = setInterval(() => {
    if (!document.hidden) refreshUnread()
  }, 20000)
})

onUnmounted(() => {
  window.removeEventListener('web-auth-expired', onAuthExpired)
  window.removeEventListener('focus', refreshUnread)
  document.removeEventListener('visibilitychange', onVisibility)
  if (unreadTimer) {
    clearInterval(unreadTimer)
    unreadTimer = null
  }
})

registerToast((msg) => {
  toastMsg.value = msg
  clearTimeout(timer)
  timer = setTimeout(() => { toastMsg.value = '' }, 2600)
})

function onSearch() {
  const k = kw.value.trim()
  router.push({ path: '/search', query: { keyword: k || undefined } })
}

async function pickCity(city) {
  setCurrentCity(city)
  showCity.value = false
  if (userStore.isLoggedIn) {
    try {
      await http.put('/api/user/me', { city: currentCity.value })
      if (userStore.user) {
        userStore.user.city = currentCity.value
        localStorage.setItem('zz_web_user', JSON.stringify(userStore.user))
      }
    } catch { /* 同步失败不影响本地城市 */ }
  }
  toast(`已切换到 ${currentCity.value}`)
}
</script>

<style scoped>
.web-app { min-height: 100vh; display: flex; flex-direction: column; }
.web-header {
  height: var(--layout-web-header-h); background: rgba(255, 255, 255, 0.94);
  backdrop-filter: blur(8px); border-bottom: 1px solid var(--color-border-default);
  position: sticky; top: 0; z-index: var(--z-nav);
}
.header-inner { height: 100%; display: flex; align-items: center; justify-content: space-between; gap: 20px; }
.brand { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.brand-logo {
  width: 38px; height: 38px; border-radius: 12px; background: var(--color-primary-soft);
  display: inline-flex; align-items: center; justify-content: center; font-size: 20px;
}
.brand-name { font-size: 17px; font-weight: 700; color: var(--color-text-primary); line-height: 1.1; }
.brand-slogan { font-size: 10px; color: var(--color-text-muted); }
.main-nav { display: flex; gap: 22px; font-weight: 500; color: var(--color-text-secondary); }
.hdr-city {
  display: inline-flex; align-items: center; gap: 3px; padding: 5px 12px; border-radius: var(--radius-pill);
  border: 1px solid var(--color-border-default); background: #fff; cursor: pointer;
  font-size: 13px; font-weight: 600; color: var(--color-text-primary); white-space: nowrap;
}
.hdr-city:hover { border-color: var(--color-primary); color: var(--color-primary); }
.hdr-city .caret { font-size: 10px; color: var(--color-text-muted); }
.main-nav a.router-link-exact-active, .main-nav a.router-link-active:not([href="/"]) {
  color: var(--color-primary); font-weight: 700;
}
.header-right { display: flex; align-items: center; gap: 12px; }
.search-box input {
  width: 190px; padding: 7px 14px; border-radius: var(--radius-pill);
  border: 1px solid var(--color-border-default); background: var(--color-bg-subtle); outline: none;
  font-size: 13px;
}
.search-box input:focus { border-color: var(--color-primary); background: #fff; }
.bell-link {
  position: relative; width: 34px; height: 34px; border-radius: 50%;
  display: inline-flex; align-items: center; justify-content: center;
  color: var(--color-text-secondary); background: var(--color-bg-subtle);
  border: 1px solid var(--color-border-default); flex-shrink: 0;
  transition: all var(--transition-fast);
}
.bell-link:hover { color: var(--color-primary); border-color: var(--color-primary); background: var(--color-primary-soft); }
.hdr-badge {
  position: absolute; top: -5px; right: -6px; min-width: 17px; height: 17px; padding: 0 4px;
  border-radius: 999px; background: var(--color-danger); color: #fff; font-size: 10px;
  line-height: 15px; font-weight: 700; text-align: center; border: 1.5px solid #fff;
}
.user-chip {
  display: inline-flex; align-items: center; gap: 7px; padding: 5px 12px 5px 6px;
  border-radius: var(--radius-pill); background: var(--color-primary-soft); font-size: 13px; font-weight: 600;
}
.u-dot {
  position: relative; overflow: visible;
  width: 24px; height: 24px; border-radius: 50%; background: var(--color-primary); color: #fff;
  display: inline-flex; align-items: center; justify-content: center; font-size: 12px;
}
.u-av-img { width: 100%; height: 100%; border-radius: 50%; object-fit: cover; display: block; }
.mobile-nav-btn {
  display: none; width: 34px; height: 34px; border-radius: 50%; border: 1px solid var(--color-border-default);
  background: #fff; cursor: pointer; font-size: 16px; color: var(--color-text-primary); align-items: center; justify-content: center;
}
.mobile-drawer {
  background: #fff; border-bottom: 1px solid var(--color-border-default); box-shadow: var(--shadow-md);
}
.md-inner { padding: 12px 20px 16px; display: flex; flex-direction: column; gap: 10px; }
.md-links { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; }
.md-links a {
  padding: 8px 10px; text-align: center; border-radius: var(--radius-sm);
  background: var(--color-bg-subtle); font-size: 13px; color: var(--color-text-primary);
}
.md-links a.router-link-exact-active { background: var(--color-primary-soft); color: var(--color-primary-active); font-weight: 700; }
.chip-dot {
  position: absolute; top: -1px; right: -1px; width: 8px; height: 8px;
  border-radius: 50%; background: var(--color-danger); border: 1.5px solid #fff;
}
.main-body { flex: 1; padding: 20px 0 48px; }
.web-footer {
  border-top: 1px solid var(--color-border-default); background: #fff;
  padding: 20px 0; text-align: center; font-size: 13px; color: var(--color-text-secondary);
}
@media (max-width: 1080px) { .brand-slogan { display: none; } .main-nav { gap: 14px; } }
@media (max-width: 900px) { .search-box { display: none; } .mobile-nav-btn { display: inline-flex; } }
@media (max-width: 760px) { .main-nav { display: none; } .u-name-txt { display: none; } }
</style>
