<template>
  <div class="container">
    <div class="mall-banner">
      <div>
        <h1>冬季流浪动物救助物资 · 公益补贴限时抢购</h1>
        <p class="secondary" style="margin:6px 0 12px">汇聚暖心力量，助力流浪动物温暖过冬 · 每人限购 1 份</p>
        <div class="sum-row">
          <span class="sum-chip wait">待开始 {{ waitCount }} 场</span>
          <span class="sum-chip live">进行中 {{ liveCount }} 场</span>
        </div>
      </div>
      <img src="/static/hero-pets.jpg" class="mb-img" alt="" />
    </div>

    <div class="cat-bar">
      <button v-for="c in catOptions" :key="c" class="cat-pill" :class="{ active: cat === c }" @click="cat = c">
        {{ c }}
      </button>
    </div>

    <div v-if="loading" class="empty-box">正在加载公益抢购活动...</div>
    <div v-else-if="loadError" class="empty-box">
      <div style="margin-bottom:10px">{{ loadError }}</div>
      <button class="btn btn-primary btn-sm" @click="loadActivities">重新加载</button>
    </div>
    <div v-else-if="filtered.length" class="act-grid">
      <router-link v-for="a in filtered" :key="a.id" :to="`/mall/activities/${a.id}`" class="card act-card">
        <div class="act-cover">
          <span class="limit-badge">每人限购 {{ a.limitPerUser }} 份</span>
          <span class="cover-phase" :class="livePhase(a)">{{ phaseText(a) }}</span>
          <img :src="a.cover || '/static/prod/food.jpg'" :alt="a.title" class="cover-img" loading="lazy" @error="onImgErr" />
        </div>
        <div class="act-body">
          <div class="act-head">
            <strong>{{ a.title }}</strong>
          </div>
          <div class="cd-line" :class="livePhase(a)">
            <template v-if="livePhase(a) === 'NOT_STARTED'">距开始 <b class="num">{{ remainText(a) }}</b></template>
            <template v-else-if="livePhase(a) === 'ONGOING'">距结束 <b class="num">{{ remainText(a) }}</b></template>
            <template v-else>{{ phaseText(a) }}</template>
          </div>
          <div class="price-row">
            <span class="orig-price num">原价 ¥{{ Number(a.originalPrice || 0).toFixed(2) }}</span>
            <span class="flash-price num">公益价 ¥{{ Number(a.flashPrice || 0).toFixed(2) }}</span>
          </div>
          <div class="stock-row">
            <div class="stock-bar"><div class="stock-fill" :style="{ width: pct(a) + '%' }"></div></div>
            <span class="muted" style="font-size:11px">剩 {{ a.remainStock }}/{{ a.totalStock }}</span>
          </div>
          <span class="btn btn-primary btn-sm" :class="{ 'btn-disabled': livePhase(a) !== 'ONGOING' }" style="width:100%">{{ btnText(a) }}</span>
        </div>
      </router-link>
    </div>
    <div v-else class="empty-box">暂无抢购活动</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import http from '@/api/http'
import { formatRemain, useNow } from '@/utils/countdown'

const activities = ref([])
const cat = ref('全部物资')
const loading = ref(false)
const loadError = ref('')
const now = useNow()

function onImgErr(e) {
  if (e.target && !e.target.dataset.fb) {
    e.target.dataset.fb = '1'
    e.target.src = '/static/prod/food.jpg'
  }
}

const PHASE_ORDER = { NOT_STARTED: 0, ONGOING: 1, NOT_WARMED: 2, SOLD_OUT: 3, ENDED: 4, CLOSED: 5 }
const PHASE_TEXT = { NOT_STARTED: '待开始', ONGOING: '进行中', NOT_WARMED: '暂不可抢', SOLD_OUT: '已售罄', ENDED: '已结束', CLOSED: '已关闭' }

/** 仅允许服务端已开放(ONGOING)的活动随客户端时钟终结，绝不将 NOT_WARMED/DRAFT/CLOSED 改算为进行中。 */
function livePhase(a) {
  if (a.phase !== 'ONGOING') return a.phase
  const e = new Date(a.endTime).getTime()
  if (Number(a.remainStock) <= 0) return 'SOLD_OUT'
  if (Number.isFinite(e) && now.value >= e) return 'ENDED'
  return 'ONGOING'
}

/** 当前阶段对应的倒计时目标：待开始算到开始，进行中算到结束。 */
function remainMs(a) {
  const p = livePhase(a)
  if (p === 'NOT_STARTED') return new Date(a.startTime).getTime() - now.value
  if (p === 'ONGOING') return new Date(a.endTime).getTime() - now.value
  return 0
}
const remainText = (a) => formatRemain(remainMs(a)).text || '00:00:00'
const phaseText = (a) => PHASE_TEXT[livePhase(a)] || a.phase
const btnText = (a) => ({ ONGOING: '立即抢购', NOT_STARTED: '即将开始', NOT_WARMED: '暂不可抢', SOLD_OUT: '已售罄', ENDED: '已结束' }[livePhase(a)] || '查看详情')

/** 动态聚合分类选项 */
const catOptions = computed(() => {
  const set = new Set(['宠物粮', '驱虫药', '保暖窝'])
  activities.value.forEach((a) => { if (a.category) set.add(a.category) })
  return ['全部物资', ...set]
})

/** 排序：待开始置顶，其次进行中；同阶段内倒计时最快结束的排前面。 */
const sorted = computed(() => activities.value.slice().sort((x, y) => {
  const px = livePhase(x)
  const py = livePhase(y)
  if (px !== py) return (PHASE_ORDER[px] ?? 9) - (PHASE_ORDER[py] ?? 9)
  if (px === 'NOT_STARTED') return new Date(x.startTime) - new Date(y.startTime)
  if (px === 'ONGOING' || px === 'SOLD_OUT') return new Date(x.endTime) - new Date(y.endTime)
  if (px === 'ENDED') return new Date(y.endTime) - new Date(x.endTime)
  return 0
}))
const filtered = computed(() => cat.value === '全部物资' ? sorted.value : sorted.value.filter((a) => (a.category ? a.category === cat.value : (a.title + a.productName).includes(cat.value.slice(0, 2)))))
const waitCount = computed(() => sorted.value.filter((a) => livePhase(a) === 'NOT_STARTED').length)
const liveCount = computed(() => sorted.value.filter((a) => livePhase(a) === 'ONGOING').length)
const pct = (a) => (!a.totalStock ? 0 : Math.min(100, Math.round(((a.totalStock - a.remainStock) / a.totalStock) * 100)))

async function loadActivities() {
  loading.value = true
  loadError.value = ''
  try {
    activities.value = (await http.get('/api/mall/activities')) || []
  } catch (err) {
    loadError.value = err?.message || '活动列表加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

onMounted(loadActivities)
</script>

<style scoped>
.mall-banner {
  display: grid; grid-template-columns: 1.5fr 1fr; gap: 20px; align-items: center;
  padding: 24px 32px; border-radius: var(--radius-lg);
  background: linear-gradient(120deg, #FCE9D7 0%, #FFF4E8 100%); border: 1px solid #f4d6b8; margin-bottom: 18px;
}
.mall-banner h1 { margin: 0; font-size: 24px; }
.mb-img { width: 100%; height: 150px; object-fit: cover; border-radius: 14px; }
.sum-row { display: flex; gap: 8px; }
.sum-chip { font-size: 13px; padding: 4px 12px; border-radius: 999px; font-weight: 600; }
.sum-chip.wait { background: #FFF1E0; color: #B25A14; }
.sum-chip.live { background: #E8F3EC; color: #3F6F4C; }
.cat-bar { display: flex; gap: 8px; margin-bottom: 16px; }
.cat-pill { padding: 6px 16px; border-radius: 999px; border: 1px solid var(--color-border-default); background: #fff; cursor: pointer; font-size: 13px; color: var(--color-text-secondary); }
.cat-pill.active { background: var(--color-brand-green); color: #fff; border-color: var(--color-brand-green); font-weight: 600; }
.act-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 16px; }
.act-card { overflow: hidden; display: flex; flex-direction: column; transition: transform var(--transition-fast); }
.act-card:hover { transform: translateY(-2px); box-shadow: var(--shadow-md); }
.act-cover { position: relative; height: 165px; overflow: hidden; }
.cover-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.limit-badge { position: absolute; top: 10px; left: 10px; padding: 2px 9px; border-radius: 999px; background: var(--color-primary); color: #fff; font-size: 11px; font-weight: 600; }
.cover-phase { position: absolute; top: 10px; right: 10px; padding: 2px 9px; border-radius: 999px; font-size: 11px; font-weight: 600; background: rgba(255, 255, 255, .92); }
.cover-phase.NOT_STARTED { color: #B25A14; }
.cover-phase.ONGOING { color: #3F6F4C; }
.cover-phase.SOLD_OUT, .cover-phase.ENDED, .cover-phase.CLOSED { color: #8A8F89; }
.act-body { padding: 14px; display: flex; flex-direction: column; gap: 8px; flex: 1; }
.act-head strong { display: -webkit-box; -webkit-line-clamp: 1; -webkit-box-orient: vertical; overflow: hidden; }
.cd-line { display: flex; align-items: center; gap: 4px; font-size: 12px; color: var(--color-text-secondary); }
.cd-line b { font-weight: 700; letter-spacing: .3px; }
.cd-line.NOT_STARTED b { color: #B25A14; }
.cd-line.ONGOING b { color: var(--color-primary); }
.price-row { display: flex; align-items: baseline; justify-content: space-between; font-size: 12px; }
.orig-price { color: var(--color-text-muted); text-decoration: line-through; }
.flash-price { font-weight: 700; color: var(--color-primary); font-size: 14px; }
.stock-row { display: flex; align-items: center; gap: 6px; }
.stock-bar { flex: 1; height: 6px; border-radius: 999px; background: var(--color-bg-subtle); overflow: hidden; }
.stock-fill { height: 100%; background: var(--color-primary); }
.btn-disabled { background: #D8D5CF !important; border-color: #D8D5CF !important; color: #fff !important; cursor: default; }
@media (max-width: 1024px) { .act-grid { grid-template-columns: repeat(2, 1fr); } }
@media (max-width: 720px) { .mall-banner, .act-grid { grid-template-columns: 1fr; } }
</style>
