<template>
  <div class="mp-page">
    <!-- M08 顶部补贴横幅 -->
    <div class="flash-banner">
      <div class="fb-title">冬季流浪动物<span>救助物资补贴</span></div>
      <span class="limit-pill">每人限购 1 份</span>
      <div class="sum-row">
        <span class="sum-chip wait">待开始 {{ waitCount }} 场</span>
        <span class="sum-chip live">进行中 {{ liveCount }} 场</span>
      </div>
    </div>

    <div class="cat-row">
      <button v-for="c in catOptions" :key="c" class="cat-pill" :class="{ active: cat === c }" @click="cat = c">
        {{ c }}
      </button>
    </div>

    <div v-if="filtered.length">
      <router-link v-for="a in filtered" :key="a.id" :to="`/pages/flash/detail?id=${a.id}`" class="mp-card act-item" style="display:flex">
        <img :src="a.cover || '/static/prod/food.jpg'" class="act-img" :alt="a.title" />
        <div class="act-right">
          <div class="act-head">
            <div class="act-title">{{ a.title }}</div>
            <span class="phase-tag" :class="livePhase(a)">{{ phaseText(a) }}</span>
          </div>
          <div class="cd-line" :class="livePhase(a)">
            <template v-if="livePhase(a) === 'NOT_STARTED'">距开始 <b class="num">{{ remainText(a) }}</b></template>
            <template v-else-if="livePhase(a) === 'ONGOING'">距结束 <b class="num">{{ remainText(a) }}</b></template>
            <template v-else>{{ phaseText(a) }}</template>
            <span class="limit-tag">限购 {{ a.limitPerUser }} 份</span>
          </div>
          <div class="prog-row">
            <div class="prog-bar"><div class="prog-fill" :style="{ width: pct(a) + '%' }"></div></div>
            <span class="muted" style="font-size:10px">剩 {{ a.remainStock }}/{{ a.totalStock }}</span>
          </div>
          <div class="row-between" style="margin-top:6px">
            <div>
              <span class="muted num" style="font-size:11px;text-decoration:line-through">¥{{ Number(a.originalPrice || 0).toFixed(0) }}</span>
              <span class="num" style="font-size:18px;font-weight:800;color:var(--color-primary);margin-left:4px">¥{{ Number(a.flashPrice || 0).toFixed(1) }}</span>
            </div>
            <span class="grab-btn" :class="{ disabled: livePhase(a) !== 'ONGOING' }">{{ btnText(a) }}</span>
          </div>
        </div>
      </router-link>
    </div>
    <div v-else class="empty">暂无抢购活动</div>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import http from '@/utils/request'
import { formatRemain, useNow } from '@/utils/countdown'

const activities = ref([])
const cat = ref('全部')
const now = useNow()
let refreshTimer = null
let refreshing = false

const PHASE_ORDER = { NOT_STARTED: 0, ONGOING: 1, NOT_WARMED: 2, SOLD_OUT: 3, ENDED: 4, CLOSED: 5 }
const PHASE_TEXT = { NOT_STARTED: '待开始', ONGOING: '进行中', NOT_WARMED: '暂不可抢', SOLD_OUT: '已售罄', ENDED: '已结束', CLOSED: '已关闭' }

/** 服务端阶段决定是否具备抢购资格；客户端时钟只允许将进行中状态终结，不能自行开放活动。 */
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
const catOptions = computed(() => {
  const set = new Set(['宠物粮', '驱虫药', '保暖窝'])
  activities.value.forEach((a) => { if (a.category) set.add(a.category) })
  return ['全部', ...set]
})
const filtered = computed(() => cat.value === '全部' ? sorted.value : sorted.value.filter((a) => (a.category ? a.category === cat.value : (a.title + a.productName).includes(cat.value.slice(0, 2)))))
const waitCount = computed(() => sorted.value.filter((a) => livePhase(a) === 'NOT_STARTED').length)
const liveCount = computed(() => sorted.value.filter((a) => livePhase(a) === 'ONGOING').length)
const pct = (a) => (!a.totalStock ? 0 : Math.min(100, Math.round(((a.totalStock - a.remainStock) / a.totalStock) * 100)))

async function refreshActivities() {
  if (refreshing || document.hidden) return
  refreshing = true
  try { activities.value = (await http.get('/api/mall/activities')) || [] } catch { /* retain last known server phase during transient network errors */ }
  finally { refreshing = false }
}

onMounted(async () => {
  activities.value = (await http.get('/api/mall/activities')) || []
  refreshTimer = setInterval(refreshActivities, 15000)
})
onBeforeUnmount(() => clearInterval(refreshTimer))
</script>

<style scoped>
.flash-banner {
  padding: 16px; border-radius: 18px; margin-bottom: 12px;
  background: linear-gradient(125deg, #FCE9D7 0%, #FFF4E8 100%);
  border: 1px solid #f4d6b8;
}
.fb-title { font-size: 18px; font-weight: 800; color: var(--color-brand-green); margin-bottom: 8px; }
.fb-title span { color: var(--color-primary); }
.limit-pill {
  display: inline-block; padding: 3px 10px; border-radius: 999px;
  background: var(--color-brand-green); color: #fff; font-size: 11px; font-weight: 600;
}
.sum-row { display: flex; gap: 8px; margin-top: 10px; }
.sum-chip { font-size: 11px; padding: 3px 10px; border-radius: 999px; font-weight: 600; }
.sum-chip.wait { background: #FFF1E0; color: #B25A14; }
.sum-chip.live { background: #E8F3EC; color: #3F6F4C; }
.cat-row { display: flex; gap: 8px; margin-bottom: 12px; }
.cat-pill {
  padding: 5px 14px; border-radius: 999px; border: 1px solid var(--color-border-default);
  background: #fff; font-size: 12px; color: var(--color-text-secondary); cursor: pointer;
}
.cat-pill.active { background: var(--color-brand-green); color: #fff; border-color: var(--color-brand-green); font-weight: 600; }
.act-item { gap: 12px; align-items: center; padding: 12px; }
.act-img { width: 88px; height: 88px; border-radius: 12px; object-fit: cover; flex-shrink: 0; }
.act-right { flex: 1; min-width: 0; }
.act-head { display: flex; align-items: center; gap: 6px; }
.act-title {
  flex: 1; min-width: 0; font-weight: 700; font-size: 14px;
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.phase-tag { flex-shrink: 0; font-size: 10px; padding: 2px 7px; border-radius: 999px; font-weight: 600; }
.phase-tag.NOT_STARTED { background: #FFF1E0; color: #B25A14; }
.phase-tag.ONGOING { background: #E8F3EC; color: #3F6F4C; }
.phase-tag.NOT_WARMED, .phase-tag.SOLD_OUT, .phase-tag.ENDED, .phase-tag.CLOSED { background: #F1F1EF; color: #8A8F89; }
.cd-line { display: flex; align-items: center; gap: 5px; margin-top: 4px; font-size: 11px; color: var(--color-text-secondary); }
.cd-line b { font-weight: 700; letter-spacing: .3px; }
.cd-line.NOT_STARTED b { color: #B25A14; }
.cd-line.ONGOING b { color: var(--color-primary); }
.limit-tag {
  margin-left: auto; flex-shrink: 0; font-size: 10px; padding: 1px 6px; border-radius: 6px;
  background: var(--color-primary-soft); color: var(--color-primary-active);
}
.prog-row { display: flex; align-items: center; gap: 6px; margin-top: 6px; }
.prog-bar { flex: 1; height: 6px; border-radius: 999px; background: var(--color-bg-subtle); overflow: hidden; }
.prog-fill { height: 100%; background: var(--color-primary); }
.grab-btn {
  padding: 5px 14px; border-radius: 999px; background: var(--color-primary);
  color: #fff; font-size: 12px; font-weight: 600;
}
.grab-btn.disabled { background: #D8D5CF; color: #fff; }
</style>
