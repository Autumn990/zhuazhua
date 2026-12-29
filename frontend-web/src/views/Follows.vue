<template>
  <div class="container" style="max-width: 760px">
    <div style="margin-bottom:14px"><router-link :to="`/users/${uid}`" class="muted">← 返回用户主页</router-link></div>

    <div class="card list-card">
      <div class="tabs">
        <button class="tab" :class="{ active: mode === 'following' }" @click="switchMode('following')">关注</button>
        <button class="tab" :class="{ active: mode === 'followers' }" @click="switchMode('followers')">粉丝</button>
      </div>

      <div v-if="loading" class="empty-box" style="margin-top:16px">加载中...</div>
      <div v-else-if="list.length">
        <div v-for="u in list" :key="u.id" class="u-row">
          <router-link :to="`/users/${u.id}`" class="u-main">
            <span class="u-av">
              <img v-if="u.avatar" :src="u.avatar" class="u-av-img" :alt="u.nickname || '爪友'" @error="(e) => e.target.style.display='none'" />
              <span v-else>{{ (u.nickname || '爪').slice(0, 1) }}</span>
            </span>
            <div style="min-width:0">
              <strong>{{ u.nickname || '爪友' }}</strong>
              <div class="muted" style="font-size:12px;margin-top:2px">{{ u.bio || '热爱小动物的爪友' }}</div>
            </div>
          </router-link>
          <button
            v-if="!isSelf(u.id)"
            class="btn btn-sm"
            :class="u.followed ? 'btn-outline' : 'btn-green'"
            :disabled="actingUid === u.id"
            @click="toggleFollow(u)"
          >
            {{ u.followed ? '已关注' : '+ 关注' }}
          </button>
        </div>
      </div>
      <div v-else class="empty-box" style="margin-top:16px">{{ mode === 'following' ? '还没有关注任何人' : '还没有粉丝，快去社区互动吧' }}</div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const uid = computed(() => route.params.id)
const mode = ref(route.query.type === 'followers' ? 'followers' : 'following')
const list = ref([])
const loading = ref(false)
const actingUid = ref(null)

const isSelf = (id) => Number(userStore.user?.userId) === Number(id)

async function load() {
  loading.value = true
  try {
    const res = await http.get(`/api/users/${uid.value}/${mode.value}`)
    list.value = res.list || []
  } catch {
    list.value = []
  } finally {
    loading.value = false
  }
}

function switchMode(m) {
  mode.value = m
  router.replace({ path: route.path, query: { type: m } })
  load()
}

async function toggleFollow(u) {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (actingUid.value) return
  actingUid.value = u.id
  try {
    if (u.followed) {
      await http.delete(`/api/follow/${u.id}`)
      u.followed = false
      toast('已取消关注')
    } else {
      await http.post(`/api/follow/${u.id}`)
      u.followed = true
      toast('关注成功')
    }
  } finally {
    actingUid.value = null
  }
}

watch(() => route.query.type, (t) => {
  const m = t === 'followers' ? 'followers' : 'following'
  if (m !== mode.value) { mode.value = m; load() }
})
watch(uid, () => { if (uid.value) load() })
onMounted(load)
</script>

<style scoped>
.list-card { padding: 10px 22px 18px; }
.tabs { display: flex; gap: 26px; border-bottom: 1px solid var(--color-border-default); margin-bottom: 6px; }
.tab {
  border: none; background: transparent; padding: 12px 2px; font-size: 15px; color: var(--color-text-secondary);
  border-bottom: 2.5px solid transparent; cursor: pointer; margin-bottom: -1px;
}
.tab.active { color: var(--color-text-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.u-row { display: flex; align-items: center; justify-content: space-between; gap: 14px; padding: 14px 0; border-bottom: 1px solid var(--color-border-default); }
.u-row:last-child { border-bottom: none; }
.u-main { display: flex; align-items: center; gap: 12px; min-width: 0; flex: 1; }
.u-av {
  width: 44px; height: 44px; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-primary-active);
  display: inline-flex; align-items: center; justify-content: center; font-weight: 700; font-size: 16px; flex-shrink: 0; overflow: hidden;
}
.u-av-img { width: 100%; height: 100%; object-fit: cover; display: block; }
</style>
