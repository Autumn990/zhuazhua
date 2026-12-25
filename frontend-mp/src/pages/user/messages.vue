<template>
  <div class="mp-page">
    <div class="row-between" style="margin-bottom:12px">
      <div>
        <strong style="font-size:16px">爪爪星球 · 消息中心</strong>
        <div class="muted" style="font-size:11px">让每一份相遇，都成为温暖的开始。</div>
      </div>
      <button class="mp-btn mp-btn-soft mp-btn-sm" @click="readAll">全部已读</button>
    </div>

    <div class="mp-card cat-3" style="grid-template-columns:repeat(4,1fr)">
      <div class="cat-i" style="cursor:pointer" @click="filterType('')"><span class="ci orange">📬</span><small>全部</small></div>
      <div class="cat-i" style="cursor:pointer" @click="filterType('ADOPTION')"><span class="ci green">🐾</span><small>领养</small></div>
      <div class="cat-i" style="cursor:pointer" @click="filterType('ORDER')"><span class="ci orange">🎁</span><small>订单</small></div>
      <div class="cat-i" style="cursor:pointer" @click="filterType('INTERACT')"><span class="ci green">💬</span><small>互动</small></div>
    </div>

    <div v-if="list.length" class="mp-card" style="padding:4px 14px">
      <div v-for="m in list" :key="m.id" class="msg-row" :class="{ unread: !m.isRead }" @click="markRead(m)">
        <span class="m-ic" :class="m.type === 'ORDER' ? 'green' : 'orange'">{{ m.type === 'ORDER' ? '🎁' : m.type === 'ADOPTION' ? '🐾' : '📢' }}</span>
        <div style="flex:1">
          <div class="row-between">
            <strong style="font-size:14px">{{ m.title }} <span v-if="!m.isRead" class="u-dot"></span></strong>
            <span class="muted" style="font-size:11px">{{ fmt(m.createTime) }}</span>
          </div>
          <div class="secondary" style="font-size:12px;margin-top:4px;line-height:1.5">{{ m.content }}</div>
        </div>
      </div>
    </div>
    <div v-else class="empty">暂无消息</div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http, { toast } from '@/utils/request'

const list = ref([])
const msgType = ref('')
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(5, 16) : '')
async function load() {
  const res = await http.get('/api/messages', { params: { type: msgType.value || undefined, page: 1, size: 30 } })
  list.value = res.list || []
}
function filterType(t) {
  msgType.value = t
  load()
}
async function markRead(m) {
  if (m.isRead) return
  await http.post(`/api/messages/${m.id}/read`)
  m.isRead = 1
}
async function readAll() {
  await http.post('/api/messages/read-all')
  toast('已全部已读')
  load()
}
onMounted(load)
</script>

<style scoped>
.cat-3 { display: grid; grid-template-columns: repeat(3, 1fr); text-align: center; padding: 14px 8px; }
.cat-i { display: flex; flex-direction: column; align-items: center; gap: 6px; font-size: 12px; }
.ci { width: 42px; height: 42px; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 19px; }
.ci.orange, .m-ic.orange { background: #FCE9D7; }
.ci.green, .m-ic.green { background: #EAF2EC; }
.msg-row { display: flex; gap: 10px; padding: 14px 0; border-bottom: 1px solid var(--color-border-default); cursor: pointer; }
.msg-row.unread { background: #FFF9F2; }
.msg-row:last-child { border-bottom: none; }
.m-ic { width: 38px; height: 38px; border-radius: 50%; display: flex; align-items: center; justify-content: center; font-size: 18px; flex-shrink: 0; }
.u-dot { display: inline-block; width: 7px; height: 7px; border-radius: 50%; background: var(--color-primary); margin-left: 4px; vertical-align: middle; }
</style>
