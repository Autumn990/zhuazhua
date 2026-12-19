<template>
  <div class="cp-mask" @click.self="$emit('close')">
    <div class="cp-sheet" role="dialog" aria-label="选择城市">
      <div class="cp-head">
        <span class="cp-title">选择城市</span>
        <span class="cp-cur">当前：{{ active || '未选择' }}</span>
        <button class="cp-close" aria-label="关闭" @click="$emit('close')">✕</button>
      </div>
      <div class="cp-body">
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
          <div class="cp-cities-title">{{ province }}</div>
          <div class="cp-grid">
            <button
              v-for="c in groupCities"
              :key="c"
              class="cp-city"
              :class="{ active: c === active }"
              @click="pick(c)"
            >
              {{ c }}
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'

const props = defineProps({ city: { type: String, default: '' } })
const emit = defineEmits(['select', 'close'])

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

function pick(c) {
  emit('select', c)
}
</script>

<style scoped>
.cp-mask {
  position: absolute; inset: 0; z-index: 300;
  background: rgba(30, 27, 22, 0.45);
  display: flex; flex-direction: column; justify-content: flex-end;
}
.cp-sheet {
  background: #fff; border-radius: 20px 20px 0 0; overflow: hidden;
  max-height: 74%; display: flex; flex-direction: column;
  box-shadow: 0 -8px 28px rgba(57, 59, 56, 0.18);
}
.cp-head {
  display: flex; align-items: center; gap: 10px;
  padding: 14px 14px 10px; border-bottom: 1px solid var(--color-border-default);
  flex-shrink: 0;
}
.cp-title { font-size: 15px; font-weight: 700; }
.cp-cur { flex: 1; font-size: 12px; color: var(--color-primary-active); font-weight: 600; }
.cp-close {
  width: 26px; height: 26px; border-radius: 50%; border: none; cursor: pointer;
  background: var(--color-bg-subtle); color: var(--color-text-secondary); font-size: 12px; line-height: 1;
}
.cp-body { display: flex; min-height: 0; flex: 1; height: 380px; }
.cp-provinces {
  width: 96px; flex-shrink: 0; overflow-y: auto; background: var(--color-bg-subtle);
  padding: 8px 0; -webkit-overflow-scrolling: touch;
}
.cp-provinces::-webkit-scrollbar, .cp-cities::-webkit-scrollbar { width: 0; }
.cp-prov {
  display: block; width: 100%; border: none; background: transparent; cursor: pointer;
  text-align: left; padding: 9px 10px 9px 14px; font-size: 13px; color: var(--color-text-secondary);
  position: relative; white-space: nowrap;
}
.cp-prov.active {
  background: #fff; color: var(--color-primary-active); font-weight: 700;
}
.cp-prov.active::before {
  content: ''; position: absolute; left: 0; top: 20%; bottom: 20%;
  width: 3px; border-radius: 2px; background: var(--color-primary);
}
.cp-cities { flex: 1; min-width: 0; overflow-y: auto; padding: 10px 12px 16px; -webkit-overflow-scrolling: touch; }
.cp-cities-title { font-size: 12px; color: var(--color-text-muted); margin-bottom: 8px; }
.cp-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 8px; }
.cp-city {
  border: 1px solid var(--color-border-default); background: #fff; cursor: pointer;
  border-radius: 999px; padding: 7px 4px; font-size: 12px; color: var(--color-text-primary);
  white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
}
.cp-city.active {
  border-color: var(--color-primary); background: var(--color-primary-soft);
  color: var(--color-primary-active); font-weight: 700;
}
</style>
