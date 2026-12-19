<template>
  <div class="mp-page">
    <div class="tab-row">
      <button v-for="t in tabs" :key="String(t.v)" class="tab-pill" :class="{ active: status === t.v }" @click="setStatus(t.v)">
        {{ t.l }}
      </button>
    </div>

    <div v-if="list.length">
      <div v-for="s in list" :key="s.id" class="mp-card sub-card">
        <div class="sub-head">
          <img :src="s.cover || '/static/pet/orange.jpg'" class="sub-cover" :alt="s.name" />
          <div class="sub-info">
            <div class="row-between">
              <strong style="font-size:15px">{{ s.name }}</strong>
              <span class="mp-tag" :class="stClass(s.status)">{{ s.statusText }}</span>
            </div>
            <div class="muted" style="font-size:12px;margin-top:3px">
              {{ s.species }} · {{ s.breed || '未知品种' }} · {{ s.ageMonth ?? '-' }}个月 · {{ s.gender === 1 ? '公' : s.gender === 2 ? '母' : '未知' }}
            </div>
            <div class="muted" style="font-size:11px;margin-top:3px">提交于 {{ fmtTime(s.createTime) }}</div>
          </div>
        </div>

        <div v-if="s.status === 2 && s.rejectReason" class="reject-line">驳回原因：{{ s.rejectReason }}</div>
        <div v-if="s.status === 1 && s.shelterName" class="ok-line">已发布成功，归属「{{ s.shelterName }}」</div>

        <div class="sub-actions">
          <router-link v-if="s.status === 1 && s.petId" :to="`/pages/pet/detail?id=${s.petId}`" class="mp-btn mp-btn-green mp-btn-sm">查看宠物</router-link>
          <router-link v-if="s.status === 0 || s.status === 2" :to="`/pages/pet/publish?id=${s.id}`" class="mp-btn mp-btn-soft mp-btn-sm">
            {{ s.status === 2 ? '修改重提' : '编辑' }}
          </router-link>
          <button v-if="s.status === 0" class="mp-btn mp-btn-outline mp-btn-sm" @click="withdraw(s)">撤回</button>
          <button v-if="s.status === 2 || s.status === 3" class="mp-btn mp-btn-outline mp-btn-sm" @click="remove(s)">删除</button>
        </div>
      </div>
    </div>
    <div v-else class="empty">{{ loading ? '加载中...' : '还没有送养申请，去发布一只等待领养的毛孩子吧' }}</div>

    <router-link to="/pages/pet/publish" class="mp-btn mp-btn-primary" style="margin-top:6px">＋ 发布宠物送养</router-link>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { getToken, toast } from '@/utils/request'

const router = useRouter()
const tabs = [
  { v: '', l: '全部' }, { v: 0, l: '待审核' }, { v: 1, l: '已通过' }, { v: 2, l: '已驳回' }, { v: 3, l: '已撤回' },
]
const status = ref('')
const list = ref([])
const loading = ref(false)

const stClass = (s) => ({ 0: 'amber', 1: 'green', 2: 'red', 3: '' }[s] || '')
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load() {
  loading.value = true
  try {
    const res = await http.get('/api/pet-submissions/mine', {
      params: { status: status.value === '' ? undefined : status.value, page: 1, size: 50 },
    })
    list.value = res.list || []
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
  if (!getToken()) {
    toast('请先登录')
    router.replace('/pages/user/login')
    return
  }
  load()
})
</script>

<style scoped>
.tab-row { display: flex; gap: 8px; flex-wrap: wrap; margin-bottom: 12px; }
.tab-pill {
  padding: 6px 14px; border-radius: 999px; border: 1px solid var(--color-border-default);
  background: #fff; color: var(--color-text-secondary); font-size: 12px; cursor: pointer;
}
.tab-pill.active { background: var(--color-primary); border-color: var(--color-primary); color: #fff; font-weight: 600; }
.sub-head { display: flex; gap: 10px; }
.sub-cover { width: 72px; height: 72px; border-radius: 12px; object-fit: cover; background: #f3f3f3; flex-shrink: 0; }
.sub-info { flex: 1; min-width: 0; }
.reject-line {
  margin-top: 10px; padding: 8px 10px; border-radius: 10px; font-size: 12px; line-height: 1.6;
  background: #FDECEC; color: #B23B35;
}
.ok-line {
  margin-top: 10px; padding: 8px 10px; border-radius: 10px; font-size: 12px; line-height: 1.6;
  background: #EAF2EC; color: #3F6B4C;
}
.sub-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; flex-wrap: wrap; }
</style>
