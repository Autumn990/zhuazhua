<template>
  <div class="container">
    <div class="page-head">
      <div>
        <h1 style="margin:0 0 4px">我的用品订单</h1>
        <div class="muted" style="font-size:13px">宠物用品购买记录、物流与确认收货</div>
      </div>
      <router-link to="/supplies" class="btn btn-outline btn-sm">← 继续逛逛宠物用品</router-link>
    </div>

    <div v-if="!userStore.isLoggedIn" class="empty-box">
      <p>登录后查看您的宠物用品订单</p>
      <router-link :to="'/login?redirect=/supplies/orders'" class="btn btn-primary">立即登录</router-link>
    </div>

    <template v-else>
      <div class="ord-tabs">
        <button
          v-for="t in tabs"
          :key="String(t.v)"
          class="ord-tab"
          :class="{ active: status === t.v }"
          @click="status = t.v; load(1)"
        >{{ t.l }}</button>
      </div>

      <div v-if="list.length" class="ord-list">
        <div v-for="o in list" :key="o.orderNo" class="card ord-card">
          <div class="ord-top">
            <span class="muted" style="font-size:13px">订单号：{{ o.orderNo }} · {{ fmt(o.createTime) }}</span>
            <span class="tag" :class="o.status === 0 || o.status === 1 ? 'tag-orange' : o.status === 4 ? '' : 'tag-green'">{{ o.statusName }}</span>
          </div>
          <div class="ord-body">
            <router-link :to="`/supplies/${o.productId}`" class="ord-prod">
              <img :src="o.cover || '/static/prod/food.jpg'" class="o-pic" alt="" />
              <div>
                <strong style="font-size:15px">{{ o.productName }}</strong>
                <div class="muted" style="font-size:12px;margin:3px 0">{{ o.shelterName || '公益救助站' }} · 单价 ¥{{ Number(o.unitPrice || 0).toFixed(2) }}</div>
                <div class="muted" style="font-size:12px">数量 ×{{ o.quantity }}</div>
              </div>
            </router-link>
            <div class="ord-amount">
              <div class="muted" style="font-size:12px">实付金额</div>
              <div class="num" style="font-size:20px;font-weight:800;color:var(--color-primary)">¥{{ Number(o.amount || 0).toFixed(2) }}</div>
            </div>
          </div>
          <div class="ord-info">
            <div>收货人：{{ o.receiver }} {{ o.receiverPhone }}</div>
            <div style="margin-top:2px">收货地址：{{ o.address }}</div>
            <div v-if="o.logisticsNo" class="log-line">🚚 {{ o.logisticsCompany }} {{ o.logisticsNo }}<span v-if="o.shipTime" class="muted"> · 发货时间 {{ fmt(o.shipTime) }}</span></div>
          </div>
          <div v-if="o.status === 0 || o.status === 1 || o.status === 2" class="ord-foot" style="gap:8px">
            <button v-if="o.status === 0" class="btn btn-primary btn-sm" :disabled="actingOrderNo === o.orderNo" @click="pay(o.orderNo)">
              {{ actingOrderNo === o.orderNo ? '处理中...' : '立即支付' }}
            </button>
            <button v-if="o.status === 0 || o.status === 1" class="btn btn-outline btn-sm" :disabled="actingOrderNo === o.orderNo" @click="cancel(o.orderNo)">
              {{ actingOrderNo === o.orderNo ? '处理中...' : '取消订单' }}
            </button>
            <button v-if="o.status === 2" class="btn btn-green btn-sm" :disabled="actingOrderNo === o.orderNo" @click="confirm(o.orderNo)">
              {{ actingOrderNo === o.orderNo ? '处理中...' : '确认收货' }}
            </button>
          </div>
        </div>
      </div>
      <div v-else class="empty-box">暂无用品订单</div>

      <div v-if="total > size" class="pager">
        <button class="btn btn-outline btn-sm" :disabled="page <= 1" @click="load(page - 1)">上一页</button>
        <span class="muted" style="font-size:13px">第 {{ page }} / {{ Math.ceil(total / size) }} 页 · 共 {{ total }} 单</span>
        <button class="btn btn-outline btn-sm" :disabled="page >= Math.ceil(total / size)" @click="load(page + 1)">下一页</button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()
const tabs = [
  { v: undefined, l: '全部' },
  { v: 0, l: '待支付' },
  { v: 1, l: '待发货' },
  { v: 2, l: '已发货' },
  { v: 3, l: '已完成' },
  { v: 4, l: '已取消' },
]
const status = ref(undefined)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 10
const actingOrderNo = ref('')
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load(p = 1) {
  if (!userStore.isLoggedIn) return
  const res = await http.get('/api/mall/supplies/orders/mine', { params: { status: status.value, page: p, size } })
  page.value = p
  total.value = res.total || 0
  list.value = res.list || []
}

async function pay(no) {
  if (actingOrderNo.value) return
  actingOrderNo.value = no
  try {
    await http.post(`/api/mall/supplies/orders/${no}/pay`)
    toast('支付成功，等待救助站发货')
    await load(page.value)
  } finally {
    actingOrderNo.value = ''
  }
}

async function cancel(no) {
  if (actingOrderNo.value) return
  if (!window.confirm('确认取消该订单吗？取消后将自动退回库存。')) return
  actingOrderNo.value = no
  try {
    await http.post(`/api/mall/supplies/orders/${no}/cancel`)
    toast('订单已取消')
    await load(page.value)
  } finally {
    actingOrderNo.value = ''
  }
}

async function confirm(no) {
  if (actingOrderNo.value) return
  actingOrderNo.value = no
  try {
    await http.post(`/api/mall/supplies/orders/${no}/confirm`)
    toast('已确认收货')
    await load(page.value)
  } finally {
    actingOrderNo.value = ''
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.page-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 12px; margin-bottom: 16px; flex-wrap: wrap; }
.ord-tabs { display: flex; gap: 8px; margin-bottom: 16px; flex-wrap: wrap; }
.ord-tab {
  padding: 6px 16px; border-radius: 999px; border: 1px solid var(--color-border-default);
  background: #fff; font-size: 13px; color: var(--color-text-secondary); cursor: pointer;
}
.ord-tab.active { background: var(--color-primary); color: #fff; border-color: var(--color-primary); font-weight: 600; }
.ord-list { display: flex; flex-direction: column; gap: 14px; }
.ord-card { padding: 16px 20px; }
.ord-top { display: flex; justify-content: space-between; align-items: center; padding-bottom: 10px; border-bottom: 1px dashed var(--color-border-default); }
.ord-body { display: flex; justify-content: space-between; align-items: center; gap: 16px; padding: 12px 0; }
.ord-prod { display: flex; align-items: center; gap: 12px; min-width: 0; }
.o-pic { width: 68px; height: 68px; border-radius: 12px; object-fit: cover; flex-shrink: 0; }
.ord-amount { text-align: right; flex-shrink: 0; }
.ord-info {
  padding: 10px 14px; border-radius: 10px; background: var(--color-bg-subtle);
  font-size: 13px; color: var(--color-text-secondary); line-height: 1.6; word-break: break-word;
}
.log-line { margin-top: 6px; color: var(--color-brand-green); font-weight: 600; }
.ord-foot { display: flex; justify-content: flex-end; margin-top: 12px; }
.pager { display: flex; align-items: center; justify-content: center; gap: 14px; margin-top: 22px; }
@media (max-width: 720px) { .ord-body { flex-direction: column; align-items: flex-start; } .ord-amount { text-align: left; } }
</style>
