<template>
  <div class="cp-mask" @click.self="$emit('close')">
    <div class="cp-box" role="dialog" aria-label="选择城市">
      <div class="cp-head">
        <div>
          <div class="cp-title">选择城市</div>
          <div class="cp-cur">当前：{{ active || '未选择' }} · 覆盖全国 31 个省级地区 / {{ total }} 个城市</div>
        </div>
        <input v-model="kw" class="input cp-kw" placeholder="搜索城市名，如：成都" />
        <button class="cp-close" aria-label="关闭" @click="$emit('close')">✕</button>
      </div>

      <div v-if="kw.trim()" class="cp-search">
        <div v-if="matched.length" class="cp-grid">
          <button v-for="c in matched" :key="c" class="cp-city" :class="{ active: c === active }" @click="pick(c)">{{ c }}</button>
        </div>
        <div v-else class="muted" style="padding:30px 0;text-align:center">没有找到“{{ kw.trim() }}”对应的城市</div>
      </div>

      <div v-else class="cp-body">
        <div class="cp-provinces">
          <button
            v-for="g in CITY_GROUPS"
            :key="g.province"
            class="cp-prov"
            :class="{ active: g.province === province }"
            @click="province = g.province"
          >
            {{ g.province }}
          </button>
        </div>
        <div class="cp-cities">
          <div class="cp-cities-title">{{ province }} · {{ groupCities.length }} 个城市</div>
          <div class="cp-grid">
            <button v-for="c in groupCities" :key="c" class="cp-city" :class="{ active: c === active }" @click="pick(c)">{{ c }}</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'

const props = defineProps({ city: { type: String, default: '' } })
const emit = defineEmits(['select', 'close'])

const onKey = (e) => { if (e.key === 'Escape') emit('close') }
onMounted(() => { document.body.style.overflow = 'hidden'; window.addEventListener('keydown', onKey) })
onUnmounted(() => { document.body.style.overflow = ''; window.removeEventListener('keydown', onKey) })

const kw = ref('')
const total = ALL_CITIES.length
const active = computed(() => {
  const c = normalizeCity(props.city)
  return ALL_CITIES.includes(c) ? c : ''
})

function provinceOf(city) {
  if (!city) return CITY_GROUPS[0].province
  const g = CITY_GROUPS.find((x) => x.cities.includes(city))
  return g ? g.province : CITY_GROUPS[0].province
}

const province = ref(provinceOf(active.value))
const groupCities = computed(() => CITY_GROUPS.find((g) => g.province === province.value)?.cities || [])
const matched = computed(() => {
  const k = kw.value.trim()
  return k ? ALL_CITIES.filter((c) => c.includes(k)) : []
})

function pick(c) {
  emit('select', c)
}
</script>

<style scoped>
.cp-mask {
  position: fixed; inset: 0; z-index: var(--z-modal); background: rgba(30, 27, 22, 0.45);
  display: flex; align-items: center; justify-content: center; padding: 20px;
}
.cp-box {
  width: 100%; max-width: 640px; max-height: 84vh; background: #fff; border-radius: 18px;
  box-shadow: 0 18px 48px rgba(57, 59, 56, 0.24); display: flex; flex-direction: column; overflow: hidden;
}
.cp-head { display: flex; align-items: center; gap: 14px; padding: 16px 18px; border-bottom: 1px solid var(--color-border-default); }
.cp-title { font-size: 16px; font-weight: 700; }
.cp-cur { font-size: 12px; color: var(--color-primary-active); margin-top: 2px; }
.cp-kw { width: 180px; padding: 6px 10px; font-size: 13px; margin-left: auto; }
.cp-close {
  width: 28px; height: 28px; border-radius: 50%; border: none; cursor: pointer;
  background: var(--color-bg-subtle); color: var(--color-text-secondary); font-size: 12px; flex-shrink: 0;
}
.cp-body { display: flex; min-height: 0; flex: 1; height: 380px; }
.cp-provinces { width: 110px; flex-shrink: 0; overflow-y: auto; background: var(--color-bg-subtle); padding: 8px 0; }
.cp-prov {
  display: block; width: 100%; border: none; background: transparent; cursor: pointer; text-align: left;
  padding: 8px 10px 8px 14px; font-size: 13px; color: var(--color-text-secondary); position: relative;
}
.cp-prov:hover { color: var(--color-primary-active); }
.cp-prov.active { background: #fff; color: var(--color-primary-active); font-weight: 700; }
.cp-prov.active::before { content: ''; position: absolute; left: 0; top: 20%; bottom: 20%; width: 3px; border-radius: 2px; background: var(--color-primary); }
.cp-cities { flex: 1; min-width: 0; overflow-y: auto; padding: 12px 16px 18px; }
.cp-cities-title { font-size: 12px; color: var(--color-text-muted); margin-bottom: 10px; }
.cp-search { padding: 16px 18px 20px; max-height: 380px; overflow-y: auto; }
.cp-grid { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 8px; }
.cp-city {
  border: 1px solid var(--color-border-default); background: #fff; cursor: pointer; border-radius: var(--radius-pill);
  padding: 7px 4px; font-size: 13px; color: var(--color-text-primary); white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.cp-city:hover { border-color: var(--color-primary); color: var(--color-primary); }
.cp-city.active { border-color: var(--color-primary); background: var(--color-primary-soft); color: var(--color-primary-active); font-weight: 700; }
@media (max-width: 640px) {
  .cp-kw { display: none; }
  .cp-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); }
}
</style>
