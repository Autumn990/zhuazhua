import { ref } from 'vue'
import { ALL_CITIES, normalizeCity } from './cities'

const KEY = 'zz_mp_city'

function readUserCity() {
  try {
    return normalizeCity(JSON.parse(localStorage.getItem('zz_mp_user') || 'null')?.city)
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

/** 当前选中的城市（全局响应式，顶栏/同城页/首页共用） */
export const currentCity = ref(initialCity())

/** 切换当前城市并持久化到本地，下次打开仍然生效 */
export function setCurrentCity(city) {
  const c = normalizeCity(city)
  if (!ALL_CITIES.includes(c)) return
  currentCity.value = c
  localStorage.setItem(KEY, c)
}

/** 用户资料里的城市变化时同步顶栏城市 */
export function syncCityFromUser(user) {
  const c = normalizeCity(user?.city)
  if (ALL_CITIES.includes(c)) {
    currentCity.value = c
    localStorage.setItem(KEY, c)
  }
}
