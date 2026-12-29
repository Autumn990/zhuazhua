<template>
  <div class="mp-page">
    <div class="mp-card sign-hero">
      <div style="display:flex;align-items:center;justify-content:center;gap:8px;margin-bottom:8px">
        <BrandLogo :size="32" />
        <strong>爪爪星球</strong>
      </div>
      <div class="big-days">已连续签到 <span class="num">{{ info?.continuousDays || 0 }}</span> 天</div>
      <div class="muted" style="font-size:12px;margin-bottom:14px">当前积分：<strong class="num">{{ info?.points || 0 }}</strong> · 坚持签到助力流浪动物公益能量</div>
      <button class="mp-btn mp-btn-primary" :disabled="info?.signedToday || signing" @click="doSign">
        {{ info?.signedToday ? '✓ 今日已签到' : (signing ? '签到中...' : '今日立即签到 · 领积分') }}
      </button>
      <div class="milestones">
        <div v-for="m in [3, 7, 14, 21]" :key="m" class="ms-item" :class="{ done: (info?.continuousDays || 0) >= m }">
          <span>{{ (info?.continuousDays || 0) >= m ? '✓' : '·' }}</span>
          <small>连签{{ m }}天</small>
        </div>
      </div>
    </div>

    <div class="mp-card">
      <div class="row-between" style="margin-bottom:12px">
        <strong>📅 {{ year }}年{{ month }}月</strong>
        <span class="muted" style="font-size:11px">已签 {{ info?.monthSignedDays?.length || 0 }} 天</span>
      </div>
      <div class="cal-head"><span v-for="w in ['一','二','三','四','五','六','日']" :key="w">{{ w }}</span></div>
      <div class="cal-grid">
        <span v-for="b in leadingBlanks" :key="'b'+b"></span>
        <span v-for="d in daysInMonth" :key="d" class="cal-day" :class="{ signed: signedSet.has(d), today: d === todayDate }">
          {{ d }}
        </span>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import BrandLogo from '@/components/BrandLogo.vue'
import http, { toast } from '@/utils/request'

const info = ref(null)
const signing = ref(false)
const now = new Date()
const year = now.getFullYear()
const month = now.getMonth() + 1
const todayDate = now.getDate()
const daysInMonth = new Date(year, month, 0).getDate()
const firstDow = new Date(year, month - 1, 1).getDay()
const leadingBlanks = (firstDow + 6) % 7
const signedSet = computed(() => new Set(info.value?.monthSignedDays || []))

onMounted(async () => { info.value = await http.get('/api/user/sign/info') })
async function doSign() {
  if (signing.value || info.value?.signedToday) return
  signing.value = true
  try {
    info.value = await http.post('/api/user/sign')
    toast(`签到成功，+${info.value.pointsGain} 积分`)
  } finally {
    signing.value = false
  }
}
</script>

<style scoped>
.sign-hero { text-align: center; background: linear-gradient(180deg, #FFF3E5 0%, #FFFFFF 100%); }
.big-days { font-size: 20px; font-weight: 800; margin-bottom: 4px; }
.big-days span { font-size: 32px; color: var(--color-primary); margin: 0 3px; }
.milestones { display: grid; grid-template-columns: repeat(4, 1fr); margin-top: 14px; font-size: 11px; color: var(--color-text-muted); }
.ms-item { display: flex; flex-direction: column; align-items: center; gap: 3px; }
.ms-item span { width: 22px; height: 22px; border-radius: 50%; background: #EFECE7; display: flex; align-items: center; justify-content: center; font-weight: 700; }
.ms-item.done { color: var(--color-brand-green); }
.ms-item.done span { background: var(--color-brand-green); color: #fff; }
.cal-head, .cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; gap: 6px; }
.cal-head { font-size: 12px; color: var(--color-text-muted); margin-bottom: 8px; }
.cal-day { height: 34px; display: flex; align-items: center; justify-content: center; border-radius: 50%; font-size: 13px; }
.cal-day.signed { background: var(--color-brand-green); color: #fff; font-weight: 600; }
.cal-day.today:not(.signed) { border: 2px solid var(--color-primary); color: var(--color-primary); font-weight: 700; }
</style>
