<template>
  <div class="container" style="max-width: 980px">
    <div style="margin-bottom:14px"><router-link to="/community" class="muted">← 返回同城社区</router-link></div>

    <div v-if="home" class="card uh-hero">
      <div class="uh-top">
        <div class="uh-av">
          <img v-if="home.avatar" :src="home.avatar" class="uh-av-img" :alt="home.nickname" @error="(e) => e.target.style.display='none'" />
          <span v-else>{{ (home.nickname || '爪').slice(0, 1) }}</span>
        </div>
        <div style="flex:1;min-width:0">
          <div class="uh-name">
            {{ home.nickname }}
          </div>
          <div class="muted" style="font-size:13px;margin-top:4px">📍 {{ home.city || '未设置城市' }}</div>
        </div>
        <template v-if="!isMe">
          <button class="btn btn-sm" :class="home.followed ? 'btn-outline' : 'btn-green'" :disabled="followLoading" @click="toggleFollow">
            {{ home.followed ? '已关注' : '+ 关注' }}
          </button>
        </template>
        <router-link v-else to="/profile" class="btn btn-outline btn-sm">编辑资料</router-link>
      </div>

      <div class="secondary" style="font-size:13px;margin:14px 0 12px">{{ home.bio || '两只毛孩子的铲屎官，支持领养代替购买' }}</div>

      <div class="uh-stats">
        <router-link :to="`/users/${home.id}/follows?type=followers`" class="uh-stat">
          <strong class="num">{{ home.followerCount || 0 }}</strong><span>粉丝</span>
        </router-link>
        <router-link :to="`/users/${home.id}/follows?type=following`" class="uh-stat">
          <strong class="num">{{ home.followingCount || 0 }}</strong><span>关注</span>
        </router-link>
        <span class="uh-stat"><strong class="num">{{ home.postCount || 0 }}</strong><span>动态</span></span>
      </div>

      <div v-if="!isMe && commonFollows.length" class="common-box">
        <span class="common-label">共同关注（{{ commonFollows.length }}）：</span>
        <router-link v-for="u in commonFollows" :key="u.id" :to="`/users/${u.id}`" class="common-chip">
          {{ u.nickname || '爪友' }}
        </router-link>
      </div>
    </div>
    <div v-else-if="failed" class="empty-box">用户不存在或已注销</div>

    <template v-if="home">
      <div class="section-head" style="margin-top:22px">
        <div class="section-title">TA 的动态（{{ postTotal }}）</div>
        <router-link to="/community" class="muted" style="font-size:13px">去社区看看 →</router-link>
      </div>
      <div v-if="posts.length" class="p-grid">
        <router-link v-for="p in posts" :key="p.id" :to="`/community/${p.id}`" class="card p-card">
          <img :src="p.cover || (p.images && p.images[0]) || '/static/pet/orange.jpg'" class="p-cover" alt="" />
          <div class="p-body">
            <div class="p-txt">{{ excerpt(p.content, 40) }}</div>
            <div class="p-foot muted">
              <span>{{ p.city || home.city || '同城' }}</span>
              <span>❤️ {{ p.likeCount }}</span>
            </div>
          </div>
        </router-link>
      </div>
      <div v-if="postPages > 1" class="pager-bar">
        <button class="btn btn-outline btn-sm" :disabled="postPage <= 1" @click="loadPosts(postPage - 1)">上一页</button>
        <span class="muted" style="font-size:13px">{{ postPage }} / {{ postPages }}</span>
        <button class="btn btn-outline btn-sm" :disabled="postPage >= postPages" @click="loadPosts(postPage + 1)">下一页</button>
      </div>
      <div v-else-if="!posts.length" class="empty-box">TA 还没有发布动态</div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { excerpt } from '@/utils/text'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const home = ref(null)
const posts = ref([])
const postPage = ref(1)
const postSize = 9
const postTotal = ref(0)
const postPages = computed(() => Math.max(1, Math.ceil(postTotal.value / postSize)))
const commonFollows = ref([])
const failed = ref(false)
const followLoading = ref(false)

const isMe = computed(() => !!userStore.user?.userId && Number(userStore.user.userId) === Number(home.value?.id))

async function loadPosts(p = postPage.value) {
  postPage.value = p
  const res = await http.get(`/api/users/${route.params.id}/posts`, {
    params: { page: postPage.value, size: postSize },
  })
  posts.value = res.list || []
  postTotal.value = res.total || 0
}

async function load() {
  failed.value = false
  commonFollows.value = []
  try {
    home.value = await http.get(`/api/users/${route.params.id}/home`)
    await loadPosts(1)
    if (userStore.isLoggedIn && !isMe.value) {
      commonFollows.value = (await http.get(`/api/follow/common/${route.params.id}`).catch(() => [])) || []
    }
  } catch {
    home.value = null
    failed.value = true
  }
}

async function toggleFollow() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (followLoading.value) return
  followLoading.value = true
  try {
    if (home.value.followed) {
      await http.delete(`/api/follow/${home.value.id}`)
      home.value.followed = false
      home.value.followerCount = Math.max(0, (home.value.followerCount || 0) - 1)
      toast('已取消关注')
    } else {
      await http.post(`/api/follow/${home.value.id}`)
      home.value.followed = true
      home.value.followerCount = (home.value.followerCount || 0) + 1
      toast('关注成功')
    }
  } finally {
    followLoading.value = false
  }
}

watch(() => route.params.id, () => { if (route.params.id) load() })
onMounted(load)
</script>

<style scoped>
.uh-hero {
  padding: 24px 26px;
  background: linear-gradient(180deg, #FDE8D3 0%, #FFF8F0 100%);
}
.uh-top { display: flex; align-items: center; gap: 14px; }
.uh-av {
  width: 64px; height: 64px; border-radius: 50%; background: #fff; border: 3px solid #fff;
  box-shadow: var(--shadow-sm); display: flex; align-items: center; justify-content: center;
  font-size: 26px; font-weight: 700; color: var(--color-primary-active); flex-shrink: 0; overflow: hidden;
}
.uh-av-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.uh-name { display: flex; align-items: center; gap: 8px; font-size: 20px; font-weight: 800; }
.uh-stats { display: flex; gap: 26px; padding-top: 12px; border-top: 1px solid rgba(57,59,56,0.08); }
.uh-stat { display: inline-flex; align-items: baseline; gap: 4px; color: var(--color-text-secondary); font-size: 13px; cursor: pointer; }
.uh-stat strong { font-size: 20px; color: var(--color-text-primary); }
a.uh-stat:hover strong { color: var(--color-primary); }
.p-grid { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
.p-card { overflow: hidden; display: flex; flex-direction: column; transition: transform var(--transition-fast); }
.p-card:hover { transform: translateY(-2px); box-shadow: var(--shadow-md); }
.p-cover { width: 100%; height: 150px; object-fit: cover; object-position: center 22%; display: block; }
.p-body { padding: 12px 14px; }
.p-txt { font-size: 13px; line-height: 1.55; min-height: 40px; }
.p-foot { display: flex; justify-content: space-between; font-size: 12px; margin-top: 8px; }
.common-box { display: flex; align-items: center; flex-wrap: wrap; gap: 6px; margin-top: 12px; font-size: 12px; }
.common-label { color: var(--color-text-secondary); }
.common-chip { padding: 2px 10px; border-radius: 999px; background: rgba(255,255,255,0.85); border: 1px solid rgba(57,59,56,0.1); color: var(--color-text-primary); }
.common-chip:hover { border-color: var(--color-primary); color: var(--color-primary); }
.pager-bar { display: flex; align-items: center; justify-content: center; gap: 12px; margin-top: 18px; }
@media (max-width: 860px) { .p-grid { grid-template-columns: repeat(2, minmax(0, 1fr)); } }
</style>
