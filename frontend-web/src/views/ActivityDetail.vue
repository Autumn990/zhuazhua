<template>
  <div class="container">
    <div style="margin-bottom:14px"><router-link to="/mall" class="muted">← 返回公益商城</router-link></div>

    <div v-if="act" class="detail-grid">
      <div class="card pic-box"><img :src="act.cover || '/static/prod/food.jpg'" :alt="act.title" class="act-img" /></div>
      <div class="card info-box">
        <span class="tag tag-orange">{{ phaseText[act.phase] || act.phase }}</span>
        <h1 style="margin:10px 0 6px">{{ act.title }}</h1>
        <div class="muted">关联商品：{{ act.productName }}</div>
        <div class="price-bar">
          <span class="fp num">¥{{ Number(act.flashPrice || 0).toFixed(2) }}</span>
          <span class="op num">¥{{ Number(act.originalPrice || 0).toFixed(2) }}</span>
          <span class="tag tag-green">每人限购 {{ act.limitPerUser }} 份</span>
        </div>
        <div class="muted" style="font-size:13px;margin-bottom:14px">
          活动时间：{{ fmt(act.startTime) }} 至 {{ fmt(act.endTime) }}<br />
          当前库存：剩余 <strong>{{ act.remainStock }}</strong> / {{ act.totalStock }} 份
        </div>

        <div class="addr-form">
          <input v-model="form.receiver" class="input" placeholder="收货人姓名" />
          <input v-model="form.receiverPhone" class="input" placeholder="收货手机号" maxlength="11" />
          <input v-model="form.address" class="input" placeholder="收货地址" />
        </div>

        <button class="btn btn-primary" style="width:100%;margin-top:14px" :disabled="grabbing" @click="onGrab">
          {{ grabbing ? '正在抢购...' : '⚡ 立即抢购' }}
        </button>

        <div v-if="resultState" class="result-panel" :class="resultState.cls">
          <div class="rp-title">{{ resultState.title }}</div>
          <div class="rp-desc">{{ resultState.desc }}</div>
          <div v-if="orderNo" class="rp-no">订单号：{{ orderNo }}</div>
          <div v-if="resultState.goOrders" style="margin-top:10px;display:flex;gap:8px">
            <router-link to="/profile?tab=orders" class="btn btn-green btn-sm">查看我的订单</router-link>
          </div>
          <div v-if="resultState.retryPoll" style="margin-top:10px;display:flex;gap:8px">
            <button class="btn btn-primary btn-sm" @click="startPoll(orderNo)">重新查询状态</button>
            <router-link to="/profile?tab=orders" class="btn btn-outline btn-sm">前往我的订单</router-link>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const act = ref(null)
const grabbing = ref(false)
const orderNo = ref('')
const resultState = ref(null)
const form = reactive({ receiver: '', receiverPhone: '', address: '' })
let pollTimer = null

const phaseText = { ONGOING: '进行中', NOT_STARTED: '待开始', NOT_WARMED: '暂不可抢', ENDED: '已结束', SOLD_OUT: '已售罄', CLOSED: '已关闭', DRAFT: '未发布' }
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load() {
  act.value = await http.get(`/api/mall/activities/${route.params.id}`)
}

async function onGrab() {
  if (!userStore.isLoggedIn) {
    toast('请先登录后抢购')
    return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  }
  if (!form.receiver.trim()) return toast('请填写收货人姓名')
  if (!/^1[3-9]\d{9}$/.test(form.receiverPhone.trim())) return toast('请填写正确的收货手机号')
  if (!form.address.trim()) return toast('请填写收货地址')
  grabbing.value = true
  resultState.value = null
  orderNo.value = ''
  clearInterval(pollTimer)
  try {
    const res = await http.post(`/api/mall/flash/${route.params.id}/grab`, form)
    if (res.state === 'ASYNC_PROCESSING') {
      orderNo.value = res.orderNo
      resultState.value = { cls: 'processing', title: '⏳ 抢购资格已锁定，正在为你创建订单…', desc: '请耐心等待几秒，不要重复提交哦' }
      startPoll(res.orderNo)
    } else if (res.state === 'SOLD_OUT') {
      resultState.value = { cls: 'fail', title: '已售罄', desc: res.message }
    } else if (res.state === 'LIMITED') {
      resultState.value = { cls: 'warn', title: '已达限购', desc: res.message }
    } else if (res.state === 'NOT_STARTED' || res.state === 'NOT_WARMED') {
      resultState.value = { cls: 'warn', title: '活动暂未开始/未预热', desc: res.message }
    } else if (res.state === 'ENDED') {
      resultState.value = { cls: 'fail', title: '活动已结束', desc: res.message }
    }
  } finally {
    grabbing.value = false
  }
}

function startPoll(no) {
  if (!no) return
  clearInterval(pollTimer)
  let count = 0
  pollTimer = setInterval(async () => {
    count += 1
    try {
      const st = await http.get(`/api/orders/${no}/status`)
      if (st.status === 'WAIT_PAY') {
        clearInterval(pollTimer)
        resultState.value = {
          cls: 'warn', title: '⏳ 抢购成功，请前往订单完成支付',
          desc: '订单已生成但尚未支付，请在「我的公益订单」中完成支付或取消。', goOrders: true,
        }
        load()
      } else if (st.status === 'PENDING_SHIP' || st.status === 'SHIPPED' || st.status === 'DONE') {
        clearInterval(pollTimer)
        resultState.value = {
          cls: 'success', title: '🎉 抢购成功！订单已创建',
          desc: '订单当前状态：待发货，请留意物流通知。', goOrders: true,
        }
        load()
      } else if (st.status === 'FAILED' || st.status === 'CANCELLED') {
        clearInterval(pollTimer)
        resultState.value = { cls: 'fail', title: '创建失败', desc: st.failReason || '已退回抢购资格，请重试' }
      }
    } catch { /* retry */ }
    if (count >= 20) {
      clearInterval(pollTimer)
      resultState.value = {
        cls: 'warn', title: '订单仍在处理中',
        desc: '暂未收到最终状态，请稍后手动刷新或前往订单列表确认，请勿重复抢购。',
        retryPoll: true,
      }
    }
  }, 800)
}

onMounted(load)
onBeforeUnmount(() => clearInterval(pollTimer))
</script>

<style scoped>
.detail-grid { display: grid; grid-template-columns: 1fr 1.2fr; gap: 22px; }
.pic-box { min-height: 360px; overflow: hidden; }
.act-img { width: 100%; height: 100%; min-height: 360px; object-fit: cover; display: block; }
.info-box { padding: 28px; }
.price-bar {
  display: flex; align-items: baseline; gap: 10px; margin: 16px 0;
  padding: 12px 16px; border-radius: var(--radius-md); background: var(--color-primary-soft);
}
.fp { font-size: 30px; font-weight: 700; color: var(--color-primary); }
.op { font-size: 14px; color: var(--color-text-muted); text-decoration: line-through; }
.addr-form { display: flex; flex-direction: column; gap: 8px; }
.result-panel {
  margin-top: 16px; padding: 14px 16px; border-radius: var(--radius-md); border: 1px solid transparent;
}
.result-panel.processing { background: var(--color-info-bg); border-color: #c2daec; }
.result-panel.success { background: var(--color-brand-green-soft); border-color: #b7d3be; }
.result-panel.warn { background: var(--color-primary-soft); border-color: #f4cfa9; }
.result-panel.fail { background: var(--color-danger-bg); border-color: #f1c0bd; }
.rp-title { font-weight: 700; margin-bottom: 4px; }
.rp-desc { font-size: 13px; color: var(--color-text-secondary); }
.rp-no { font-size: 12px; color: var(--color-text-muted); margin-top: 6px; }
@media (max-width: 820px) { .detail-grid { grid-template-columns: 1fr; } }
</style>
