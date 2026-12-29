<template>
  <div class="mp-page">
    <div class="tab-underline">
      <button class="utab" :class="{ active: mode === 'following' }" @click="switchMode('following')">关注</button>
      <button class="utab" :class="{ active: mode === 'followers' }" @click="switchMode('followers')">粉丝</button>
    </div>

    <div v-if="list.length">
      <router-link v-for="u in list" :key="u.id" :to="`/pages/user/home?id=${u.id}`" class="mp-card row-between" style="display:flex">
        <div style="display:flex;align-items:center;gap:10px">
          <span class="u-av">
            <img v-if="u.avatar" :src="u.avatar" class="u-av-img" :alt="u.nickname" @error="(e) => e.target.style.display='none'" />
            <span v-else>{{ (u.nickname || '爪').slice(0, 1) }}</span>
          </span>
          <div>
            <strong style="font-size:14px">{{ u.nickname }}</strong>
            <div class="muted" style="font-size:11px;margin-top:2px">{{ u.bio || '热爱小动物的爪友' }}</div>
          </div>
        </div>
        <span v-if="!isSelf(u.id)" class="st-pill" :class="u.followed ? 'on' : ''" @click.prevent="toggle(u)">{{ u.followed ? '已关注' : '+ 关注' }}</span>
      </router-link>
      <div v-if="hasMore" style="text-align:center;margin:10px 0">
        <button class="mp-btn mp-btn-outline mp-btn-sm" :disabled="loading" @click="load(page + 1)">
          {{ loading ? '加载中...' : '加载更多' }}
        </button>
      </div>
    </div>
    <div v-else class="empty">{{ loading ? '加载中...' : '暂无列表' }}</div>
    <div class="muted" style="text-align:center;font-size:11px;margin-top:16px">— 已经到底啦 · 爪爪星球 —</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, getUser, toast } from '@/utils/request'

const route = useRoute()
const router = useRouter()
const mode = ref(route.query.type === 'followers' ? 'followers' : 'following')
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const actingUid = ref(null)
const meId = computed(() => Number(getUser()?.userId || getUser()?.id || 0))
const isSelf = (id) => meId.value > 0 && meId.value === Number(id)
const hasMore = computed(() => list.value.length < total.value)

function switchMode(m) {
  mode.value = m
  router.replace({ path: route.path, query: { ...route.query, type: m } })
  load(1)
}

async function load(p = 1) {
  const uid = route.query.uid || meId.value
  if (!uid) { list.value = []; return }
  loading.value = true
  try {
    const res = await http.get(`/api/users/${uid}/${mode.value}`, { params: { page: p, size } })
    const rows = res.list || []
    total.value = res.total || 0
    page.value = p
    list.value = p === 1 ? rows : [...list.value, ...rows]
  } finally {
    loading.value = false
  }
}

async function toggle(u) {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (actingUid.value) return
  actingUid.value = u.id
  try {
    if (u.followed) { await http.delete(`/api/follow/${u.id}`); u.followed = false; toast('已取消关注') }
    else { await http.post(`/api/follow/${u.id}`); u.followed = true; toast('关注成功') }
  } finally {
    actingUid.value = null
  }
}

watch(() => [route.query.uid, route.query.type], ([, type]) => {
  const nextMode = type === 'followers' ? 'followers' : 'following'
  mode.value = nextMode
  load(1)
})
onMounted(() => load(1))
</script>

<style scoped>
.tab-underline { display: flex; justify-content: space-around; border-bottom: 1px solid var(--color-border-default); margin: -12px -14px 12px; background: var(--color-bg-page); }
.utab { border: none; background: transparent; padding: 10px 16px; font-size: 14px; color: var(--color-text-secondary); cursor: pointer; border-bottom: 2.5px solid transparent; }
.utab.active { color: var(--color-text-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.u-av { width: 42px; height: 42px; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 16px; overflow: hidden; flex-shrink: 0; }
.u-av-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.st-pill { padding: 4px 12px; border-radius: 999px; background: var(--color-brand-green); color: #fff; font-size: 12px; font-weight: 600; }
.st-pill.on { background: #EEECE8; color: var(--color-text-secondary); }
</style>
