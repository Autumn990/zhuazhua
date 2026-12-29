<template>
  <div class="mp-page">
    <div class="kw-row">
      <input
        v-model="keyword"
        class="mp-input kw-input"
        type="search"
        placeholder="按名字搜索宠物..."
        enterkeyhint="search"
        @keyup.enter="onSearch"
        @input="onInput"
      />
      <button type="button" class="kw-btn" :disabled="loading" @click="onSearch">搜索</button>
    </div>

    <div class="pub-entry">
      <div class="pub-entry-txt">
        <strong>家里有毛孩子找新家？</strong>
        <span class="muted">发布送养 · 管理员审核通过后公开展示</span>
      </div>
      <router-link to="/pages/pet/publish" class="pub-entry-btn">＋ 发布送养</router-link>
    </div>

    <!-- M03 顶部大胶囊分类 -->
    <div class="big-tabs">
      <button v-for="s in [{ v: '', l: '全部' }, { v: '猫', l: '🐱 猫咪' }, { v: '狗', l: '🐶 狗狗' }, { v: '其他', l: '🐾 其他' }]" :key="s.v"
              class="btab" :class="{ active: species === s.v }" @click="species = s.v; load(1)">
        {{ s.l }}
      </button>
    </div>

    <!-- M03 筛选条 -->
    <div class="filter-chips">
      <button class="fchip" :class="{ active: neutered === 1 }" @click="neutered = neutered === 1 ? undefined : 1; load(1)">✓ 已绝育</button>
      <button class="fchip" :class="{ active: vaccinated === 1 }" @click="vaccinated = vaccinated === 1 ? undefined : 1; load(1)">✓ 已免疫</button>
      <button class="fchip" :class="{ active: gender === 1 }" @click="gender = gender === 1 ? undefined : 1; load(1)">♂ 男孩</button>
      <button class="fchip" :class="{ active: gender === 2 }" @click="gender = gender === 2 ? undefined : 2; load(1)">♀ 女孩</button>
    </div>

    <div v-if="searchTip" class="kw-tip">搜索「{{ searchTip }}」· 共找到 {{ total }} 只</div>

    <div v-if="list.length" class="pet-2col">
      <router-link v-for="p in list" :key="p.id" :to="`/pages/pet/detail?id=${p.id}`" class="pet-card">
        <div class="pm-pic-wrap">
          <img :src="p.cover || '/static/pet/orange.jpg'" class="pm-pic" :alt="p.name" loading="lazy" @error="onImgErr" />
        </div>
        <div class="pet-body">
          <div class="row-between">
            <strong style="font-size:15px">{{ p.name }} <span v-if="p.gender === 1 || p.gender === 2" :style="{ color: p.gender === 1 ? '#4A7FA8' : '#E06C9F', fontSize: '13px' }">{{ p.gender === 1 ? '♂' : '♀' }}</span></strong>
            <span class="dist-pill">{{ p.ageMonth ?? '-' }}月</span>
          </div>
          <div class="muted" style="font-size:11px;margin:2px 0 6px">{{ p.breed || p.species }} · {{ genderText(p.gender) }}</div>
          <div class="tag-row">
            <span v-if="p.neutered" class="soft-g">已绝育</span>
            <span v-if="p.vaccinated" class="soft-g">已接种</span>
          </div>
          <div class="row-between" style="margin-top:auto;padding-top:6px">
            <span class="muted" style="font-size:10px">📍 {{ p.shelterName || '公益救助站' }}</span>
            <span style="color:#C7C2BA;font-size:14px">♡</span>
          </div>
        </div>
      </router-link>
    </div>
    <div v-else class="empty">{{ loading ? '搜索中...' : (searchTip ? `没有找到名字包含「${searchTip}」的宠物` : '暂无符合条件的宠物') }}</div>
    <div v-if="hasMore" style="text-align:center;margin:12px 0 4px">
      <button class="mp-btn mp-btn-outline mp-btn-sm" :disabled="loading" @click="load(page + 1)">
        {{ loading ? '加载中...' : '加载更多' }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import http from '@/utils/request'

const species = ref('')
const gender = ref(undefined)
const neutered = ref(undefined)
const vaccinated = ref(undefined)
const keyword = ref('')
const list = ref([])
const total = ref(0)
const page = ref(1)
const pageSize = 20
const loading = ref(false)
const searchTip = ref('')
let reqSeq = 0
let inputTimer = null

const hasMore = computed(() => list.value.length < total.value)
const genderText = (g) => (g === 1 ? '男孩' : g === 2 ? '女孩' : '未知')

function onImgErr(e) {
  if (e.target && !e.target.dataset.fb) {
    e.target.dataset.fb = '1'
    e.target.src = '/static/pet/orange.jpg'
  }
}

async function load(p = 1) {
  const kw = keyword.value.trim()
  const seq = ++reqSeq
  loading.value = true
  try {
    const res = await http.get('/api/pets', {
      params: {
        species: species.value || undefined, gender: gender.value, neutered: neutered.value,
        vaccinated: vaccinated.value, keyword: kw || undefined, page: p, pageSize,
      },
    })
    if (seq !== reqSeq) return // 丢弃过期响应，避免连续输入时结果错乱
    const rows = res.list || []
    page.value = p
    list.value = p === 1 ? rows : [...list.value, ...rows]
    total.value = res.total || 0
    searchTip.value = kw
  } catch (e) {
    if (seq === reqSeq && p === 1) { list.value = []; total.value = 0 }
  } finally {
    if (seq === reqSeq) loading.value = false
  }
}

/** 点击「搜索」或回车：立即按当前关键词搜索 */
function onSearch() {
  clearTimeout(inputTimer)
  keyword.value = keyword.value.trim()
  load(1)
}

/** 输入时做 350ms 防抖实时搜索；清空输入框立即恢复全部 */
function onInput() {
  clearTimeout(inputTimer)
  if (!keyword.value.trim()) { searchTip.value = ''; load(1); return }
  inputTimer = setTimeout(() => load(1), 350)
}

onMounted(() => load(1))
onUnmounted(() => clearTimeout(inputTimer))
</script>

<style scoped>
.kw-row { display: flex; gap: 8px; align-items: center; margin-bottom: 10px; }
.pub-entry {
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  padding: 10px 12px; margin-bottom: 10px; border-radius: 14px;
  background: linear-gradient(90deg, #FFF3E6, #FFF9F2); border: 1px solid #f4d9b8;
}
.pub-entry-txt { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.pub-entry-txt strong { font-size: 13px; color: #8a5a20; }
.pub-entry-txt .muted { font-size: 11px; }
.pub-entry-btn {
  flex: 0 0 auto; padding: 7px 12px; border-radius: 999px; background: var(--color-primary); color: #fff;
  font-size: 12px; font-weight: 600; white-space: nowrap; box-shadow: var(--shadow-primary-btn);
}
.kw-input { flex: 1; min-width: 0; height: 40px; border-radius: 12px; }
.kw-btn {
  flex: 0 0 auto; height: 40px; padding: 0 18px; border: none; border-radius: 12px;
  background: var(--color-primary); color: #fff; font-size: 14px; font-weight: 600;
  white-space: nowrap; cursor: pointer; box-shadow: var(--shadow-primary-btn);
}
.kw-btn:disabled { opacity: 0.6; }
.kw-tip { font-size: 11px; color: var(--color-text-muted); margin: -2px 0 8px 2px; }
.big-tabs { display: grid; grid-template-columns: repeat(4, 1fr); gap: 6px; margin-bottom: 10px; }
.btab {
  height: 36px; border-radius: 999px; border: none; background: #FCE9D7;
  color: var(--color-text-primary); font-weight: 600; font-size: 13px; cursor: pointer;
}
.btab.active { background: var(--color-primary); color: #fff; box-shadow: var(--shadow-primary-btn); }
.filter-chips { display: flex; gap: 6px; margin-bottom: 12px; flex-wrap: wrap; }
.fchip {
  padding: 4px 10px; border-radius: 999px; border: 1px solid var(--color-border-strong);
  background: #fff; font-size: 11px; color: var(--color-text-secondary); cursor: pointer;
}
.fchip.active { background: #FCE9D7; border-color: var(--color-primary); color: #C97024; font-weight: 600; }
.pet-2col { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; align-items: stretch; }
.pet-card { display: flex; flex-direction: column; background: #fff; border-radius: 16px; overflow: hidden; border: 1px solid var(--color-border-default); box-shadow: var(--shadow-sm); }
.pm-pic-wrap { height: 122px; flex-shrink: 0; }
.pm-pic { width: 100%; height: 100%; object-fit: cover; object-position: center 22%; display: block; }
.pet-body { padding: 10px; flex: 1; display: flex; flex-direction: column; }
.dist-pill { font-size: 10px; padding: 1px 7px; border-radius: 999px; border: 1px solid var(--color-border-default); color: var(--color-text-secondary); }
.tag-row { display: flex; gap: 4px; flex-wrap: wrap; }
.soft-g { font-size: 10px; padding: 2px 6px; border-radius: 6px; background: #EAF2EC; color: #4E7D5B; }
</style>
