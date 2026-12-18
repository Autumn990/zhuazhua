import { ref } from 'vue'
import { ALL_CITIES, normalizeCity } from './cities'

const KEY = 'zz_web_city'

function readUserCity() {
  try {
    return normalizeCity(JSON.parse(localStorage.getItem('zz_web_user') || 'null')?.city)
  } catch {
    return ''
  }
}

function initialCity() {
  const saved = normalizeCity(localStorage.getItem(KEY) || '')
  if (ALL_CITIES.includes(saved)) return saved
  const uc = readUserCity()
  return ALL_CITIES.includes(uc) ? uc : '上海'
}

/** 当前选中的城市（全局响应式，头部/首页/社区同城共用） */
export const currentCity = ref(initialCity())

export function setCurrentCity(city) {
  const c = normalizeCity(city)
  if (!ALL_CITIES.includes(c)) return
  currentCity.value = c
  localStorage.setItem(KEY, c)
}

/** 用户资料城市变化时同步头部城市 */
export function syncCityFromUser(user) {
  const c = normalizeCity(user?.city)
  if (ALL_CITIES.includes(c)) {
    currentCity.value = c
    localStorage.setItem(KEY, c)
  }
}
