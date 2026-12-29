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

        <div class="addr-card" @click="openSelectAddress">
          <template v-if="selectedAddr">
            <div class="addr-card-top">
              <span class="addr-pin">📍</span>
              <strong>{{ selectedAddr.receiver }}</strong>
              <span class="muted num">{{ selectedAddr.receiverPhone }}</span>
              <span v-if="selectedAddr.isDefault === 1" class="tag tag-green">默认</span>
              <span v-if="selectedAddr.tag" class="tag tag-orange">{{ selectedAddr.tag }}</span>
              <span class="addr-switch">切换地址 ›</span>
            </div>
            <div class="addr-card-detail">{{ selectedAddr.address }}</div>
          </template>
          <template v-else>
            <div class="addr-card-empty">
              <span>📍 {{ userStore.isLoggedIn ? '暂未选择配送地址，点击添加 / 选择' : '登录后自动加载您的默认收货地址' }}</span>
              <span class="addr-switch">{{ userStore.isLoggedIn ? '去选择 ›' : '去登录 ›' }}</span>
            </div>
          </template>
        </div>

        <button class="btn btn-primary" style="width:100%;margin-top:14px" :disabled="grabbing || polling || !canGrab" @click="onGrabClick">
          {{ grabBtnText }}
        </button>

        <AddressPickerModal
          v-model="pickerOpen"
          :addresses="addresses"
          :selected-id="selectedAddrId"
          :mode="pickerMode"
          confirm-text="确认地址并立即抢购"
          :submitting="grabbing"
          :summary="{ title: act.title, subtitle: `每人限购 ${act.limitPerUser} 份`, priceText: `¥${Number(act.flashPrice || 0).toFixed(2)}` }"
          @select="onSelectAddr"
          @confirm="doGrab"
          @refresh="loadAddresses"
        />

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
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'
import AddressPickerModal from '@/components/AddressPickerModal.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const act = ref(null)
const grabbing = ref(false)
const polling = ref(false)
const orderNo = ref('')
const resultState = ref(null)
const addresses = ref([])
const selectedAddrId = ref(null)
const pickerOpen = ref(false)
const pickerMode = ref('confirm')
let pollTimer = null
let pollToken = 0

const selectedAddr = computed(() => addresses.value.find((a) => a.id === selectedAddrId.value) || null)
const canGrab = computed(() => !!act.value && act.value.phase === 'ONGOING' && Number(act.value.remainStock) > 0)
const grabBtnText = computed(() => {
  if (grabbing.value) return '正在抢购...'
  if (polling.value) return '订单创建中...'
  if (!act.value) return '加载中...'
  if (Number(act.value.remainStock) <= 0) return '已售罄'
  if (act.value.phase === 'NOT_STARTED') return '活动尚未开始'
  if (act.value.phase === 'ENDED') return '活动已结束'
  if (act.value.phase === 'CLOSED') return '活动已关闭'
  if (act.value.phase !== 'ONGOING') return '暂不可抢购'
  return '⚡ 立即抢购'
})

const phaseText = { ONGOING: '进行中', NOT_STARTED: '待开始', NOT_WARMED: '暂不可抢', ENDED: '已结束', SOLD_OUT: '已售罄', CLOSED: '已关闭', DRAFT: '未发布' }
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load() {
  act.value = await http.get(`/api/mall/activities/${route.params.id}`)
}

async function loadAddresses() {
  if (!userStore.isLoggedIn) {
    addresses.value = []
    selectedAddrId.value = null
    return
  }
  try {
    addresses.value = (await http.get('/api/addresses')) || []
    if (!selectedAddrId.value || !addresses.value.some((a) => a.id === selectedAddrId.value)) {
      const def = addresses.value.find((a) => a.isDefault === 1) || addresses.value[0]
      selectedAddrId.value = def ? def.id : null
    }
  } catch { /* ignore */ }
}

function openSelectAddress() {
  if (!userStore.isLoggedIn) {
    toast('请先登录后选择收货地址')
    return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  }
  pickerMode.value = 'select'
  pickerOpen.value = true
}

function onSelectAddr(addr) {
  selectedAddrId.value = addr.id
}

async function onGrabClick() {
  if (!userStore.isLoggedIn) {
    toast('请先登录后抢购')
    return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  }
  if (!addresses.value.length) await loadAddresses()
  pickerMode.value = 'confirm'
  pickerOpen.value = true
}

function stopPoll() {
  pollToken += 1
  if (pollTimer) {
    clearTimeout(pollTimer)
    pollTimer = null
  }
  polling.value = false
}

async function doGrab(addr) {
  if (!addr) return toast('请选择配送地址')
  if (!canGrab.value) return toast('当前活动不可抢购')
  selectedAddrId.value = addr.id
  grabbing.value = true
  resultState.value = null
  orderNo.value = ''
  stopPoll()
  try {
    const res = await http.post(`/api/mall/flash/${route.params.id}/grab`, {
      receiver: addr.receiver,
      receiverPhone: addr.receiverPhone,
      address: addr.address,
    })
    pickerOpen.value = false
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
  stopPoll()
  const token = pollToken
  polling.value = true
  let count = 0

  async function tick() {
    if (token !== pollToken) return
    count += 1
    try {
      const st = await http.get(`/api/orders/${no}/status`)
      if (token !== pollToken) return
      if (st.status === 'WAIT_PAY') {
        stopPoll()
        resultState.value = {
          cls: 'warn', title: '⏳ 抢购成功，请前往订单完成支付',
          desc: '订单已生成但尚未支付，请在「我的公益订单」中完成支付或取消。', goOrders: true,
        }
        load()
        return
      } else if (st.status === 'PENDING_SHIP' || st.status === 'SHIPPED' || st.status === 'DONE') {
        stopPoll()
        resultState.value = {
          cls: 'success', title: '🎉 抢购成功！订单已创建',
          desc: '订单当前状态：待发货，请留意物流通知。', goOrders: true,
        }
        load()
        return
      } else if (st.status === 'FAILED' || st.status === 'CANCELLED') {
        stopPoll()
        resultState.value = { cls: 'fail', title: '创建失败', desc: st.failReason || '已退回抢购资格，请重试' }
        load()
        return
      }
    } catch { /* retry */ }
    if (count >= 20) {
      stopPoll()
      resultState.value = {
        cls: 'warn', title: '订单仍在处理中',
        desc: '暂未收到最终状态，请稍后手动刷新或前往订单列表确认，请勿重复抢购。',
        retryPoll: true,
      }
      return
    }
    pollTimer = setTimeout(tick, 800)
  }

  pollTimer = setTimeout(tick, 800)
}

onMounted(() => { load(); loadAddresses() })
onBeforeUnmount(stopPoll)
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
.addr-card {
  padding: 12px 14px; border-radius: var(--radius-md); border: 1.5px solid var(--color-border-default);
  background: var(--color-bg-subtle); cursor: pointer; transition: border-color var(--transition-fast), background var(--transition-fast);
}
.addr-card:hover { border-color: var(--color-primary); background: #FFF9F2; }
.addr-card-top { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; font-size: 14px; margin-bottom: 4px; }
.addr-pin { font-size: 14px; }
.addr-card-detail { font-size: 13px; color: var(--color-text-secondary); line-height: 1.5; padding-left: 22px; }
.addr-card-empty { display: flex; align-items: center; justify-content: space-between; font-size: 13px; color: var(--color-text-secondary); }
.addr-switch { margin-left: auto; font-size: 12px; color: var(--color-primary); font-weight: 600; white-space: nowrap; }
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
