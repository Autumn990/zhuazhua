<template>
  <div class="mp-viewport">
    <div class="mp-phone">
      <header class="mp-navbar" :class="{ 'navbar-peach': isProfilePage }">
        <button v-if="!route.meta.tab" class="back-btn" @click="router.back()">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M15 18l-6-6 6-6"/></svg>
        </button>
        <button v-else-if="route.path === '/pages/index/index'" class="nav-city" aria-label="选择城市" @click="showPicker = true">
          <span>{{ currentCity }}</span>
          <svg width="12" height="12" viewBox="0 0 24 24" fill="currentColor"><path d="M7 10l5 5 5-5z"/></svg>
        </button>
        <span v-else style="width:68px"></span>

        <div class="nav-center">
          <BrandLogo v-if="route.path === '/pages/index/index' || route.path === '/pages/community/index'" :size="24" />
          <span class="nav-title">{{ route.meta.title || '爪爪星球' }}</span>
        </div>

        <div class="nav-right">
          <router-link v-if="route.path === '/pages/index/index'" to="/pages/user/messages" class="bell-btn" title="消息中心">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M18 8A6 6 0 0 0 6 8c0 7-3 9-3 9h18s-3-2-3-9"/><path d="M13.73 21a2 2 0 0 1-3.46 0"/></svg>
            <span v-if="unreadState.count > 0" class="bell-badge">{{ unreadState.count > 99 ? '99+' : unreadState.count }}</span>
          </router-link>
          <span class="capsule">
            <span>•••</span>
            <span class="cap-sep"></span>
            <span>◎</span>
          </span>
        </div>
      </header>

      <main ref="scrollRef" class="mp-scroll">
        <router-view />
      </main>

      <nav v-if="route.meta.tab" class="mp-tabbar">
        <router-link to="/pages/index/index" class="tab-item" :class="{ active: route.path === '/pages/index/index' }">
          <svg width="21" height="21" viewBox="0 0 24 24" :fill="route.path === '/pages/index/index' ? 'currentColor' : 'none'" stroke="currentColor" stroke-width="1.9"><path d="M3 10.5L12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z"/></svg>
          <span>首页</span>
        </router-link>
        <router-link to="/pages/pet/list" class="tab-item" :class="{ active: route.path === '/pages/pet/list' }">
          <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.9"><circle cx="7" cy="9" r="2"/><circle cx="12" cy="6.5" r="2"/><circle cx="17" cy="9" r="2"/><path d="M12 12c-3.2 0-5.5 2.4-5.5 4.8 0 1.6 1.3 2.7 3 2.7 1 0 1.7-.4 2.5-.4s1.5.4 2.5.4c1.7 0 3-1.1 3-2.7C17.5 14.4 15.2 12 12 12z"/></svg>
          <span>领养</span>
        </router-link>
        <router-link to="/pages/community/publish" class="tab-item tab-publish">
          <span class="pub-circle">
            <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="#fff" stroke-width="2.5" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>
          </span>
          <span>发布</span>
        </router-link>
        <router-link to="/pages/community/index" class="tab-item" :class="{ active: route.path === '/pages/community/index' }">
          <svg width="21" height="21" viewBox="0 0 24 24" :fill="route.path === '/pages/community/index' ? 'currentColor' : 'none'" stroke="currentColor" stroke-width="1.9"><path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"/></svg>
          <span>社区</span>
        </router-link>
        <router-link to="/pages/user/profile" class="tab-item" :class="{ active: route.path === '/pages/user/profile' }">
          <span class="tab-ic-wrap">
            <svg width="21" height="21" viewBox="0 0 24 24" :fill="route.path === '/pages/user/profile' ? 'currentColor' : 'none'" stroke="currentColor" stroke-width="1.9"><circle cx="12" cy="8" r="4"/><path d="M4 20c0-3.5 3.6-6 8-6s8 2.5 8 6"/></svg>
            <span v-if="unreadState.count > 0" class="tab-dot"></span>
          </span>
          <span>我的</span>
        </router-link>
      </nav>
      <CityPicker v-if="showPicker" :city="currentCity" @select="pickCity" @close="showPicker = false" />
    </div>
    <div v-if="msg" class="toast">{{ msg }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { registerToast, getToken, getUser, toast } from '@/utils/request'
import { currentCity, setCurrentCity } from '@/utils/city'
import { unreadState, refreshUnread, resetUnread } from '@/utils/unread'
import BrandLogo from '@/components/BrandLogo.vue'
import CityPicker from '@/components/CityPicker.vue'

const route = useRoute()
const router = useRouter()
const msg = ref('')
const showPicker = ref(false)
const scrollRef = ref(null)
let timer = null
let unreadTimer = null
registerToast((m) => { msg.value = m; clearTimeout(timer); timer = setTimeout(() => { msg.value = '' }, 2400) })

const isProfilePage = computed(() => route.path === '/pages/user/profile')

function onVisibility() {
  if (!document.hidden) refreshUnread()
}

watch(() => route.fullPath, () => {
  if (scrollRef.value) scrollRef.value.scrollTop = 0
  refreshUnread()
})

onMounted(() => {
  refreshUnread()
  window.addEventListener('focus', refreshUnread)
  window.addEventListener('mp-auth-expired', resetUnread)
  document.addEventListener('visibilitychange', onVisibility)
  unreadTimer = setInterval(() => {
    if (!document.hidden) refreshUnread()
  }, 20000)
})

onUnmounted(() => {
  window.removeEventListener('focus', refreshUnread)
  window.removeEventListener('mp-auth-expired', resetUnread)
  document.removeEventListener('visibilitychange', onVisibility)
  if (unreadTimer) {
    clearInterval(unreadTimer)
    unreadTimer = null
  }
})

async function pickCity(city) {
  setCurrentCity(city)
  showPicker.value = false
  const u = getUser()
  if (u) {
    u.city = currentCity.value
    localStorage.setItem('zz_mp_user', JSON.stringify(u))
  }
  if (getToken()) {
    try { await http.put('/api/user/me', { city: currentCity.value }) } catch (e) { /* 静默失败，本地已生效 */ }
  }
  toast(`已切换到 ${currentCity.value}`)
}
</script>

<style scoped>
.mp-viewport {
  height: 100vh; display: flex; align-items: center; justify-content: center;
  padding: 12px 0; background: #EDE6DC; overflow: hidden;
}
.mp-phone {
  width: 100%; max-width: 396px; height: calc(100vh - 24px); max-height: 844px;
  background: var(--color-bg-page); display: flex; flex-direction: column;
  border-radius: 28px; overflow: hidden; box-shadow: 0 18px 48px rgba(57, 59, 56, 0.18);
  border: 6px solid #fff; position: relative;
}
.mp-navbar {
  position: relative;
  height: 50px; flex-shrink: 0; background: var(--color-bg-page);
  display: flex; align-items: center; justify-content: space-between; padding: 0 14px;
  z-index: 50;
}
.mp-navbar.navbar-peach { background: #FDE8D3; }
.back-btn {
  width: 32px; height: 32px; border: none; background: transparent; cursor: pointer;
  display: flex; align-items: center; justify-content: flex-start; color: var(--color-text-primary);
}
.nav-city {
  display: inline-flex; align-items: center; gap: 2px; font-size: 13px; font-weight: 600; width: 68px;
  border: none; background: transparent; padding: 0; cursor: pointer; color: var(--color-text-primary);
  font-family: inherit; text-align: left; overflow: hidden; white-space: nowrap;
}
.nav-center {
  position: absolute; left: 50%; transform: translateX(-50%);
  display: flex; align-items: center; gap: 5px; white-space: nowrap;
}
.nav-title { font-weight: 700; font-size: 16px; }
.nav-right { display: flex; align-items: center; gap: 8px; }
.bell-btn { position: relative; display: flex; align-items: center; }
.bell-badge {
  position: absolute; top: -6px; right: -8px; min-width: 15px; height: 15px; padding: 0 3px;
  border-radius: 999px; background: var(--color-danger); color: #fff; font-size: 9px;
  line-height: 13px; font-weight: 700; text-align: center; border: 1.5px solid #fff;
}
.capsule {
  display: inline-flex; align-items: center; gap: 6px; height: 26px; padding: 0 10px;
  border-radius: 999px; background: rgba(255,255,255,0.8); border: 1px solid rgba(57,59,56,0.12);
  font-size: 11px;
}
.cap-sep { width: 1px; height: 12px; background: rgba(57,59,56,0.18); }
.mp-scroll { flex: 1; overflow-y: auto; overflow-x: hidden; -webkit-overflow-scrolling: touch; }
.mp-scroll::-webkit-scrollbar { width: 0; }
.mp-tabbar {
  height: 60px; flex-shrink: 0; background: #fff; border-top: 1px solid var(--color-border-default);
  display: grid; grid-template-columns: repeat(5, 1fr); align-items: center;
  padding-bottom: 4px; z-index: 50; position: relative;
}
.tab-item {
  display: flex; flex-direction: column; align-items: center; justify-content: center;
  gap: 2px; font-size: 11px; color: var(--color-text-secondary); white-space: nowrap;
}
.tab-item.active { color: var(--color-primary); font-weight: 600; }
.tab-ic-wrap { position: relative; display: inline-flex; align-items: center; justify-content: center; }
.tab-dot {
  position: absolute; top: -2px; right: -4px; width: 7px; height: 7px;
  border-radius: 50%; background: var(--color-danger); border: 1.5px solid #fff;
}
.tab-publish { position: relative; margin-top: -18px; }
.pub-circle {
  width: 44px; height: 44px; border-radius: 50%; background: var(--color-primary);
  display: flex; align-items: center; justify-content: center;
  box-shadow: 0 4px 14px rgba(245, 151, 73, 0.42); border: 3px solid #fff;
}
@media (max-width: 440px) {
  .mp-viewport { padding: 0; }
  .mp-phone { border-radius: 0; border: none; height: 100vh; max-height: none; }
}
</style>
