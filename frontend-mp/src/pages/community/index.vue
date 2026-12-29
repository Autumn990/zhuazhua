<template>
  <div class="mp-page">
    <div class="tab-underline">
      <button v-for="t in [{ k: 'recommend', l: '推荐' }, { k: 'follow', l: '关注' }, { k: 'city', l: '同城' }]"
              :key="t.k" class="utab" :class="{ active: tab === t.k }" @click="switchTab(t.k)">
        {{ t.k === 'city' ? `${t.l} · ${city}` : t.l }}
      </button>
    </div>
    <div v-if="tab === 'city'" class="city-row">
      <span class="muted" style="font-size:12px">📍 选择城市</span>
      <select v-model="city" class="city-sel" aria-label="选择同城城市" @change="onCityChange">
        <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
          <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
        </optgroup>
      </select>
    </div>

    <div v-if="list.length">
      <div v-for="p in list" :key="p.id" class="mp-card post-card">
        <div class="row-between" style="margin-bottom:10px">
          <router-link :to="`/pages/user/home?id=${p.userId}`" style="display:flex;align-items:center;gap:8px">
            <span class="p-av">
              <img v-if="p.avatar" :src="p.avatar" class="p-av-img" :alt="p.nickname || '爪友'" @error="(e) => e.target.style.display='none'" />
              <span v-else>{{ (p.nickname || '爪').slice(0, 1) }}</span>
            </span>
            <div>
              <strong style="font-size:14px">{{ p.nickname || '爪友' }}</strong>
              <div class="muted" style="font-size:11px">📍 {{ p.city || '同城' }}</div>
            </div>
          </router-link>
          <span v-if="!isSelf(p.userId)" class="follow-pill" @click="toggleFollow(p)">{{ p.followed ? '已关注' : '+ 关注' }}</span>
        </div>

        <router-link :to="`/pages/community/detail?id=${p.id}`" style="display:block">
          <div class="post-txt">
            {{ excerpt(p.content, 70) }}
            <span v-if="p.topic" style="color:var(--color-primary)"> #{{ p.topic }}</span>
          </div>
          <img v-if="p.cover || (p.images && p.images.length)" :src="p.cover || p.images[0]" class="post-img" alt="" loading="lazy" />
        </router-link>

        <div class="p-foot">
          <span class="f-act" @click="like(p)">{{ p.liked ? '🧡' : '🤍' }} 赞 {{ p.likeCount }}</span>
          <router-link :to="`/pages/community/detail?id=${p.id}`" class="f-act">💬 评论 {{ p.commentCount }}</router-link>
          <span class="f-act muted" @click="share(p)">↗ 分享</span>
        </div>
      </div>
      <div v-if="hasMore" style="text-align:center;margin:10px 0 4px">
        <button class="mp-btn mp-btn-outline mp-btn-sm" :disabled="loading" @click="load(page + 1)">
          {{ loading ? '加载中...' : '加载更多' }}
        </button>
      </div>
    </div>
    <div v-else class="empty">{{ loading ? '加载中...' : (tab === 'city' ? '该城市暂无动态，换个城市看看' : '暂无动态') }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import http, { getToken, getUser, toast } from '@/utils/request'
import { excerpt } from '@/utils/text'
import { CITY_GROUPS } from '@/utils/cities'
import { currentCity, setCurrentCity } from '@/utils/city'

const tab = ref('recommend')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const followingUid = ref(null)
const city = ref(currentCity.value)
const meId = computed(() => Number(getUser()?.userId || getUser()?.id || 0))
const isSelf = (uid) => meId.value > 0 && meId.value === Number(uid)
const hasMore = computed(() => list.value.length < total.value)

function switchTab(k) {
  tab.value = k
  if (k === 'city') city.value = currentCity.value
  load(1)
}
function onCityChange() {
  setCurrentCity(city.value)
  load(1)
}
watch(currentCity, (c) => {
  if (c !== city.value) {
    city.value = c
    if (tab.value === 'city') load(1)
  }
})

async function load(p = 1) {
  loading.value = true
  try {
    const params = { tab: tab.value, page: p, size }
    if (tab.value === 'city') params.city = city.value
    const res = await http.get('/api/posts', { params })
    const rows = res.list || []
    total.value = res.total || 0
    page.value = p
    list.value = p === 1 ? rows : [...list.value, ...rows]
  } finally {
    loading.value = false
  }
}
async function like(p) {
  if (!getToken()) return toast('请先登录')
  const res = await http.post(`/api/posts/${p.id}/like`)
  p.liked = res.liked
  p.likeCount = res.likeCount
}
async function toggleFollow(p) {
  if (!getToken()) return toast('请先登录')
  if (followingUid.value) return
  followingUid.value = p.userId
  try {
    if (p.followed) {
      await http.delete(`/api/follow/${p.userId}`)
      list.value.forEach((item) => { if (item.userId === p.userId) item.followed = false })
    } else {
      await http.post(`/api/follow/${p.userId}`)
      list.value.forEach((item) => { if (item.userId === p.userId) item.followed = true })
    }
  } finally {
    followingUid.value = null
  }
}
async function share(p) {
  const url = `${location.origin}/pages/community/detail?id=${p.id}`
  try {
    await navigator.clipboard.writeText(url)
    toast('已复制动态链接')
  } catch {
    toast('复制失败，请手动分享')
  }
}
onMounted(() => load(1))
</script>

<style scoped>
.post-txt {
  font-size: 14px; line-height: 1.65; margin-bottom: 8px; word-break: break-word;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.tab-underline {
  display: flex; justify-content: space-around; border-bottom: 1px solid var(--color-border-default);
  margin: -12px -14px 12px; padding: 0 12px; background: var(--color-bg-page);
}
.utab {
  border: none; background: transparent; padding: 10px 6px; font-size: 14px; color: var(--color-text-secondary);
  cursor: pointer; border-bottom: 2.5px solid transparent;
}
.utab.active { color: var(--color-text-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.city-row {
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
  background: #fff; border-radius: 12px; padding: 8px 12px; margin-bottom: 10px;
  border: 1px solid var(--color-border-default);
}
.city-sel {
  border: none; outline: none; background: transparent; text-align-last: right;
  color: var(--color-brand-green); font-size: 13px; font-weight: 600; max-width: 62%;
}
.p-av {
  width: 36px; height: 36px; border-radius: 50%; background: var(--color-primary-soft);
  color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700; overflow: hidden; flex-shrink: 0;
}
.p-av-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.follow-pill {
  padding: 4px 12px; border-radius: 999px; background: var(--color-brand-green);
  color: #fff; font-size: 12px; font-weight: 600; cursor: pointer;
}
.post-img { width: 100%; height: 170px; border-radius: 12px; object-fit: cover; margin-bottom: 8px; display: block; }
.p-foot {
  display: flex; justify-content: space-around; padding-top: 10px;
  border-top: 1px solid var(--color-border-default); font-size: 12px; color: var(--color-text-secondary);
}
.f-act { cursor: pointer; }
</style>
