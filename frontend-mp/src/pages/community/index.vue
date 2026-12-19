<template>
  <div class="mp-page">
    <div class="tab-underline">
      <button v-for="t in [{ k: 'recommend', l: '推荐' }, { k: 'follow', l: '关注' }, { k: 'city', l: '同城' }]"
              :key="t.k" class="utab" :class="{ active: tab === t.k }" @click="tab = t.k; load()">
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
            <span class="p-av">{{ (p.nickname || '爪').slice(0, 1) }}</span>
            <div>
              <strong style="font-size:14px">{{ p.nickname || '爪友' }}</strong>
              <div class="muted" style="font-size:11px">📍 {{ p.city || '上海市' }}</div>
            </div>
          </router-link>
          <span class="follow-pill" @click="toggleFollow(p)">{{ p.followed ? '已关注' : '+ 关注' }}</span>
        </div>

        <router-link :to="`/pages/community/detail?id=${p.id}`" style="display:block">
          <div class="post-txt">
            {{ excerpt(p.content, 70) }}
            <span v-if="p.topic" style="color:var(--color-primary)"> #{{ p.topic }}</span>
          </div>
          <img v-if="p.cover || (p.images && p.images.length)" :src="p.cover || p.images[0]" class="post-img" alt="" />
        </router-link>

        <div class="p-foot">
          <span class="f-act" @click="like(p)">{{ p.liked ? '🧡' : '🤍' }} 赞 {{ p.likeCount }}</span>
          <router-link :to="`/pages/community/detail?id=${p.id}`" class="f-act">💬 评论 {{ p.commentCount }}</router-link>
          <span class="f-act muted">↗ 分享</span>
        </div>
      </div>
    </div>
    <div v-else class="empty">{{ tab === 'city' ? '该城市暂无动态，换个城市看看' : '暂无动态' }}</div>
  </div>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import http from '@/utils/request'
import { excerpt } from '@/utils/text'
import { CITY_GROUPS } from '@/utils/cities'
import { currentCity, setCurrentCity } from '@/utils/city'

const tab = ref('recommend')
const list = ref([])
const city = ref(currentCity.value)

function onCityChange() {
  setCurrentCity(city.value)
  load()
}
watch(currentCity, (c) => { if (c !== city.value) city.value = c })

async function load() {
  const params = { tab: tab.value, page: 1, size: 20 }
  if (tab.value === 'city') params.city = city.value
  const res = await http.get('/api/posts', { params })
  list.value = res.list || []
}
async function like(p) {
  const res = await http.post(`/api/posts/${p.id}/like`)
  p.liked = res.liked
  p.likeCount = res.likeCount
}
async function toggleFollow(p) {
  if (p.followed) { await http.delete(`/api/follow/${p.userId}`); p.followed = false }
  else { await http.post(`/api/follow/${p.userId}`); p.followed = true }
}
onMounted(load)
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
  color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700;
}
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
