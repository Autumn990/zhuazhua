<template>
  <div v-if="loading" class="mp-page" style="padding-top: 48px">
    <div class="mp-card" style="text-align: center; color: #8a8f99">加载中...</div>
  </div>
  <div v-else-if="post" class="cd-wrap">
    <div class="mp-page">
      <div class="mp-card">
        <div class="row-between" style="margin-bottom:10px">
          <router-link :to="`/pages/user/home?id=${post.userId}`" style="display:flex;align-items:center;gap:8px">
            <span class="p-av">
              <img v-if="post.avatar" :src="post.avatar" class="p-av-img" :alt="post.nickname" @error="(e) => e.target.style.display='none'" />
              <span v-else>{{ (post.nickname || '爪').slice(0, 1) }}</span>
            </span>
            <div>
              <strong style="font-size:14px">{{ post.nickname }}</strong>
              <div class="muted" style="font-size:11px">📍 {{ post.city || '同城' }}</div>
            </div>
          </router-link>
          <span v-if="!meId || Number(meId) !== Number(post.userId)" class="follow-pill" @click="toggleFollow">{{ post.followed ? '已关注' : '+ 关注' }}</span>
        </div>

        <div v-if="post.images && post.images.length" class="post-imgs" :class="{ single: post.images.length === 1 }">
          <img v-for="(img, i) in post.images" :key="img + i" :src="img" class="post-img-item" :class="{ main: i === 0 }" alt="" />
        </div>
        <div style="font-size:14px;line-height:1.75;margin:10px 0">{{ post.content }}</div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;align-items:center">
          <span v-if="post.topic" class="mp-tag orange"># {{ post.topic }}</span>
          <span v-if="post.city" class="mp-tag green">📍 {{ post.city }}</span>
          <span v-if="meId && meId === post.userId" class="report-link" style="color:var(--color-danger)" @click="deletePost">删除</span>
          <span class="report-link" @click="openReport">举报</span>
        </div>
      </div>

      <div class="mp-card">
        <strong style="font-size:14px">全部评论（{{ commentTotal }}）</strong>
        <div v-for="c in comments" :key="c.id" class="c-row">
          <span class="c-av">{{ (c.nickname || '爪').slice(0, 1) }}</span>
          <div style="flex:1;min-width:0">
            <div class="row-between">
              <strong style="font-size:12px">{{ c.nickname }}</strong>
              <span style="display:flex;gap:8px;align-items:center">
                <span class="muted" style="font-size:10px">{{ fmt(c.createTime) }}</span>
                <span style="font-size:10px;color:var(--color-primary);cursor:pointer" @click="startReply(c)">回复</span>
                <span v-if="meId && meId === c.userId" style="font-size:10px;color:var(--color-danger);cursor:pointer" @click="deleteComment(c.id)">删除</span>
              </span>
            </div>
            <div class="secondary" style="font-size:13px;margin-top:2px;line-height:1.5">
              <span v-if="c.parentId && c.replyToNickname" style="color:var(--color-primary);font-weight:600">回复 @{{ c.replyToNickname }}：</span>{{ c.content }}
            </div>
          </div>
        </div>
        <div v-if="hasMoreComments" style="text-align:center;margin-top:10px">
          <button class="mp-btn mp-btn-outline mp-btn-sm" :disabled="commentsLoading" @click="loadComments(commentPage + 1)">
            {{ commentsLoading ? '加载中...' : '加载更多评论' }}
          </button>
        </div>
        <div v-if="!comments.length" class="muted" style="text-align:center;font-size:12px;padding:14px">暂无评论，来写下第一条温暖评论吧</div>
      </div>
    </div>

    <div v-if="replyTo" class="reply-bar">
      <span>正在回复 <strong>@{{ replyTo.nickname }}</strong></span>
      <span class="reply-cancel" @click="replyTo = null">取消</span>
    </div>
    <div class="bottom-bar">
      <input v-model="text" class="c-input" :placeholder="replyTo ? `回复 @${replyTo.nickname}...` : '写下你的温暖评论...'" @keyup.enter="comment" />
      <span class="b-act" @click="like">{{ post.liked ? '🧡' : '🤍' }} {{ post.likeCount }}</span>
      <button class="mp-btn mp-btn-primary mp-btn-sm" :disabled="commenting" @click="comment">{{ commenting ? '发送中' : '发送' }}</button>
    </div>

    <div v-if="reportOpen" class="rp-mask" @click.self="reportOpen = false">
      <div class="rp-sheet">
        <div style="font-weight:700;font-size:15px;margin-bottom:10px">举报违规内容</div>
        <textarea v-model="reason" class="mp-textarea" rows="4" maxlength="200" placeholder="请说明举报原因"></textarea>
        <div style="display:flex;gap:10px;margin-top:14px">
          <button class="mp-btn mp-btn-outline" style="flex:1" @click="reportOpen = false">取消</button>
          <button class="mp-btn mp-btn-primary" style="flex:1" @click="submitReport">提交举报</button>
        </div>
      </div>
    </div>
  </div>
  <div v-else class="mp-page" style="padding-top: 48px">
    <div class="mp-card" style="text-align: center; color: #8a8f99">动态不存在或已被删除</div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, getUser, toast } from '@/utils/request'

const route = useRoute()
const router = useRouter()
const meId = getUser()?.userId || getUser()?.id || null
const post = ref(null)
const loading = ref(true)
const comments = ref([])
const commentPage = ref(1)
const commentSize = 20
const commentTotal = ref(0)
const commentsLoading = ref(false)
const commenting = ref(false)
const following = ref(false)
const liking = ref(false)
const replyTo = ref(null)
const text = ref('')
const reportOpen = ref(false)
const reason = ref('')
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(5, 16) : '')
const hasMoreComments = computed(() => comments.value.length < commentTotal.value)

async function loadComments(p = 1) {
  commentsLoading.value = true
  try {
    const res = await http.get(`/api/posts/${route.query.id}/comments`, { params: { page: p, size: commentSize } })
    const rows = res.list || []
    commentTotal.value = res.total || 0
    commentPage.value = p
    comments.value = p === 1 ? rows : [...comments.value, ...rows]
  } finally {
    commentsLoading.value = false
  }
}

async function load() {
  loading.value = true
  try {
    post.value = await http.get(`/api/posts/${route.query.id}`)
    await loadComments(1)
  } catch {
    post.value = null
    comments.value = []
    commentTotal.value = 0
  } finally {
    loading.value = false
  }
}
async function like() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (liking.value) return
  liking.value = true
  try {
    const res = await http.post(`/api/posts/${post.value.id}/like`)
    post.value.liked = res.liked
    post.value.likeCount = res.likeCount
  } finally {
    liking.value = false
  }
}
async function toggleFollow() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (following.value) return
  following.value = true
  try {
    if (post.value.followed) { await http.delete(`/api/follow/${post.value.userId}`); post.value.followed = false }
    else { await http.post(`/api/follow/${post.value.userId}`); post.value.followed = true }
  } finally {
    following.value = false
  }
}
function startReply(c) {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  replyTo.value = { id: c.id, nickname: c.nickname || '爪友' }
}
async function comment() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (commenting.value || !text.value.trim()) return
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
async function deletePost() {
  if (!window.confirm('确认删除这条动态吗？')) return
  await http.delete(`/api/posts/${post.value.id}`)
  toast('动态已删除')
  router.replace('/pages/community/index')
}
async function deleteComment(cid) {
  if (!window.confirm('确认删除这条评论吗？')) return
  await http.delete(`/api/posts/${post.value.id}/comments/${cid}`)
  toast('评论已删除')
  load()
}
function openReport() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  reportOpen.value = true
}
async function submitReport() {
  if (!reason.value.trim()) return toast('请填写举报原因')
  await http.post(`/api/posts/${post.value.id}/report`, { reason: reason.value.trim() })
  reportOpen.value = false
  reason.value = ''
  toast('举报已提交，感谢共同维护社区环境')
}
onMounted(load)
</script>

<style scoped>
.cd-wrap { padding-bottom: 62px; }
.p-av { width: 34px; height: 34px; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700; overflow: hidden; flex-shrink: 0; }
.p-av-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.follow-pill { padding: 4px 12px; border-radius: 999px; background: var(--color-brand-green); color: #fff; font-size: 12px; font-weight: 600; cursor: pointer; }
.post-imgs { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 6px; margin-bottom: 8px; }
.post-imgs.single { grid-template-columns: 1fr; }
.post-img-item { width: 100%; height: 130px; border-radius: 12px; object-fit: cover; display: block; }
.post-img-item.main { grid-column: 1 / -1; height: 210px; }
.post-imgs.single .post-img-item.main { height: 240px; }
.c-row { display: flex; gap: 10px; padding: 12px 0; border-bottom: 1px solid var(--color-border-default); }
.c-row:last-child { border-bottom: none; }
.c-av { width: 30px; height: 30px; border-radius: 50%; background: var(--color-bg-subtle); display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 700; flex-shrink: 0; }
.bottom-bar {
  position: sticky; bottom: 0; background: #fff; border-top: 1px solid var(--color-border-default);
  padding: 8px 12px; display: flex; align-items: center; gap: 10px;
}
.reply-bar {
  position: sticky; bottom: 50px; background: #FFF8F0; border-top: 1px solid #f4cfa9;
  padding: 6px 12px; display: flex; justify-content: space-between; align-items: center; font-size: 12px;
}
.reply-cancel { color: var(--color-text-muted); cursor: pointer; }
.c-input { flex: 1; height: 34px; border-radius: 999px; border: 1px solid var(--color-border-default); background: var(--color-bg-subtle); padding: 0 12px; outline: none; font-size: 13px; }
.b-act { font-size: 12px; cursor: pointer; white-space: nowrap; }
.report-link { margin-left: auto; font-size: 11px; color: var(--color-text-muted); cursor: pointer; text-decoration: underline; }
.rp-mask { position: absolute; inset: 0; z-index: 300; background: rgba(30, 27, 22, 0.45); display: flex; align-items: flex-end; }
.rp-sheet { width: 100%; background: #fff; border-radius: 20px 20px 0 0; padding: 18px 16px 22px; }
</style>
