<template>
  <div class="mp-page">
    <!-- M01 顶部搜索栏 -->
    <router-link to="/pages/search/index" class="search-pill">
      <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="#9FA39E" stroke-width="2"><circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/></svg>
      <span class="search-placeholder">搜索宠物、救助、物资...</span>
      <span class="search-go">搜索</span>
    </router-link>

    <!-- M01 暖色 Hero Banner（真实猫狗合照） -->
    <div class="hero-card">
      <img src="/static/hero-pets.jpg" class="hero-bg" alt="爪爪星球" />
      <div class="hero-overlay">
        <div class="hero-title">让每一份相遇，<br />都成为温暖的开始</div>
        <div class="hero-sub">爪爪公益领养</div>
        <router-link to="/pages/pet/list" class="hero-cta">立即参与 →</router-link>
      </div>
    </div>

    <!-- M01 4宫格功能入口 -->
    <div class="quick-grid">
      <router-link to="/pages/pet/list" class="q-item">
        <span class="q-icon orange">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor"><path d="M12 3L3 10.5V21h6v-6h6v6h6V10.5L12 3z"/></svg>
        </span>
        <span>宠物领养</span>
      </router-link>
      <router-link to="/pages/flash/index" class="q-item">
        <span class="q-icon green">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor"><path d="M13 2L4.5 13.5H11l-1 8.5 8.5-11.5H12l1-8.5z"/></svg>
        </span>
        <span>公益限时抢购</span>
      </router-link>
      <router-link to="/pages/supply/index" class="q-item">
        <span class="q-icon orange">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor"><path d="M7 8V7a5 5 0 0 1 10 0v1h2.5a1 1 0 0 1 1 1.1l-1 10.2A2 2 0 0 1 17.5 21h-11a2 2 0 0 1-2-1.7l-1-10.2A1 1 0 0 1 4.5 8H7zm2 0h6V7a3 3 0 0 0-6 0v1zm-1.2 4.5a1 1 0 1 0 2 0 1 1 0 0 0-2 0zm6.4 0a1 1 0 1 0 2 0 1 1 0 0 0-2 0z"/></svg>
        </span>
        <span>宠物用品</span>
      </router-link>
      <router-link to="/pages/community/index" class="q-item">
        <span class="q-icon green">
          <svg width="22" height="22" viewBox="0 0 24 24" fill="currentColor"><path d="M20 2H4a2 2 0 0 0-2 2v18l4-4h14a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2z"/></svg>
        </span>
        <span>同城社区</span>
      </router-link>
    </div>

    <!-- M01 公益限时抢购条（多活动自动轮播，支持左右滑动） -->
    <div
      v-if="currentAct"
      class="flash-strip"
      role="link"
      @click="goDetail"
      @touchstart.passive="onTouchStart"
      @touchend.passive="onTouchEnd"
    >
      <div class="fs-top">
        <span class="fs-badge">
          <svg width="12" height="12" viewBox="0 0 24 24" fill="currentColor" style="vertical-align:-2px;margin-right:3px"><circle cx="7" cy="9" r="2.2"/><circle cx="12" cy="6.2" r="2.2"/><circle cx="17" cy="9" r="2.2"/><path d="M12 12c-3.2 0-5.5 2.4-5.5 4.8 0 1.6 1.3 2.7 3 2.7 1 0 1.7-.4 2.5-.4s1.5.4 2.5.4c1.7 0 3-1.1 3-2.7C17.5 14.4 15.2 12 12 12z"/></svg>
          公益限时抢购
        </span>
        <span class="fs-count">每人限购 1 份 · 剩 {{ currentAct.remainStock }} 份</span>
        <span v-if="displayActs.length > 1" class="fs-pager num">{{ actIdx + 1 }}/{{ displayActs.length }}</span>
      </div>
      <div class="fs-body">
        <transition name="fs-fade" mode="out-in">
          <div :key="currentAct.id" class="fs-slide">
            <img :src="currentAct.cover || '/static/prod/food.jpg'" class="fs-thumb" alt="物资" loading="lazy" @error="(e) => onImgErr(e, '/static/prod/food.jpg')" />
            <div class="fs-info">
              <div class="fs-name">
                <strong>{{ currentAct.title }}</strong>
                <span class="fs-price num">¥{{ Number(currentAct.flashPrice || 0).toFixed(1) }}</span>
                <span class="fs-orig num">¥{{ Number(currentAct.originalPrice || 0).toFixed(0) }}</span>
              </div>
              <div class="muted" style="font-size:11px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis">
                <template v-if="currentAct.city">{{ currentAct.city }}站 · </template>爱心筹粮 · 收益全额用于流浪动物救助
              </div>
            </div>
          </div>
        </transition>
        <span class="fs-btn">去抢购</span>
      </div>
      <div v-if="displayActs.length > 1" class="fs-dots">
        <span
          v-for="(a, i) in displayActs"
          :key="a.id"
          class="fs-dot"
          :class="{ active: i === actIdx }"
          @click.stop="goAct(i)"
        ></span>
      </div>
    </div>

    <!-- M01 同城待领养推荐 -->
    <div class="sec-head">
      <span class="sec-title">🐾 {{ currentCity }} · 待领养推荐</span>
      <router-link to="/pages/pet/list" class="muted" style="font-size:12px">查看更多 ›</router-link>
    </div>
    <div class="pet-2col">
      <router-link v-for="p in pets.slice(0, 4)" :key="p.id" :to="`/pages/pet/detail?id=${p.id}`" class="pet-card">
        <div class="pet-pic-wrap">
          <img :src="p.cover || '/static/pet/orange.jpg'" class="pet-pic" :alt="p.name" loading="lazy" @error="(e) => onImgErr(e, '/static/pet/orange.jpg')" />
          <span class="pet-badge" :class="p.status === 0 ? 'green' : 'orange'">
            {{ { 0: '待领养', 1: '审核中', 2: '已领养' }[p.status] }}
          </span>
        </div>
        <div class="pet-body">
          <div class="row-between">
            <strong style="font-size:15px">{{ p.name }}</strong>
            <span class="muted" style="font-size:11px">{{ p.species }} · {{ p.ageMonth }}个月</span>
          </div>
          <div class="pet-tags">
            <span v-if="p.neutered" class="mini-tag">已绝育</span>
            <span v-if="p.vaccinated" class="mini-tag">疫苗齐全</span>
            <span v-else class="mini-tag">{{ p.personality || '亲人粘人' }}</span>
          </div>
          <span class="adopt-btn">申请领养</span>
        </div>
      </router-link>
    </div>

    <!-- M01 社区热门动态 -->
    <div class="sec-head">
      <span class="sec-title">💬 社区热门动态</span>
      <router-link to="/pages/community/index" class="muted" style="font-size:12px">查看更多 ›</router-link>
    </div>
    <router-link v-for="post in posts.slice(0, 2)" :key="post.id" :to="`/pages/community/detail?id=${post.id}`" class="mp-card post-mini" style="display:block">
      <div class="row-between" style="margin-bottom:6px">
        <div style="display:flex;align-items:center;gap:8px">
          <span class="p-av">{{ (post.nickname || '爪').slice(0, 1) }}</span>
          <strong style="font-size:13px">{{ post.nickname || '爪友' }}</strong>
        </div>
        <span class="muted" style="font-size:11px">{{ post.city || '同城' }}</span>
      </div>
      <div class="pm-row">
        <div class="pm-text">
          {{ excerpt(post.content, 60) }}
          <span v-if="post.topic" class="topic-tag"> #{{ post.topic }}</span>
        </div>
        <img v-if="post.cover || (post.images && post.images.length)" :src="post.cover || post.images[0]" class="pm-thumb" alt="" />
      </div>
      <div class="pm-foot muted">
        <span>❤️ {{ post.likeCount }}</span>
        <span>💬 {{ post.commentCount }}</span>
      </div>
    </router-link>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import http from '@/utils/request'
import { currentCity } from '@/utils/city'
import { excerpt } from '@/utils/text'

const router = useRouter()
const pets = ref([])
const activities = ref([])
const posts = ref([])

/** 首页轮播只取「可参与且真实还有剩余库存」的活动：进行中 / 即将开始 且 remainStock > 0 */
const ACTIVE_PHASES = ['ONGOING', 'NOT_STARTED']
const PHASE_ORDER = { ONGOING: 0, NOT_STARTED: 1 }
const isAvailable = (a) => ACTIVE_PHASES.includes(a.phase) && Number(a.remainStock) > 0

const displayActs = computed(() => activities.value
  .filter(isAvailable)
  .slice()
  .sort((a, b) => (PHASE_ORDER[a.phase] - PHASE_ORDER[b.phase]) || (new Date(b.startTime) - new Date(a.startTime))))

const actIdx = ref(0)
const currentAct = computed(() => displayActs.value[actIdx.value] || displayActs.value[0] || null)

let carouselTimer = null
function restartCarousel() {
  if (carouselTimer) clearInterval(carouselTimer)
  carouselTimer = null
  if (displayActs.value.length > 1) {
    carouselTimer = setInterval(() => {
      actIdx.value = (actIdx.value + 1) % displayActs.value.length
    }, 3500)
  }
}

function goAct(i) {
  actIdx.value = i
  restartCarousel()
}
function nextAct() {
  if (displayActs.value.length > 1) goAct((actIdx.value + 1) % displayActs.value.length)
}
function prevAct() {
  if (displayActs.value.length > 1) goAct((actIdx.value - 1 + displayActs.value.length) % displayActs.value.length)
}
function goDetail() {
  if (currentAct.value) router.push(`/pages/flash/detail?id=${currentAct.value.id}`)
}

// 左右滑动切换活动
let touchX = 0
function onTouchStart(e) {
  touchX = e.changedTouches?.[0]?.clientX || 0
}
function onTouchEnd(e) {
  const dx = (e.changedTouches?.[0]?.clientX || 0) - touchX
  if (dx < -40) nextAct()
  else if (dx > 40) prevAct()
}

watch(displayActs, () => {
  if (actIdx.value >= displayActs.value.length) actIdx.value = 0
  restartCarousel()
}, { immediate: true })

function onImgErr(e, fb) {
  if (e.target && !e.target.dataset.fb) {
    e.target.dataset.fb = '1'
    e.target.src = fb
  }
}

async function loadHome() {
  try {
    const data = await http.get('/api/home', { params: { city: currentCity.value } })
    pets.value = data.pets || []
    posts.value = data.posts || []
    let acts = data.activities || []
    if (!acts.some(isAvailable)) {
      acts = (await http.get('/api/mall/activities')) || []
    }
    activities.value = acts
  } catch { /* ignore transient refresh errors */ }
}

watch(currentCity, () => {
  actIdx.value = 0
  loadHome()
})

// 定时刷新在售活动，保证轮播条数与「真实剩余库存」同步（抢光后自动移出轮播）
let refreshTimer = null
function onVisible() { if (document.visibilityState === 'visible') loadHome() }
onMounted(() => {
  loadHome()
  refreshTimer = setInterval(() => {
    if (!document.hidden) loadHome()
  }, 20000)
  document.addEventListener('visibilitychange', onVisible)
})
onUnmounted(() => {
  if (carouselTimer) clearInterval(carouselTimer)
  if (refreshTimer) clearInterval(refreshTimer)
  document.removeEventListener('visibilitychange', onVisible)
})
</script>

<style scoped>
.search-pill {
  display: flex; align-items: center; gap: 8px; padding: 4px 4px 4px 12px;
  border-radius: 999px; background: #fff; border: 1px solid var(--color-border-default);
  margin-bottom: 12px; box-shadow: var(--shadow-xs);
}
.search-placeholder { flex: 1; font-size: 13px; color: var(--color-text-muted); }
.search-go {
  padding: 5px 14px; border-radius: 999px; background: var(--color-primary);
  color: #fff; font-size: 12px; font-weight: 600;
}
.hero-card {
  position: relative; height: 152px; border-radius: 18px; overflow: hidden;
  margin-bottom: 14px; box-shadow: var(--shadow-sm);
}
.hero-bg { width: 100%; height: 100%; object-fit: cover; object-position: center; }
.hero-overlay {
  position: absolute; inset: 0; padding: 16px;
  background: linear-gradient(90deg, rgba(255,248,240,0.92) 0%, rgba(255,248,240,0.65) 50%, rgba(255,248,240,0.05) 100%);
  display: flex; flex-direction: column; justify-content: center; align-items: flex-start;
}
.hero-title { font-size: 18px; font-weight: 800; line-height: 1.3; color: var(--color-text-primary); }
.hero-sub { font-size: 12px; color: var(--color-text-secondary); margin: 5px 0 10px; }
.hero-cta {
  padding: 5px 14px; border-radius: 999px; background: var(--color-primary);
  color: #fff; font-size: 12px; font-weight: 600; box-shadow: var(--shadow-primary-btn);
}
.quick-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; margin-bottom: 14px; }
.q-item { display: flex; flex-direction: column; align-items: center; gap: 6px; font-size: 11px; font-weight: 500; white-space: nowrap; }
.q-icon {
  width: 44px; height: 44px; border-radius: 14px; display: flex; align-items: center; justify-content: center;
}
.q-icon.orange { background: var(--color-primary-soft); color: var(--color-primary); }
.q-icon.green { background: var(--color-brand-green-soft); color: var(--color-brand-green); }

.flash-strip {
  display: block; background: #fff; border-radius: 16px; overflow: hidden;
  border: 1px solid var(--color-border-default); box-shadow: var(--shadow-sm); margin-bottom: 14px;
  cursor: pointer; -webkit-tap-highlight-color: transparent;
}
.fs-top {
  display: flex; align-items: center; gap: 8px; background: #FAF3EB; font-size: 11px;
}
.fs-badge {
  background: var(--color-brand-green); color: #fff; padding: 4px 10px;
  border-radius: 0 0 12px 0; font-weight: 600;
}
.fs-count { color: var(--color-primary-active); font-weight: 600; }
.fs-pager { margin-left: auto; padding-right: 10px; font-size: 10px; color: var(--color-text-muted); }
.fs-body { display: flex; align-items: center; gap: 10px; padding: 10px 12px 6px; }
.fs-slide { display: flex; align-items: center; gap: 10px; flex: 1; min-width: 0; }
.fs-thumb { width: 46px; height: 46px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.fs-info { flex: 1; min-width: 0; padding-right: 4px; }
.fs-name { display: flex; align-items: baseline; gap: 5px; font-size: 13px; margin-bottom: 3px; white-space: nowrap; overflow: hidden; }
.fs-name strong { overflow: hidden; text-overflow: ellipsis; max-width: 112px; }
.topic-tag { color: var(--color-primary); white-space: nowrap; }
.fs-price { color: var(--color-primary); font-weight: 800; font-size: 15px; }
.fs-orig { color: var(--color-text-muted); text-decoration: line-through; font-size: 11px; }
.fs-btn {
  padding: 6px 14px; border-radius: 999px; background: var(--color-primary);
  color: #fff; font-size: 12px; font-weight: 600; flex-shrink: 0;
}
.fs-dots { display: flex; justify-content: center; align-items: center; gap: 5px; padding: 0 0 9px; }
.fs-dot {
  width: 5px; height: 5px; border-radius: 99px; background: #E4D5C4;
  transition: width .22s ease, background .22s ease;
}
.fs-dot.active { width: 16px; background: var(--color-primary); }
.fs-fade-enter-active, .fs-fade-leave-active { transition: opacity .2s ease; }
.fs-fade-enter-from, .fs-fade-leave-to { opacity: 0; }

.sec-head { display: flex; align-items: center; justify-content: space-between; margin: 14px 0 10px; }
.sec-title { font-size: 15px; font-weight: 700; }
.pet-2col { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; align-items: stretch; }
.pet-card {
  display: flex; flex-direction: column;
  background: #fff; border-radius: 16px; overflow: hidden;
  border: 1px solid var(--color-border-default); box-shadow: var(--shadow-sm);
}
.pet-pic-wrap { position: relative; height: 118px; flex-shrink: 0; }
.pet-pic { width: 100%; height: 100%; object-fit: cover; object-position: center 22%; display: block; }
.pet-badge {
  position: absolute; top: 8px; left: 8px; padding: 2px 8px; border-radius: 999px;
  font-size: 10px; color: #fff; font-weight: 600;
}
.pet-badge.green { background: var(--color-brand-green); }
.pet-badge.orange { background: var(--color-primary); }
.pet-body { padding: 10px; flex: 1; display: flex; flex-direction: column; }
.pet-tags { display: flex; gap: 4px; flex-wrap: wrap; margin: 6px 0 10px; }
.mini-tag {
  font-size: 10px; padding: 2px 6px; border-radius: 6px;
  background: var(--color-bg-subtle); color: var(--color-text-secondary);
}
.adopt-btn {
  margin-top: auto;
  display: block; text-align: center; padding: 7px 0; border-radius: 999px;
  background: var(--color-primary); color: #fff; font-size: 12px; font-weight: 600;
}

.p-av {
  width: 26px; height: 26px; border-radius: 50%; background: var(--color-primary-soft);
  color: var(--color-primary-active); display: inline-flex; align-items: center; justify-content: center;
  font-size: 12px; font-weight: 700;
}
.pm-row { display: flex; gap: 10px; align-items: flex-start; }
.pm-text {
  flex: 1; font-size: 13px; line-height: 1.55; word-break: break-word;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.pm-thumb { width: 64px; height: 64px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.pm-foot { display: flex; gap: 16px; font-size: 11px; margin-top: 8px; }
</style>
