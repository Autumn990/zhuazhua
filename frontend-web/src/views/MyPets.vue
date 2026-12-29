<template>
  <div class="container">
    <div class="page-intro" style="display:flex;align-items:flex-end;justify-content:space-between;gap:12px;flex-wrap:wrap">
      <div>
        <h1>我的发布</h1>
        <p class="muted">管理你发布的宠物送养申请，审核通过后会在宠物领养大厅公开展示</p>
      </div>
      <router-link to="/pets/publish" class="btn btn-primary">＋ 发布送养</router-link>
    </div>

    <div class="tab-row">
      <button v-for="t in tabs" :key="String(t.v)" class="pill" :class="{ active: status === t.v }" @click="setStatus(t.v)">{{ t.l }}</button>
    </div>

    <div v-if="list.length" class="my-list">
      <div v-for="s in list" :key="s.id" class="card sub-card">
        <div class="sub-head">
          <img :src="s.cover || '/static/pet/orange.jpg'" class="sub-cover" :alt="s.name" />
          <div class="sub-info">
            <div class="sub-title">
              <strong>{{ s.name }}</strong>
              <span class="tag" :class="stClass(s.status)">{{ s.statusText }}</span>
            </div>
            <div class="muted" style="font-size:13px;margin-top:4px">
              {{ s.species }} · {{ s.breed || '未知品种' }} · {{ s.ageMonth ?? '-' }}个月 · {{ s.gender === 1 ? '公' : s.gender === 2 ? '母' : '未知' }} · {{ s.size || '中' }}体型
            </div>
            <div class="muted" style="font-size:12px;margin-top:4px">提交于 {{ fmtTime(s.createTime) }}</div>
            <div v-if="s.status === 2 && s.rejectReason" class="reject-line">驳回原因：{{ s.rejectReason }}</div>
            <div v-if="s.status === 1 && s.shelterName" class="ok-line">已发布成功，归属「{{ s.shelterName }}」</div>
          </div>
        </div>
        <div class="sub-actions">
          <router-link v-if="s.status === 1 && s.petId" :to="`/pets/${s.petId}`" class="btn btn-green btn-sm">查看宠物</router-link>
          <router-link v-if="s.status === 0 || s.status === 2" :to="`/pets/publish?id=${s.id}`" class="btn btn-soft btn-sm">
            {{ s.status === 2 ? '修改重提' : '编辑' }}
          </router-link>
          <button v-if="s.status === 0" class="btn btn-outline btn-sm" @click="withdraw(s)">撤回</button>
          <button v-if="s.status === 2 || s.status === 3" class="btn btn-outline btn-sm" @click="remove(s)">删除</button>
        </div>
      </div>
    </div>
      <div v-else-if="loadError" class="empty-box">
        <div style="margin-bottom:10px">{{ loadError }}</div>
        <button class="btn btn-primary btn-sm" @click="load">重新加载</button>
      </div>
      <div v-else class="empty-box">{{ loading ? '加载中...' : '还没有送养申请，发布一只等待领养的毛孩子吧' }}</div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const userStore = useUserStore()
const tabs = [
  { v: '', l: '全部' }, { v: 0, l: '待审核' }, { v: 1, l: '已通过' }, { v: 2, l: '已驳回' }, { v: 3, l: '已撤回' },
]
const status = ref('')
const list = ref([])
const loading = ref(false)
const loadError = ref('')

const stClass = (s) => ({ 0: 'tag-orange', 1: 'tag-green', 2: 'tag-red', 3: '' }[s] || '')
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    const res = await http.get('/api/pet-submissions/mine', {
      params: { status: status.value === '' ? undefined : status.value, page: 1, size: 50 },
    })
    list.value = res.list || []
  } catch (err) {
    loadError.value = err?.message || '加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

function setStatus(v) {
  status.value = v
  load()
}

async function withdraw(s) {
  if (!window.confirm(`确认撤回「${s.name}」的送养申请吗？`)) return
  await http.post(`/api/pet-submissions/${s.id}/withdraw`)
  toast('已撤回')
  load()
}

async function remove(s) {
  if (!window.confirm(`确认删除「${s.name}」的送养申请吗？删除后不可恢复。`)) return
  await http.delete(`/api/pet-submissions/${s.id}`)
  toast('已删除')
  load()
}

onMounted(() => {
  if (!userStore.isLoggedIn) {
    toast('请先登录')
    router.replace(`/login?redirect=${encodeURIComponent('/my-pets')}`)
    return
  }
  load()
})
</script>

<style scoped>
.page-intro h1 { margin: 8px 0 4px; font-size: 26px; }
.tab-row { display: flex; gap: 8px; flex-wrap: wrap; margin: 16px 0 18px; }
.pill {
  padding: 6px 16px; border-radius: var(--radius-pill); border: 1px solid transparent;
  background: transparent; cursor: pointer; font-size: 13px; color: var(--color-text-secondary);
}
.pill.active { background: var(--color-primary); color: #fff; font-weight: 600; }
.my-list { display: flex; flex-direction: column; gap: 14px; margin-bottom: 30px; }
.sub-card { padding: 16px 18px; }
.sub-head { display: flex; gap: 14px; }
.sub-cover { width: 86px; height: 86px; border-radius: 12px; object-fit: cover; background: #f3f3f3; flex-shrink: 0; }
.sub-info { flex: 1; min-width: 0; }
.sub-title { display: flex; align-items: center; gap: 8px; }
.sub-title strong { font-size: 16px; }
.reject-line { margin-top: 8px; padding: 8px 10px; border-radius: 8px; background: #FDECEC; color: #B23B35; font-size: 12px; line-height: 1.6; }
.ok-line { margin-top: 8px; padding: 8px 10px; border-radius: 8px; background: var(--color-brand-green-soft); color: var(--color-brand-green); font-size: 12px; line-height: 1.6; }
.sub-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; flex-wrap: wrap; }
</style>
