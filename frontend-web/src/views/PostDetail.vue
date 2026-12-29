<template>
  <div class="container" style="max-width: 820px">
    <div style="margin-bottom:14px"><router-link to="/community" class="muted">← 返回同城社区</router-link></div>

    <div v-if="loading" class="card detail-card" style="text-align:center;color:var(--color-text-muted)">正在加载动态...</div>
    <div v-else-if="post" class="card detail-card">
      <div class="p-head">
        <router-link :to="`/users/${post.userId}`" class="p-author">
          <div class="u-avatar">
            <img v-if="post.avatar" :src="post.avatar" class="u-avatar-img" :alt="post.nickname || '爪友'" @error="(e) => e.target.style.display='none'" />
            <span v-else>{{ (post.nickname || '爪').slice(0, 1) }}</span>
          </div>
          <div>
            <strong>{{ post.nickname }}</strong>
            <div class="muted" style="font-size:12px">📍 {{ post.city || '同城' }} · {{ fmt(post.createTime) }}</div>
          </div>
        </router-link>
        <button v-if="userStore.user?.userId !== post.userId" class="btn btn-sm" :class="post.followed ? 'btn-outline' : 'btn-green'" style="margin-left:auto" :disabled="followLoading" @click="toggleFollow">
          {{ post.followed ? '已关注' : '+ 关注' }}
        </button>
      </div>

      <div class="p-body">{{ post.content }}</div>
      <div v-if="post.topic" class="p-topic"><span class="tag tag-orange"># {{ post.topic }}</span></div>
      <div v-if="post.images && post.images.length" class="pd-imgs" :class="{ single: post.images.length === 1 }">
        <img v-for="(img, i) in post.images" :key="img + i" :src="img" :class="{ main: i === 0 }" alt="动态图片" loading="lazy" />
      </div>
      <div class="p-bar">
        <button class="btn btn-sm" :class="post.liked ? 'btn-primary' : 'btn-soft'" :disabled="likeLoading" @click="onLike">
          {{ post.liked ? '❤️ 已赞' : '🤍 点赞' }} {{ post.likeCount }}
        </button>
        <div style="display:flex;gap:8px">
          <button v-if="userStore.user?.userId === post.userId" class="btn btn-outline btn-sm" style="color:var(--color-danger)" :disabled="deletingPost" @click="onDeletePost">删除动态</button>
          <button class="btn btn-outline btn-sm" @click="reportOpen = true">举报</button>
        </div>
      </div>
    </div>
    <div v-else class="card detail-card" style="text-align:center;color:var(--color-text-muted)">动态不存在或已被删除</div>

    <div v-if="post" class="card comment-card">
      <h3 style="margin-top:0">评论（{{ commentTotal }}）</h3>
      <div v-if="replyTo" class="reply-banner">
        <span>正在回复 <strong>@{{ replyTo.nickname || '爪友' }}</strong></span>
        <button type="button" class="btn btn-outline btn-sm" style="padding:1px 8px;font-size:11px" @click="replyTo = null">取消</button>
      </div>
      <div style="display:flex;gap:10px;margin-bottom:18px">
        <input v-model="text" class="input" :placeholder="replyTo ? `回复 @${replyTo.nickname || '爪友'}...` : '说点温暖的话...'" @keyup.enter="onComment" />
        <button class="btn btn-primary btn-sm" style="flex-shrink:0" :disabled="commenting" @click="onComment">{{ commenting ? '发送中...' : '发送' }}</button>
      </div>
      <div v-if="comments.length">
        <div v-for="c in comments" :key="c.id" class="c-item">
          <div class="c-top">
            <strong>{{ c.nickname || '爪友' }}</strong>
            <div style="display:flex;align-items:center;gap:10px">
              <span class="muted" style="font-size:12px">{{ fmt(c.createTime) }}</span>
              <button
                class="btn btn-outline btn-sm"
                style="padding:1px 8px;font-size:11px"
                @click="startReply(c)"
              >回复</button>
              <button
                v-if="userStore.user?.userId === c.userId"
                class="btn btn-outline btn-sm"
                style="padding:1px 8px;font-size:11px;color:var(--color-danger)"
                @click="onDeleteComment(c.id)"
              >删除</button>
            </div>
          </div>
          <div class="secondary" style="margin-top:4px">
            <span v-if="c.parentId && c.replyToNickname" class="reply-tag">回复 @{{ c.replyToNickname }}：</span>{{ c.content }}
          </div>
        </div>
        <div v-if="commentPages > 1" class="pager-bar">
          <button class="btn btn-outline btn-sm" :disabled="commentPage <= 1" @click="loadComments(commentPage - 1)">上一页</button>
          <span class="muted" style="font-size:13px">{{ commentPage }} / {{ commentPages }}</span>
          <button class="btn btn-outline btn-sm" :disabled="commentPage >= commentPages" @click="loadComments(commentPage + 1)">下一页</button>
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
          <button class="btn btn-primary" :disabled="reporting" @click="onReport">{{ reporting ? '提交中...' : '提交举报' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'

import { useModalBehavior } from '@/utils/modal'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const post = ref(null)
const loading = ref(true)
const comments = ref([])
const commentPage = ref(1)
const commentSize = 20
const commentTotal = ref(0)
const commentPages = computed(() => Math.max(1, Math.ceil(commentTotal.value / commentSize)))
const replyTo = ref(null)
const text = ref('')
const reportOpen = ref(false)
const reason = ref('')
const likeLoading = ref(false)
const followLoading = ref(false)
const commenting = ref(false)
const deletingPost = ref(false)
const reporting = ref(false)
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

useModalBehavior(reportOpen, () => { if (!reporting.value) reportOpen.value = false })

async function loadComments(p = commentPage.value) {
  commentPage.value = p
  const res = await http.get(`/api/posts/${route.params.id}/comments`, {
    params: { page: commentPage.value, size: commentSize },
  })
  comments.value = res.list || []
  commentTotal.value = res.total || 0
}

async function load() {
  loading.value = true
  try {
    post.value = await http.get(`/api/posts/${route.params.id}`)
    await loadComments(1)
  } catch {
    post.value = null
    comments.value = []
    commentTotal.value = 0
  } finally {
    loading.value = false
  }
}

function startReply(c) {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  replyTo.value = { id: c.id, nickname: c.nickname || '爪友' }
}

async function onLike() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (likeLoading.value) return
  likeLoading.value = true
  try {
    const res = await http.post(`/api/posts/${post.value.id}/like`)
    post.value.liked = res.liked
    post.value.likeCount = res.likeCount
  } finally {
    likeLoading.value = false
  }
}

async function toggleFollow() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (followLoading.value) return
  followLoading.value = true
  try {
    if (post.value.followed) {
      await http.delete(`/api/follow/${post.value.userId}`)
      post.value.followed = false
    } else {
      await http.post(`/api/follow/${post.value.userId}`)
      post.value.followed = true
    }
  } finally {
    followLoading.value = false
  }
}

async function onComment() {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  if (commenting.value) return
  if (!text.value.trim()) return toast('请输入评论')
  commenting.value = true
  try {
    await http.post(`/api/posts/${post.value.id}/comments`, {
      content: text.value.trim(),
      parentId: replyTo.value ? replyTo.value.id : 0,
    })
    text.value = ''
    replyTo.value = null
    toast('评论成功')
    await loadComments(1)
  } finally {
    commenting.value = false
  }
}

async function onDeletePost() {
  if (deletingPost.value) return
  if (!window.confirm('确认删除这条动态吗？')) return
  deletingPost.value = true
  try {
    await http.delete(`/api/posts/${post.value.id}`)
    toast('动态已删除')
    router.replace('/community')
  } finally {
    deletingPost.value = false
  }
}

async function onDeleteComment(cid) {
  if (!window.confirm('确认删除这条评论吗？')) return
  await http.delete(`/api/posts/${post.value.id}/comments/${cid}`)
  toast('评论已删除')
  load()
}

async function onReport() {
  if (reporting.value) return
  if (!reason.value.trim()) return toast('请填写举报原因')
  reporting.value = true
  try {
    await http.post(`/api/posts/${post.value.id}/report`, { reason: reason.value.trim() })
    reportOpen.value = false
    reason.value = ''
    toast('举报已提交，感谢共同维护社区环境')
  } finally {
    reporting.value = false
  }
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
  color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700; overflow: hidden; flex-shrink: 0;
}
.u-avatar-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.p-body { font-size: 16px; line-height: 1.8; white-space: pre-wrap; margin-bottom: 18px; }
.pd-imgs { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; margin-bottom: 18px; }
.pd-imgs.single { grid-template-columns: 1fr; }
.pd-imgs img { width: 100%; height: 200px; object-fit: cover; border-radius: 12px; display: block; }
.pd-imgs img.main { grid-column: 1 / -1; height: auto; max-height: 420px; }
.pd-imgs.single img { height: auto; max-height: 460px; }
.p-bar { display: flex; justify-content: space-between; border-top: 1px solid var(--color-border-default); padding-top: 14px; }
.c-item { padding: 12px 0; border-bottom: 1px solid var(--color-border-default); }
.c-top { display: flex; justify-content: space-between; font-size: 13px; }
.reply-banner { display: flex; align-items: center; justify-content: space-between; padding: 6px 10px; margin-bottom: 10px; border-radius: 8px; background: var(--color-bg-subtle); font-size: 12px; color: var(--color-text-secondary); }
.reply-tag { color: var(--color-primary); font-weight: 600; margin-right: 4px; }
.pager-bar { display: flex; align-items: center; justify-content: center; gap: 12px; margin-top: 16px; }
</style>
