<template>
  <div class="container" style="max-width: 820px">
    <div style="margin-bottom:14px"><router-link to="/community" class="muted">← 返回同城社区</router-link></div>

    <div v-if="post" class="card detail-card">
      <div class="p-head">
        <router-link :to="`/users/${post.userId}`" class="p-author">
          <div class="u-avatar">{{ (post.nickname || '爪').slice(0, 1) }}</div>
          <div>
            <strong>{{ post.nickname }}</strong>
            <div class="muted" style="font-size:12px">📍 {{ post.city || '同城' }} · {{ fmt(post.createTime) }}</div>
          </div>
        </router-link>
        <button v-if="userStore.user?.userId !== post.userId" class="btn btn-sm" :class="post.followed ? 'btn-outline' : 'btn-green'" style="margin-left:auto" @click="toggleFollow">
          {{ post.followed ? '已关注' : '+ 关注' }}
        </button>
      </div>

      <div class="p-body">{{ post.content }}</div>
      <div v-if="post.topic" class="p-topic"><span class="tag tag-orange"># {{ post.topic }}</span></div>
      <div v-if="post.images && post.images.length" class="pd-imgs" :class="{ single: post.images.length === 1 }">
        <img v-for="(img, i) in post.images" :key="img + i" :src="img" :class="{ main: i === 0 }" alt="动态图片" />
      </div>
      <div class="p-bar">
        <button class="btn btn-sm" :class="post.liked ? 'btn-primary' : 'btn-soft'" @click="onLike">
          {{ post.liked ? '❤️ 已赞' : '🤍 点赞' }} {{ post.likeCount }}
        </button>
        <button class="btn btn-outline btn-sm" @click="reportOpen = true">举报</button>
      </div>
    </div>
    <div v-else class="card detail-card" style="text-align:center;color:var(--color-text-muted)">动态不存在或已被删除</div>

    <div v-if="post" class="card comment-card">
      <h3 style="margin-top:0">评论（{{ comments.length }}）</h3>
      <div style="display:flex;gap:10px;margin-bottom:18px">
        <input v-model="text" class="input" placeholder="说点温暖的话..." @keyup.enter="onComment" />
        <button class="btn btn-primary btn-sm" style="flex-shrink:0" @click="onComment">发送</button>
      </div>
      <div v-if="comments.length">
        <div v-for="c in comments" :key="c.id" class="c-item">
          <div class="c-top">
            <strong>{{ c.nickname || '爪友' }}</strong>
            <span class="muted" style="font-size:12px">{{ fmt(c.createTime) }}</span>
          </div>
          <div class="secondary" style="margin-top:4px">{{ c.content }}</div>
        </div>
      </div>
      <div v-else class="muted" style="text-align:center;padding:18px">暂无评论，来抢沙发吧</div>
    </div>

    <div v-if="reportOpen" class="modal-mask" @click.self="reportOpen = false">
      <div class="modal-box">
        <h3 style="margin-top:0">举报违规内容</h3>
        <textarea v-model="reason" class="textarea" rows="3" placeholder="请说明举报原因"></textarea>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:14px">
          <button class="btn btn-outline" @click="reportOpen = false">取消</button>
          <button class="btn btn-primary" @click="onReport">提交举报</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const post = ref(null)
const comments = ref([])
const text = ref('')
const reportOpen = ref(false)
const reason = ref('')
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

async function load() {
  try {
    post.value = await http.get(`/api/posts/${route.params.id}`)
    const res = await http.get(`/api/posts/${route.params.id}/comments`)
    comments.value = res.list || []
  } catch {
    post.value = null
    comments.value = []
  }
}

async function onLike() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  const res = await http.post(`/api/posts/${post.value.id}/like`)
  post.value.liked = res.liked
  post.value.likeCount = res.likeCount
}

async function toggleFollow() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (post.value.followed) {
    await http.delete(`/api/follow/${post.value.userId}`)
    post.value.followed = false
  } else {
    await http.post(`/api/follow/${post.value.userId}`)
    post.value.followed = true
  }
}

async function onComment() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (!text.value.trim()) return toast('请输入评论')
  await http.post(`/api/posts/${post.value.id}/comments`, { content: text.value.trim() })
  text.value = ''
  toast('评论成功')
  load()
}

async function onReport() {
  if (!reason.value.trim()) return toast('请填写举报原因')
  await http.post(`/api/posts/${post.value.id}/report`, { reason: reason.value.trim() })
  reportOpen.value = false
  reason.value = ''
  toast('举报已提交，感谢共同维护社区环境')
}

onMounted(load)
</script>

<style scoped>
.detail-card, .comment-card { padding: 24px; margin-bottom: 16px; }
.p-head { display: flex; align-items: center; gap: 10px; margin-bottom: 16px; }
.p-author { display: flex; align-items: center; gap: 10px; }
.p-author:hover strong { color: var(--color-primary); }
.p-topic { margin: -8px 0 16px; }
.u-avatar {
  width: 40px; height: 40px; border-radius: 50%; background: var(--color-primary-soft);
  color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700;
}
.p-body { font-size: 16px; line-height: 1.8; white-space: pre-wrap; margin-bottom: 18px; }
.pd-imgs { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; margin-bottom: 18px; }
.pd-imgs.single { grid-template-columns: 1fr; }
.pd-imgs img { width: 100%; height: 200px; object-fit: cover; border-radius: 12px; display: block; }
.pd-imgs img.main { grid-column: 1 / -1; height: auto; max-height: 420px; }
.pd-imgs.single img { height: auto; max-height: 460px; }
.p-bar { display: flex; justify-content: space-between; border-top: 1px solid var(--color-border-default); padding-top: 14px; }
.c-item { padding: 12px 0; border-bottom: 1px solid var(--color-border-default); }
.c-top { display: flex; justify-content: space-between; font-size: 13px; }
</style>
