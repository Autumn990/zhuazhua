<template>
  <div class="mp-page">
    <div class="tab-underline">
      <button v-for="t in [{ v: undefined, l: '全部' }, { v: 1, l: '待发货' }, { v: 2, l: '已发货' }, { v: 3, l: '已完成' }]"
              :key="String(t.v)" class="utab" :class="{ active: status === t.v }" @click="status = t.v; load()">
        {{ t.l }}
      </button>
    </div>

    <div v-if="list.length">
      <div v-for="o in list" :key="o.orderNo" class="mp-card">
        <div class="row-between" style="padding-bottom:8px;border-bottom:1px solid var(--color-border-default);margin-bottom:10px">
          <span style="font-size:12px">订单号：{{ o.orderNo }}</span>
          <span class="mp-tag" :class="o.statusName === 'DONE' || o.statusName === 'SHIPPED' ? 'green' : 'orange'">
            {{ stMap[o.statusName] || o.statusName }}
          </span>
        </div>
        <div style="display:flex;gap:10px;align-items:center">
          <img :src="o.cover || '/static/prod/food.jpg'" class="o-pic" alt="" />
          <div style="flex:1">
            <strong style="font-size:14px">{{ o.productName || '公益物资' }}</strong>
            <div class="muted" style="font-size:11px;margin:3px 0">数量：1 · 每人限购 1 份</div>
            <div class="num" style="color:var(--color-primary);font-weight:700">实付 ¥{{ Number(o.order?.amount || 0).toFixed(2) }}</div>
          </div>
        </div>
        <div v-if="o.order?.logisticsNo" class="log-strip">
          🚚 物流信息：{{ o.order.logisticsCompany }} {{ o.order.logisticsNo }}
        </div>
        <div class="row-between" style="margin-top:10px">
          <span class="muted" style="font-size:11px">{{ fmt(o.order?.createTime) }}</span>
          <button v-if="o.statusName === 'SHIPPED'" class="mp-btn mp-btn-green mp-btn-sm" @click="confirm(o.orderNo)">确认收货</button>
        </div>
      </div>
    </div>
    <div v-else class="empty">暂无公益订单</div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http, { toast } from '@/utils/request'

const list = ref([])
const status = ref(undefined)
const stMap = { CREATING: '订单生成中', PENDING_SHIP: '待发货', SHIPPED: '已发货', DONE: '已完成', FAILED: '失败' }
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

async function load() {
  const res = await http.get('/api/orders/mine', { params: { status: status.value, page: 1, size: 20 } })
  list.value = res.list || []
}
async function confirm(no) {
  await http.post(`/api/orders/${no}/confirm`)
  toast('已确认收货')
  load()
}
onMounted(load)
</script>

<style scoped>
.tab-underline {
  display: flex; justify-content: space-around; border-bottom: 1px solid var(--color-border-default);
  margin: -12px -14px 12px; padding: 0 8px; background: var(--color-bg-page);
}
.utab { border: none; background: transparent; padding: 10px 4px; font-size: 13px; color: var(--color-text-secondary); cursor: pointer; border-bottom: 2.5px solid transparent; }
.utab.active { color: var(--color-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.o-pic { width: 64px; height: 64px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.log-strip { margin-top: 10px; padding: 6px 10px; border-radius: 8px; background: var(--color-brand-green-soft); color: var(--color-brand-green); font-size: 12px; }
</style>
