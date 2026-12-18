import { computed, onUnmounted, ref } from 'vue'

/**
 * 公益抢购倒计时：取进行中（含已售罄）活动里最早结束的一场，每秒刷新。
 * @param {import('vue').Ref<Array>} activities 活动列表
 */
export function useFlashCountdown(activities) {
  const now = ref(Date.now())

  const target = computed(() => {
    const list = Array.isArray(activities.value) ? activities.value : []
    const endTimes = list
      .filter((a) => a && (a.phase === 'ONGOING' || a.phase === 'SOLD_OUT') && a.endTime)
      .map((a) => new Date(a.endTime).getTime())
      .filter((t) => Number.isFinite(t) && t > now.value)
    return endTimes.length ? Math.min(...endTimes) : 0
  })

  const parts = computed(() => {
    const total = target.value ? Math.max(0, Math.floor((target.value - now.value) / 1000)) : 0
    const pad = (n) => String(n).padStart(2, '0')
    const d = Math.floor(total / 86400)
    const h = Math.floor((total % 86400) / 3600)
    const m = Math.floor((total % 3600) / 60)
    const s = total % 60
    return { hasTarget: target.value > 0, d, hh: pad(h), mm: pad(m), ss: pad(s) }
  })

  const text = computed(() => {
    if (!parts.value.hasTarget) return ''
    const hms = `${parts.value.hh}:${parts.value.mm}:${parts.value.ss}`
    return parts.value.d > 0 ? `${parts.value.d}天 ${hms}` : hms
  })

  const hasTarget = computed(() => parts.value.hasTarget)

  const timer = setInterval(() => { now.value = Date.now() }, 1000)
  onUnmounted(() => clearInterval(timer))

  return { parts, text, hasTarget }
}

/** 每秒刷新的当前时间戳，组件卸载时自动清理定时器。 */
export function useNow() {
  const now = ref(Date.now())
  const timer = setInterval(() => { now.value = Date.now() }, 1000)
  onUnmounted(() => clearInterval(timer))
  return now
}

/** 将剩余毫秒格式化为倒计时结构：{ total, d, hh, mm, ss, text }。 */
export function formatRemain(ms) {
  const total = Math.max(0, Math.floor(ms / 1000))
  const pad = (n) => String(n).padStart(2, '0')
  const d = Math.floor(total / 86400)
  const h = Math.floor((total % 86400) / 3600)
  const m = Math.floor((total % 3600) / 60)
  const s = total % 60
  const hms = `${pad(h)}:${pad(m)}:${pad(s)}`
  return { total, d, hh: pad(h), mm: pad(m), ss: pad(s), text: total > 0 ? (d > 0 ? `${d}天 ${hms}` : hms) : '' }
}
