<template>
  <div class="container comm-3col">
    <!-- 左栏：导航 + 热门话题 -->
    <aside class="card left-rail">
      <button v-for="t in [{ k: 'recommend', l: '☆ 推荐' }, { k: 'follow', l: '♡ 关注' }, { k: 'city', l: '📍 同城' }]"
              :key="t.k" class="rail-btn" :class="{ active: tab === t.k }" @click="switchTab(t.k)">
        {{ t.k === 'city' ? `${t.l} · ${city}` : t.l }}
      </button>
      <select v-if="tab === 'city'" v-model="city" class="select city-sel" aria-label="选择同城城市" @change="onCityChange">
        <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
          <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
        </optgroup>
      </select>
      <div class="rail-div"></div>
      <div style="font-weight:700;font-size:13px;padding:4px 10px 8px">热门话题</div>
      <div v-for="tp in ['#领养日记', '#同城救助', '#科学养宠', '#毛孩子日常']" :key="tp" class="topic-row" style="cursor:pointer" @click="filterTopic(tp)">{{ tp }}</div>
    </aside>

    <!-- 中栏：动态流 -->
    <section>
      <div v-if="list.length" class="post-list">
        <div v-for="p in list" :key="p.id" class="card post-item">
          <div class="p-head">
            <router-link :to="`/users/${p.userId}`" class="p-user">
              <div class="u-avatar">
                <img v-if="p.avatar" :src="p.avatar" class="u-avatar-img" :alt="p.nickname || '爪友'" @error="(e) => e.target.style.display='none'" />
                <span v-else>{{ (p.nickname || '爪').slice(0, 1) }}</span>
              </div>
              <div>
                <strong>{{ p.nickname || '爪友' }}</strong>
                <div class="muted" style="font-size:12px">{{ p.city || '同城' }} · {{ fmt(p.createTime) }}</div>
              </div>
            </router-link>
            <div class="p-head-right">
              <button
                v-if="userStore.user?.userId !== p.userId"
                class="follow-btn"
                :class="{ on: p.followed }"
                :disabled="followingUid === p.userId"
                @click="onFollow(p)"
              >{{ p.followed ? '已关注' : '+ 关注' }}</button>
              <span class="tag tag-green">{{ p.topic || '同城动态' }}</span>
            </div>
          </div>
          <router-link :to="`/community/${p.id}`" class="p-body">
            <div class="p-content">{{ excerpt(p.content, 100) }}</div>
            <img v-if="p.cover || (p.images && p.images.length)" :src="p.cover || p.images[0]" class="p-img" alt="动态封面" loading="lazy" />
          </router-link>
          <div class="p-actions">
            <button class="act-btn" :class="{ liked: p.liked }" @click="onLike(p)">{{ p.liked ? '❤️' : '🤍' }} 赞 {{ p.likeCount }}</button>
            <router-link :to="`/community/${p.id}`" class="act-btn">💬 评论 {{ p.commentCount }}</router-link>
          </div>
        </div>
      </div>
      <div v-else class="empty-box">{{ tab === 'follow' && !userStore.isLoggedIn ? '登录后查看关注动态' : tab === 'city' ? '该城市暂无动态，换个城市看看' : '暂无动态' }}</div>
      <div v-if="totalPages > 1" class="pager-bar">
        <button class="btn btn-outline btn-sm" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
        <span class="muted" style="font-size:13px">{{ page }} / {{ totalPages }}</span>
        <button class="btn btn-outline btn-sm" :disabled="page >= totalPages" @click="load(page + 1)">下一页</button>
      </div>
    </section>

    <!-- 右栏：发布按钮 + 热门话题榜 -->
    <aside class="right-rail">
      <button class="btn btn-primary" style="width:100%;margin-bottom:14px" @click="openPublish">+ 发布新动态</button>
      <div class="card" style="padding:16px">
        <h4 style="margin:0 0 12px">推荐话题</h4>
        <div v-for="(h, i) in hotBoard" :key="h.t" class="hb-row" style="cursor:pointer" @click="filterTopic(h.t)">
          <span class="hb-idx" :class="{ top: i < 3 }">{{ i + 1 }}</span>
          <span style="flex:1">{{ h.t }}</span>
        </div>
      </div>
    </aside>

    <div v-if="pubOpen" class="modal-mask" @click.self="pubOpen = false">
      <div class="modal-box">
        <h3 style="margin-top:0">发布动态</h3>
        <textarea v-model="pubForm.content" class="textarea" rows="5" maxlength="2000" placeholder="记录一下毛孩子今天的新技能或温暖瞬间..."></textarea>
        <div class="muted" style="font-size:12px;text-align:right;margin-top:4px">{{ pubForm.content.length }}/2000</div>

        <div class="pub-imgs">
          <div v-for="(img, i) in pubForm.images" :key="img" class="pub-img" :class="{ cover: pubForm.cover === img }">
            <img :src="img" alt="" />
            <button type="button" class="pub-del" title="移除" @click="removeImage(i)">×</button>
            <button type="button" class="pub-cover-btn" @click="pubForm.cover = img">
              {{ pubForm.cover === img ? '★ 封面' : '设为封面' }}
            </button>
          </div>
          <label v-if="pubForm.images.length < 9" class="pub-add" :class="{ disabled: uploading }">
            <input type="file" accept="image/*" multiple hidden :disabled="uploading" @change="onPickImages" />
            <span class="pub-add-plus">＋</span>
            <small>{{ uploading ? '上传中…' : '添加图片' }}</small>
          </label>
        </div>
        <div class="muted" style="font-size:12px;margin-top:6px">
          已选 {{ pubForm.images.length }}/9 张 · 列表页只展示封面图，详情页展示全部图片
        </div>

        <div class="pub-meta">
          <span class="pm-label">🏷️ 选择话题</span>
          <span v-for="t in topics" :key="t" class="t-pill" :class="{ active: pubForm.topic === t }" @click="pubForm.topic = t">#{{ t }}</span>
        </div>
        <div style="display:flex;gap:10px;margin-top:10px;align-items:center">
          <span class="pm-label" style="white-space:nowrap">📍 添加位置</span>
          <select v-model="pubForm.city" class="select" aria-label="选择城市" style="flex:1">
            <option value="" disabled>请选择城市</option>
            <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
              <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
            </optgroup>
          </select>
        </div>
        <div style="display:flex;justify-content:flex-end;gap:10px;margin-top:16px">
          <button class="btn btn-outline" @click="pubOpen = false">取消</button>
          <button class="btn btn-primary" :disabled="uploading || publishing" @click="onPublish">{{ publishing ? '发布中...' : '发布' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { excerpt } from '@/utils/text'
import { useUserStore } from '@/stores/user'
import { CITY_GROUPS } from '@/utils/cities'
import { currentCity, setCurrentCity } from '@/utils/city'
import { useModalBehavior } from '@/utils/modal'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const tabKeys = ['recommend', 'follow', 'city']
const tab = ref(tabKeys.includes(route.query.tab) ? route.query.tab : 'recommend')
const list = ref([])
const page = ref(Math.max(1, Number(route.query.page) || 1))
const pageSize = 10
const total = ref(0)
const totalPages = computed(() => Math.max(1, Math.ceil(total.value / pageSize)))
const city = ref(currentCity.value)
const pubOpen = ref(false)
const uploading = ref(false)
const publishing = ref(false)
const followingUid = ref(null)
const likingId = ref(null)
const topics = ['领养日记', '同城救助', '毛孩子日常', '科学养宠']
const pubForm = reactive({ content: '', city: city.value, topic: '领养日记', images: [], cover: '' })

useModalBehavior(pubOpen, () => { if (!publishing.value) pubOpen.value = false })
const hotBoard = [
  { t: '#领养日记' },
  { t: '#同城救助' },
  { t: '#科学养宠' },
  { t: '#毛孩子日常' },
]
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

function filterTopic(tp) {
  router.push({ path: '/search', query: { keyword: tp.replace(/^#/, '') } })
}

async function load(p = page.value) {
  page.value = p
  router.replace({ query: { tab: tab.value, ...(page.value > 1 ? { page: String(page.value) } : {}) } })
  const params = { tab: tab.value, page: page.value, size: pageSize }
  if (tab.value === 'city') params.city = city.value
  const res = await http.get('/api/posts', { params })
  list.value = res.list || []
  total.value = res.total || 0
}
function switchTab(t) {
  tab.value = t
  if (t === 'city') city.value = currentCity.value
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
async function onFollow(p) {
  if (!userStore.isLoggedIn) return router.push(`/login?redirect=${encodeURIComponent('/community')}`)
  if (followingUid.value) return
  followingUid.value = p.userId
  try {
    if (p.followed) {
      await http.delete(`/api/follow/${p.userId}`)
      list.value.forEach((item) => { if (item.userId === p.userId) item.followed = false })
      toast('已取消关注')
    } else {
      await http.post(`/api/follow/${p.userId}`)
      list.value.forEach((item) => { if (item.userId === p.userId) item.followed = true })
      toast('关注成功')
    }
  } finally {
    followingUid.value = null
  }
}
function openPublish() {
  if (!userStore.isLoggedIn) return router.push('/login?redirect=/community')
  if (!pubForm.city) pubForm.city = currentCity.value
  pubOpen.value = true
}
async function onPickImages(e) {
  const files = Array.from(e.target.files || [])
  e.target.value = ''
  if (!files.length) return
  const remain = 9 - pubForm.images.length
  if (remain <= 0) return toast('最多上传 9 张图片')
  if (files.length > remain) toast(`最多上传 9 张图片，已为你选取前 ${remain} 张`)
  uploading.value = true
  try {
    for (const file of files.slice(0, remain)) {
      if (file.type && !file.type.startsWith('image/')) { toast('仅支持图片文件'); continue }
      if (file.size > 5 * 1024 * 1024) { toast('单张图片不能超过 5MB'); continue }
      const fd = new FormData()
      fd.append('file', file)
      const url = await http.post('/api/upload', fd)
      pubForm.images.push(url)
      if (!pubForm.cover) pubForm.cover = url
    }
  } finally {
    uploading.value = false
  }
}
function removeImage(i) {
  const [removed] = pubForm.images.splice(i, 1)
  if (pubForm.cover === removed) pubForm.cover = pubForm.images[0] || ''
}
async function onPublish() {
  if (publishing.value) return
  if (!pubForm.content.trim()) return toast('请输入动态内容')
  if (uploading.value) return toast('图片上传中，请稍候')
  publishing.value = true
  try {
    await http.post('/api/posts', {
      content: pubForm.content,
      city: pubForm.city,
      topic: pubForm.topic,
      images: pubForm.images,
      cover: pubForm.cover || pubForm.images[0] || '',
    })
    toast('发布成功'); pubForm.content = ''; pubForm.images = []; pubForm.cover = ''; pubOpen.value = false; load(1)
  } finally {
    publishing.value = false
  }
}
async function onLike(p) {
  if (!userStore.isLoggedIn) return router.push('/login?redirect=/community')
  if (likingId.value === p.id) return
  likingId.value = p.id
  try {
    const res = await http.post(`/api/posts/${p.id}/like`)
    p.liked = res.liked; p.likeCount = res.likeCount
  } finally {
    likingId.value = null
  }
}
onMounted(load)
</script>

<style scoped>
.comm-3col { display: grid; grid-template-columns: 200px minmax(0, 1fr) 260px; gap: 18px; align-items: start; }
.left-rail { padding: 12px; display: flex; flex-direction: column; gap: 4px; position: sticky; top: 80px; }
.rail-btn { border: none; background: transparent; text-align: left; padding: 9px 12px; border-radius: 10px; cursor: pointer; font-size: 14px; color: var(--color-text-secondary); }
.rail-btn.active { background: var(--color-primary-soft); color: var(--color-primary-active); font-weight: 700; }
.city-sel { margin: 2px 0 6px; padding: 6px 8px; font-size: 13px; }
.rail-div { height: 1px; background: var(--color-border-default); margin: 8px 0; }
.topic-row { padding: 6px 10px; font-size: 13px; color: var(--color-text-secondary); }
.post-list { display: flex; flex-direction: column; gap: 14px; }
.post-item { padding: 18px 20px; }
.p-head { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.p-user { display: flex; align-items: center; gap: 10px; min-width: 0; }
.p-user:hover strong { color: var(--color-primary); }
.p-head-right { margin-left: auto; display: flex; align-items: center; gap: 8px; flex-shrink: 0; }
.follow-btn {
  border: none; border-radius: var(--radius-pill); padding: 4px 12px; font-size: 12px; font-weight: 600;
  background: var(--color-brand-green); color: #fff; cursor: pointer;
}
.follow-btn.on { background: #EEECE8; color: var(--color-text-secondary); }
.u-avatar { width: 36px; height: 36px; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700; flex-shrink: 0; overflow: hidden; }
.u-avatar-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.pub-meta { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; margin-top: 14px; }
.pm-label { font-size: 13px; color: var(--color-text-secondary); }
.t-pill {
  padding: 5px 12px; border-radius: var(--radius-pill); background: #FCE9D7; color: #C97024;
  font-size: 12px; cursor: pointer; user-select: none;
}
.t-pill.active { background: var(--color-primary); color: #fff; font-weight: 600; }
.p-body { display: block; margin-bottom: 12px; }
.p-content {
  line-height: 1.7; font-size: 14px; margin-bottom: 10px;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
  word-break: break-word;
}
.p-img { width: 100%; max-height: 280px; border-radius: 12px; object-fit: cover; object-position: center 22%; }

/* 发帖图片上传 */
.pub-imgs { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 12px; }
.pub-img { position: relative; width: 86px; height: 86px; border-radius: 10px; overflow: hidden; border: 2px solid transparent; background: var(--color-bg-subtle); }
.pub-img.cover { border-color: var(--color-primary); }
.pub-img img { width: 100%; height: 100%; object-fit: cover; display: block; }
.pub-del {
  position: absolute; top: 2px; right: 2px; width: 20px; height: 20px; line-height: 18px;
  border: none; border-radius: 50%; background: rgba(0, 0, 0, .55); color: #fff; cursor: pointer; font-size: 14px; padding: 0;
}
.pub-cover-btn {
  position: absolute; left: 0; right: 0; bottom: 0; border: none; padding: 3px 0;
  background: rgba(0, 0, 0, .55); color: #fff; font-size: 11px; cursor: pointer;
}
.pub-img.cover .pub-cover-btn { background: var(--color-primary); font-weight: 700; }
.pub-add {
  width: 86px; height: 86px; border-radius: 10px; border: 1.5px dashed #f4cfa9; background: #FFF8F0;
  display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px;
  cursor: pointer; color: var(--color-primary); font-size: 11px;
}
.pub-add.disabled { opacity: .6; cursor: not-allowed; }
.pub-add-plus { font-size: 22px; line-height: 1; }
.p-actions { display: flex; gap: 20px; border-top: 1px solid var(--color-border-default); padding-top: 10px; }
.act-btn { border: none; background: transparent; cursor: pointer; color: var(--color-text-secondary); font-size: 13px; }
.act-btn.liked { color: var(--color-danger); font-weight: 600; }
.right-rail { position: sticky; top: 80px; }
.hb-row { display: flex; align-items: center; gap: 8px; padding: 7px 0; font-size: 13px; }
.hb-idx { width: 18px; font-weight: 700; color: var(--color-text-muted); }
.hb-idx.top { color: var(--color-primary); }
.pager-bar { display: flex; align-items: center; justify-content: center; gap: 12px; margin-top: 18px; }
@media (max-width: 980px) { .comm-3col { grid-template-columns: 1fr; } .left-rail, .right-rail { position: static; } }
</style>
