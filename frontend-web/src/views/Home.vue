<template>
  <div class="container">
    <section class="hero card">
      <div class="hero-left">
        <span class="tag tag-orange">爪爪星球 · 温暖领养平台</span>
        <h1>让每一份相遇，<br />都成为温暖的开始。</h1>
        <p class="secondary">真实认证流浪动物领养与救助平台 · 守护每一个毛孩子</p>
        <div class="hero-actions">
          <router-link to="/pets" class="btn btn-primary">寻找待领养宠物</router-link>
          <router-link to="/mall" class="btn btn-outline">了解公益救助</router-link>
          <router-link to="/supplies" class="btn btn-soft">🛍️ 宠物用品商城</router-link>
        </div>
      </div>
      <div class="hero-right">
        <img src="/static/hero-pets.jpg" class="hero-photo" alt="爪爪星球" />
      </div>
    </section>

    <div class="section-head">
      <div class="section-title">{{ currentCity }} · 同城待领养推荐 <span class="tag tag-orange">给流浪动物一个家</span></div>
      <router-link to="/pets" class="muted">查看更多 →</router-link>
    </div>
    <div v-if="pets.length" class="pet-4col">
      <router-link v-for="p in pets.slice(0, 4)" :key="p.id" :to="`/pets/${p.id}`" class="card pet-mini">
        <div class="pm-top">
          <img :src="p.cover || '/static/pet/orange.jpg'" class="pm-img" :alt="p.name" loading="lazy" @error="onImgErr($event, '/static/pet/orange.jpg')" />
          <div class="pm-meta">
            <strong>{{ p.name }}</strong>
            <div class="muted" style="font-size:12px">{{ p.ageMonth }}月 · {{ p.species }} · {{ p.neutered ? '已绝育' : '待绝育' }}</div>
          </div>
        </div>
        <div class="pm-tags">
          <span v-if="p.neutered" class="tag tag-green">已绝育</span>
          <span v-if="p.vaccinated" class="tag tag-orange">已免疫</span>
          <span v-if="p.personality" class="tag">{{ p.personality }}</span>
        </div>
        <div class="pm-foot">
          <span class="muted" style="font-size:12px">{{ p.shelterName || '公益救助站' }} · 待领养</span>
          <span class="btn btn-soft btn-sm">申请领养</span>
        </div>
      </router-link>
    </div>

    <div
      v-if="currentAct"
      class="flash-carousel"
      @mouseenter="hoverPause = true"
      @mouseleave="hoverPause = false"
    >
      <div class="fc-top">
        <span class="fc-badge">🔥 公益限时抢购</span>
        <span class="fc-sub">每人限购 1 份 · 剩 {{ currentAct.remainStock }} 份</span>
        <span v-if="hasTarget" class="cd-lbl">距结束 <strong>{{ countdownText }}</strong></span>
        <span v-if="displayActs.length > 1" class="fc-pager num">{{ actIdx + 1 }} / {{ displayActs.length }}</span>
        <router-link to="/mall" class="muted fc-more" @click.stop>全部活动 →</router-link>
      </div>
      <div class="fc-body" @click="goDetail">
        <transition name="fc-fade" mode="out-in">
          <div :key="currentAct.id" class="fc-slide">
            <img :src="currentAct.cover || '/static/prod/food.jpg'" class="fc-thumb" alt="物资" loading="lazy" @error="onImgErr($event, '/static/prod/food.jpg')" />
            <div class="fc-info">
              <div class="fc-name">{{ currentAct.title }}</div>
              <div class="fc-meta">
                <span class="fc-price num">¥{{ Number(currentAct.flashPrice || 0).toFixed(1) }}</span>
                <span class="fc-orig num">¥{{ Number(currentAct.originalPrice || 0).toFixed(2) }}</span>
                <span v-if="currentAct.city" class="fc-city">{{ currentAct.city }}站</span>
                <span v-if="currentAct.shelterName" class="muted" style="font-size:12px">{{ currentAct.shelterName }}</span>
              </div>
              <div class="muted" style="font-size:12px">爱心筹粮 · 收益全额用于流浪动物救助</div>
            </div>
            <span class="btn btn-primary btn-sm">去抢购 →</span>
          </div>
        </transition>
      </div>
      <div v-if="displayActs.length > 1" class="fc-foot">
        <button class="fc-arrow" aria-label="上一个" @click.stop="prevAct">‹</button>
        <div class="fc-dots">
          <span
            v-for="(a, i) in displayActs"
            :key="a.id"
            class="fc-dot"
            :class="{ active: i === actIdx }"
            @click.stop="goAct(i)"
          ></span>
        </div>
        <button class="fc-arrow" aria-label="下一个" @click.stop="nextAct">›</button>
      </div>
    </div>

    <div class="section-head">
      <div class="section-title">同城热门社区动态</div>
      <div style="display:flex;gap:10px;align-items:center">
        <router-link to="/community" class="btn btn-outline btn-sm">发布动态 +</router-link>
        <router-link to="/community" class="muted" style="font-size:13px">查看全部 →</router-link>
      </div>
    </div>
    <div v-if="posts.length" class="post-grid">
      <router-link v-for="post in posts.slice(0, 3)" :key="post.id" :to="`/community/${post.id}`" class="card post-card">
        <img v-if="post.cover || (post.images && post.images.length)" :src="post.cover || post.images[0]" class="pc-img" alt="动态封面" loading="lazy" @error="onImgErr($event, '/static/pet/orange.jpg')" />
        <div class="post-content">{{ excerpt(post.content, 80) }}</div>
        <div class="post-foot">
          <span class="muted">{{ post.nickname || '爪友' }}</span>
          <span class="secondary">❤️ {{ post.likeCount }} · 💬 {{ post.commentCount }}</span>
        </div>
      </router-link>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import http from '@/api/http'
import { useFlashCountdown } from '@/utils/countdown'
import { excerpt } from '@/utils/text'
import { currentCity } from '@/utils/city'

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
const hoverPause = ref(false)
const currentAct = computed(() => displayActs.value[actIdx.value] || displayActs.value[0] || null)
const { text: countdownText, hasTarget } = useFlashCountdown(displayActs)

let carouselTimer = null
function restartCarousel() {
  if (carouselTimer) clearInterval(carouselTimer)
  carouselTimer = null
  if (displayActs.value.length > 1) {
    carouselTimer = setInterval(() => {
      if (!hoverPause.value) actIdx.value = (actIdx.value + 1) % displayActs.value.length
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
  if (currentAct.value) router.push(`/mall/activities/${currentAct.value.id}`)
}

watch(displayActs, () => {
  if (actIdx.value >= displayActs.value.length) actIdx.value = 0
  restartCarousel()
}, { immediate: true })

function onImgErr(e, fallback) {
  if (e.target && !e.target.dataset.fb) {
    e.target.dataset.fb = '1'
    e.target.src = fallback
  }
}

async function loadHome() {
  try {
    const data = await http.get('/api/home', { params: { city: currentCity.value } })
    pets.value = data.pets || []
    posts.value = data.posts || []
    let acts = data.activities || []
    // 当前城市没有可参与的抢购活动时，仅回退拉取活动列表而非重拉整个首页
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
.hero {
  display: grid; grid-template-columns: 1.25fr 1fr; gap: 24px; padding: 36px 40px;
  background: linear-gradient(120deg, #FFFFFF 0%, #FCE9D7 100%); align-items: center;
}
.hero h1 { font-size: 38px; line-height: 1.2; margin: 14px 0 12px; color: var(--color-text-primary); }
.hero p { font-size: 15px; margin: 0 0 22px; }
.hero-actions { display: flex; gap: 12px; flex-wrap: wrap; }
.hero-photo { width: 100%; height: 240px; border-radius: var(--radius-xl); object-fit: cover; display: block; box-shadow: var(--shadow-md); }

.pet-4col { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 14px; }
.pet-mini { padding: 14px; display: flex; flex-direction: column; gap: 10px; transition: transform var(--transition-fast); }
.pet-mini:hover { transform: translateY(-2px); box-shadow: var(--shadow-md); }
.pm-top { display: flex; align-items: center; gap: 10px; }
.pm-img { width: 58px; height: 58px; border-radius: 12px; object-fit: cover; object-position: center 22%; flex-shrink: 0; }
.pm-meta strong { font-size: 16px; display: block; margin-bottom: 3px; }
.pm-tags { display: flex; gap: 5px; flex-wrap: wrap; min-height: 24px; }
.pm-foot { margin-top: auto; display: flex; justify-content: space-between; align-items: center; }

.flash-carousel {
  margin-top: 24px; border-radius: var(--radius-lg); overflow: hidden;
  background: linear-gradient(120deg, #FFF8EF 0%, #FCE9D7 100%);
  border: 1px solid #f4cfa9; box-shadow: var(--shadow-sm);
}
.fc-top {
  display: flex; align-items: center; gap: 10px; padding: 12px 22px 10px;
  border-bottom: 1px dashed #f0d6bb; font-size: 13px;
}
.fc-badge { font-size: 15px; font-weight: 700; color: var(--color-primary-active); }
.fc-sub { color: var(--color-text-secondary); }
.fc-pager { color: var(--color-text-muted); font-size: 12px; margin-left: auto; }
.fc-more { margin-left: auto; font-size: 13px; }
.fc-pager + .fc-more { margin-left: 0; }
.fc-body { padding: 14px 22px; cursor: pointer; transition: background .18s ease; }
.fc-body:hover { background: rgba(255, 255, 255, 0.45); }
.fc-slide { display: flex; align-items: center; gap: 16px; }
.fc-thumb {
  width: 76px; height: 76px; border-radius: 14px; object-fit: cover;
  flex-shrink: 0; background: #fff; border: 1px solid #f0dcc6;
}
.fc-info { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 5px; }
.fc-name { font-size: 17px; font-weight: 700; color: var(--color-text-primary); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.fc-meta { display: flex; align-items: baseline; gap: 8px; flex-wrap: wrap; }
.fc-price { font-size: 20px; font-weight: 800; color: var(--color-primary); }
.fc-orig { font-size: 12px; color: var(--color-text-muted); text-decoration: line-through; }
.fc-city {
  font-size: 11px; padding: 2px 8px; border-radius: 999px;
  background: var(--color-primary-soft); color: var(--color-primary-active); font-weight: 600;
}
.fc-foot { display: flex; align-items: center; justify-content: center; gap: 12px; padding: 0 22px 12px; }
.fc-arrow {
  width: 24px; height: 24px; border-radius: 50%; border: 1px solid #e9c9a6; background: #fff;
  color: var(--color-primary-active); font-size: 15px; line-height: 1; cursor: pointer;
  display: inline-flex; align-items: center; justify-content: center; padding: 0;
}
.fc-arrow:hover { background: var(--color-primary); border-color: var(--color-primary); color: #fff; }
.fc-dots { display: flex; align-items: center; gap: 6px; }
.fc-dot { width: 6px; height: 6px; border-radius: 99px; background: #E4C9AC; cursor: pointer; transition: width .22s ease, background .22s ease; }
.fc-dot.active { width: 20px; background: var(--color-primary); }
.fc-fade-enter-active, .fc-fade-leave-active { transition: opacity .2s ease; }
.fc-fade-enter-from, .fc-fade-leave-to { opacity: 0; }
.cd-lbl { font-size: 13px; color: var(--color-text-secondary); white-space: nowrap; }

.post-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px; }
.post-card { padding: 14px; display: flex; flex-direction: column; gap: 10px; }
.pc-img { width: 100%; height: 150px; border-radius: 10px; object-fit: cover; object-position: center 22%; }
.post-content {
  font-size: 14px; line-height: 1.6; flex: 1; word-break: break-word;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.post-foot { display: flex; justify-content: space-between; font-size: 12px; }
@media (max-width: 1024px) { .pet-4col { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 760px) { .hero, .post-grid { grid-template-columns: 1fr; } }
</style>
