<template>
  <div class="mp-page">
    <div v-if="list.length">
      <div v-for="a in list" :key="a.application.id" class="mp-card">
        <div class="top-banner" :class="a.application.status === 1 ? 'green' : a.application.status === 2 ? 'red' : 'orange'">
          {{ { 0: '⏳ 审核中 · 预计 1–2 个工作日内完成', 1: '🎉 恭喜，您的领养申请已通过', 2: '✕ 很遗憾，本次申请未通过' }[a.application.status] || '已取消' }}
        </div>

        <div class="row-between" style="margin-top:10px">
          <div style="display:flex;align-items:center;gap:10px">
            <img :src="a.petCover || '/static/pet/orange.jpg'" class="p-pic" alt="" />
            <div>
              <strong style="font-size:15px">{{ a.petName }}</strong>
              <div class="muted" style="font-size:11px">单号：{{ a.application.appNo }}</div>
              <div class="muted" style="font-size:11px">{{ fmt(a.application.createTime) }}</div>
            </div>
          </div>
          <span class="mp-tag" :class="a.application.status === 1 ? 'green' : a.application.status === 2 ? 'red' : 'orange'">
            {{ { 0: '审核中', 1: '已通过', 2: '已驳回', 3: '已取消' }[a.application.status] }}
          </span>
        </div>

        <div class="tl-box">
          <div class="tl-step done"><span>✓</span><div><strong>提交领养申请</strong><small>已提交基础资料与问卷</small></div></div>
          <div class="tl-step" :class="a.application.status === 0 ? 'curr' : 'done'">
            <span>{{ a.application.status === 0 ? '●' : '✓' }}</span>
            <div><strong>救助站审核资料</strong><small>{{ a.application.status === 2 ? a.application.rejectReason : (a.shelterName || '救助站审核') }}</small></div>
          </div>
          <div class="tl-step" :class="a.application.status === 1 ? 'done' : ''">
            <span>{{ a.application.status === 1 ? '✓' : '·' }}</span>
            <div><strong>线下探访与接宠回家</strong><small>完成签约后即可接毛孩子回家</small></div>
          </div>
        </div>

        <div v-if="a.application.status === 0" style="display:flex;gap:10px;margin-top:12px">
          <button class="mp-btn mp-btn-outline" style="flex:1;height:36px" @click="cancelApp(a.application.id)">取消申请</button>
        </div>
      </div>
    </div>
    <div v-else class="empty">暂无领养申请记录</div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http, { toast } from '@/utils/request'

const list = ref([])
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

async function load() { list.value = await http.get('/api/adoptions/mine') }
async function cancelApp(id) {
  if (!window.confirm('确认撤回本次领养申请吗？')) return
  await http.post(`/api/adoptions/${id}/cancel`)
  toast('已撤回申请，宠物已恢复待领养')
  load()
}
onMounted(load)
</script>

<style scoped>
.top-banner { padding: 10px 12px; border-radius: 10px; font-size: 13px; font-weight: 600; }
.top-banner.orange { background: #FCE9D7; color: #C97024; }
.top-banner.green { background: #EAF2EC; color: #4E7D5B; }
.top-banner.red { background: #FDECEC; color: #DF534B; }
.p-pic { width: 58px; height: 58px; border-radius: 12px; object-fit: cover; object-position: center 22%; }
.tl-box { margin-top: 12px; padding-top: 12px; border-top: 1px dashed var(--color-border-default); display: flex; flex-direction: column; gap: 10px; }
.tl-step { display: flex; align-items: flex-start; gap: 10px; font-size: 12px; color: var(--color-text-muted); }
.tl-step span { width: 20px; height: 20px; border-radius: 50%; background: #EFECE7; display: flex; align-items: center; justify-content: center; font-size: 11px; flex-shrink: 0; }
.tl-step.done span { background: var(--color-brand-green); color: #fff; }
.tl-step.curr span { background: var(--color-primary); color: #fff; }
.tl-step strong { display: block; color: var(--color-text-primary); }
.tl-step small { display: block; font-size: 11px; color: var(--color-text-muted); }
</style>
