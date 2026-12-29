<template>
  <div v-if="home" class="home-wrap">
    <div class="uh-hero">
      <div class="row-between">
        <div style="display:flex;align-items:center;gap:12px">
          <div class="av">
            <img v-if="home.avatar" :src="home.avatar" class="av-img" :alt="home.nickname" @error="(e) => e.target.style.display='none'" />
            <span v-else>{{ (home.nickname || '爪').slice(0, 1) }}</span>
          </div>
          <div>
            <div style="display:flex;align-items:center;gap:6px">
              <strong style="font-size:18px">{{ home.nickname }}</strong>
            </div>
            <div class="muted" style="font-size:12px;margin-top:3px">📍 {{ home.city || '未设置城市' }}</div>
          </div>
        </div>
        <button v-if="!isMe" class="f-btn" :class="{ on: home.followed }" :disabled="following" @click="toggleFollow">
          {{ home.followed ? '已关注' : '+ 关注' }}
        </button>
      </div>
      <div class="secondary" style="font-size:12px;margin:10px 0 8px">{{ home.bio || '两只毛孩子的铲屎官，支持领养代替购买' }}</div>
      <div class="inline-stats">
        <span><strong class="num">{{ home.followerCount || 0 }}</strong> 粉丝</span>
        <span class="muted">·</span>
        <router-link :to="`/pages/user/follows?uid=${home.id}&type=following`"><strong class="num">{{ home.followingCount || 0 }}</strong> 关注</router-link>
        <span class="muted">·</span>
        <span><strong class="num">{{ home.postCount || 0 }}</strong> 动态</span>
      </div>
      <div v-if="!isMe && commonFollows.length" class="common-row">
        <span class="muted">共同关注（{{ commonFollows.length }}）：</span>
        <router-link v-for="u in commonFollows" :key="u.id" :to="`/pages/user/home?id=${u.id}`" class="common-chip">
          {{ u.nickname || '爪友' }}
        </router-link>
      </div>
    </div>

    <div class="mp-page">
      <div class="tab-underline">
        <span class="utab active">动态 ({{ home.postCount || 0 }})</span>
      </div>
      <div v-if="posts.length" class="post-2col">
        <router-link v-for="p in posts" :key="p.id" :to="`/pages/community/detail?id=${p.id}`" class="p2-card">
          <img :src="p.cover || (p.images && p.images[0]) || '/static/pet/orange.jpg'" class="p2-img" alt="" />
          <div class="p2-body">
            <div class="p2-txt">{{ excerpt(p.content, 40) }}</div>
            <div class="row-between muted" style="font-size:11px;margin-top:6px">
              <span>{{ home.nickname }}</span>
              <span>♡ {{ p.likeCount }}</span>
            </div>
          </div>
        </router-link>
      </div>
      <div v-else class="empty">暂无动态</div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, getUser, toast } from '@/utils/request'
import { excerpt } from '@/utils/text'

const route = useRoute()
const router = useRouter()
const me = getUser()
const home = ref(null)
const posts = ref([])
const commonFollows = ref([])
const following = ref(false)
const isMe = computed(() => !!me?.userId && Number(me.userId) === Number(home.value?.id))

async function load() {
  const uid = route.query.id || me?.userId
  if (!uid) { home.value = null; return }
  commonFollows.value = []
  try {
    home.value = await http.get(`/api/users/${uid}/home`)
    const res = await http.get(`/api/users/${uid}/posts`)
    posts.value = res.list || []
    if (getToken() && !isMe.value) {
      commonFollows.value = (await http.get(`/api/follow/common/${uid}`).catch(() => [])) || []
    }
  } catch {
    home.value = null
  }
}

watch(() => route.query.id, () => { load() })
onMounted(load)

async function toggleFollow() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (following.value) return
  following.value = true
  try {
    if (home.value.followed) {
      await http.delete(`/api/follow/${home.value.id}`)
      home.value.followed = false
      home.value.followerCount = Math.max(0, (home.value.followerCount || 0) - 1)
    } else {
      await http.post(`/api/follow/${home.value.id}`)
      home.value.followed = true
      home.value.followerCount = (home.value.followerCount || 0) + 1
    }
  } finally {
    following.value = false
  }
}
</script>

<style scoped>
.uh-hero { background: linear-gradient(180deg, #FDE8D3 0%, #FFF8F0 100%); padding: 14px 14px 12px; }
.av { width: 62px; height: 62px; border-radius: 50%; background: #fff; border: 3px solid #fff; display: flex; align-items: center; justify-content: center; font-size: 26px; font-weight: 700; color: var(--color-primary-active); box-shadow: var(--shadow-sm); overflow: hidden; flex-shrink: 0; }
.av-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.cert-tag { padding: 1px 7px; border-radius: 999px; background: var(--color-primary); color: #fff; font-size: 10px; font-weight: 600; }
.f-btn { padding: 6px 14px; border-radius: 999px; border: none; background: var(--color-brand-green); color: #fff; font-size: 12px; font-weight: 600; cursor: pointer; }
.f-btn.on { background: #E9ECEA; color: var(--color-text-secondary); }
.inline-stats { display: flex; gap: 10px; font-size: 13px; color: var(--color-text-secondary); }
.inline-stats strong { color: var(--color-text-primary); }
.common-row { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin-top: 8px; font-size: 11px; }
.common-chip { padding: 2px 8px; border-radius: 999px; background: rgba(255,255,255,0.85); border: 1px solid rgba(57,59,56,0.1); color: var(--color-text-primary); }
.tab-underline { border-bottom: 1px solid var(--color-border-default); margin-bottom: 12px; padding-bottom: 8px; }
.utab.active { color: var(--color-primary); font-weight: 700; border-bottom: 2.5px solid var(--color-primary); padding-bottom: 8px; }
.post-2col { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
.p2-card { background: #fff; border-radius: 14px; overflow: hidden; border: 1px solid var(--color-border-default); }
.p2-img { width: 100%; height: 118px; object-fit: cover; object-position: center 22%; display: block; }
.p2-body { padding: 8px 10px; }
.p2-txt { font-size: 12px; line-height: 1.45; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; }
</style>
