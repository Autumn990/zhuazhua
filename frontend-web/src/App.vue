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
          <router-link v-if="userStore.isLoggedIn" to="/profile" class="user-chip">
            <span class="u-dot">{{ (userStore.user?.nickname || '爪').slice(0, 1) }}</span>
            <span>{{ userStore.user?.nickname || '个人中心' }}</span>
          </router-link>
          <router-link v-else to="/login" class="btn btn-primary btn-sm">登录 / 注册</router-link>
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
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import BrandLogo from '@/components/BrandLogo.vue'
import CityPicker from '@/components/CityPicker.vue'
import http, { registerToast, toast } from '@/api/http'
import { currentCity, setCurrentCity } from '@/utils/city'

const router = useRouter()
const userStore = useUserStore()
const kw = ref('')
const toastMsg = ref('')
const showCity = ref(false)
let timer = null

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
.user-chip {
  display: inline-flex; align-items: center; gap: 7px; padding: 5px 12px 5px 6px;
  border-radius: var(--radius-pill); background: var(--color-primary-soft); font-size: 13px; font-weight: 600;
}
.u-dot {
  width: 24px; height: 24px; border-radius: 50%; background: var(--color-primary); color: #fff;
  display: inline-flex; align-items: center; justify-content: center; font-size: 12px;
}
.main-body { flex: 1; padding: 20px 0 48px; }
.web-footer {
  border-top: 1px solid var(--color-border-default); background: #fff;
  padding: 20px 0; text-align: center; font-size: 13px; color: var(--color-text-secondary);
}
@media (max-width: 1080px) { .brand-slogan { display: none; } .main-nav { gap: 14px; } }
@media (max-width: 900px) { .search-box { display: none; } }
@media (max-width: 760px) { .main-nav { display: none; } }
</style>
