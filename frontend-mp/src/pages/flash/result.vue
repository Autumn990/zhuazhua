<template>
  <div class="mp-page result-wrap">
    <!-- M10: 异步处理中 -->
    <div v-if="state === 'ASYNC_PROCESSING'" class="mp-card center-card">
      <div class="ring-icon processing"><BrandLogo :size="48" /></div>
      <h2>抢购资格已锁定，正在为您创建公益订单…</h2>
      <p class="secondary desc">订单正在生成中，通常需要 2–5 秒，请勿重复点击</p>
      <div v-if="title" class="item-pill">🎁 {{ title }} · 公益价 ¥{{ price }} · 限购 1 份</div>
      <div class="steps">
        <div class="step done"><span>✓</span>1. 资格校验通过</div>
        <div class="step curr"><span>•••</span>2. 正在创建订单</div>
        <div class="step"><span>3</span>3. 进入公益订单</div>
      </div>
      <div v-if="orderNo" class="muted" style="font-size:11px;margin:10px 0">订单号：{{ orderNo }}</div>
      <button class="mp-btn mp-btn-primary" style="margin-bottom:10px" @click="checkStatus">刷新订单状态</button>
      <router-link to="/pages/order/list" class="mp-btn mp-btn-outline">前往我的公益订单</router-link>
    </div>

    <!-- M10-B1: 成功 -->
    <div v-else-if="state === 'SUCCESS'" class="mp-card center-card">
      <div class="ring-icon success">✓</div>
      <h2 style="color:var(--color-brand-green)">抢购成功</h2>
      <p class="secondary desc">公益订单已生成 · {{ orderNo }}<br />当前状态：待发货</p>
      <router-link to="/pages/order/list" class="mp-btn mp-btn-primary">查看公益订单</router-link>
    </div>

    <!-- P0-3: 待支付 -->
    <div v-else-if="state === 'WAIT_PAY'" class="mp-card center-card">
      <div class="ring-icon warn">¥</div>
      <h2 style="color:var(--color-primary-active)">抢购成功，请前往支付</h2>
      <p class="secondary desc">订单已生成 · {{ orderNo }}<br />请在「我的公益订单」中完成支付或取消</p>
      <router-link to="/pages/order/list" class="mp-btn mp-btn-primary">前往支付订单</router-link>
    </div>

    <!-- M10-B1: 失败 / 已取消 -->
    <div v-else-if="state === 'FAILED' || state === 'CANCELLED'" class="mp-card center-card">
      <div class="ring-icon danger">✕</div>
      <h2 style="color:var(--color-danger)">{{ state === 'CANCELLED' ? '订单已取消' : '抢购失败' }}</h2>
      <p class="secondary desc">{{ msg || '订单创建失败或已取消，抢购资格已自动释放' }}</p>
      <router-link to="/pages/flash/index" class="mp-btn mp-btn-outline">返回抢购页</router-link>
    </div>

    <!-- M10-B2: 已限购 -->
    <div v-else-if="state === 'LIMITED'" class="mp-card center-card">
      <div class="ring-icon warn">1</div>
      <h2>已达到限购数量</h2>
      <p class="secondary desc">{{ msg || '公益补贴商品每人限购 1 份，您已成功参与过本场活动' }}</p>
      <router-link to="/pages/order/list" class="mp-btn mp-btn-outline">查看我的公益订单 →</router-link>
    </div>

    <!-- M10-B2: 已售罄 -->
    <div v-else-if="state === 'SOLD_OUT'" class="mp-card center-card">
      <div class="ring-icon danger">📦</div>
      <h2>已售罄</h2>
      <p class="secondary desc">{{ msg || '本场公益物资已全部抢光，感谢您的爱心关注' }}</p>
      <router-link to="/pages/flash/index" class="mp-btn mp-btn-primary">看看其他公益物资</router-link>
    </div>

    <!-- 超时仅停止自动轮询；订单状态仍未知，可由用户手动刷新确认 -->
    <div v-else-if="state === 'POLL_TIMEOUT'" class="mp-card center-card">
      <div class="ring-icon warn">…</div>
      <h2>订单仍在处理中</h2>
      <p class="secondary desc">暂未收到最终状态，请稍后手动刷新或前往订单列表确认。请勿重复抢购。</p>
      <button class="mp-btn mp-btn-primary" style="margin-bottom:10px" @click="checkStatus">刷新订单状态</button>
      <router-link to="/pages/order/list" class="mp-btn mp-btn-outline">前往我的公益订单</router-link>
    </div>

    <!-- M10-B2: 未开始 / 已结束 / 未预热 -->
    <div v-else class="mp-card center-card">
      <div class="ring-icon warn">⏰</div>
      <h2>{{ state === 'ENDED' ? '活动已结束' : '活动未开始' }}</h2>
      <p class="secondary desc">{{ msg || '请关注后续场次开抢时间' }}</p>
      <router-link to="/pages/flash/index" class="mp-btn mp-btn-primary">返回公益抢购</router-link>
    </div>

    <div class="muted" style="text-align:center;font-size:11px;margin-top:16px">🐾 爪爪星球 · 让每一份相遇，都成为温暖的开始</div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import http from '@/utils/request'
import BrandLogo from '@/components/BrandLogo.vue'

const route = useRoute()
const state = ref(route.query.state || 'ASYNC_PROCESSING')
const orderNo = ref(route.query.orderNo || '')
const msg = ref(route.query.msg || '')
const title = ref(route.query.title || '')
const price = ref(route.query.price || '0.00')
let timer = null
let polling = false
let pollStartedAt = 0
const POLL_INTERVAL_MS = 1000
const POLL_MAX_MS = 60000

async function checkStatus() {
  if (!orderNo.value || polling) return
  polling = true
  try {
    const st = await http.get(`/api/orders/${orderNo.value}/status`)
    if (st.status === 'WAIT_PAY') {
      state.value = 'WAIT_PAY'
      clearTimeout(timer)
      timer = null
    } else if (st.status === 'PENDING_SHIP' || st.status === 'SHIPPED' || st.status === 'DONE') {
      state.value = 'SUCCESS'
      clearTimeout(timer)
      timer = null
    } else if (st.status === 'FAILED' || st.status === 'CANCELLED') {
      state.value = st.status
      msg.value = st.failReason || (st.status === 'CANCELLED' ? '订单已取消，抢购资格已释放' : '订单创建失败，抢购资格已释放')
      clearTimeout(timer)
      timer = null
    }
  } catch { /* transient failure: keep status unknown and retry until the bounded timeout */ }
  finally {
    polling = false
    if (state.value === 'ASYNC_PROCESSING') {
      if (Date.now() - pollStartedAt >= POLL_MAX_MS) {
        state.value = 'POLL_TIMEOUT'
      } else {
        timer = setTimeout(checkStatus, POLL_INTERVAL_MS)
      }
    }
  }
}

onMounted(() => {
  if (state.value === 'ASYNC_PROCESSING' && orderNo.value) {
    pollStartedAt = Date.now()
    checkStatus()
  }
})
onBeforeUnmount(() => clearTimeout(timer))
</script>

<style scoped>
.result-wrap { padding-top: 24px; }
.center-card { text-align: center; padding: 28px 20px; }
.center-card h2 { margin: 12px 0 8px; font-size: 18px; }
.desc { font-size: 13px; line-height: 1.6; margin: 0 0 16px; }
.ring-icon {
  width: 72px; height: 72px; border-radius: 50%; margin: 0 auto;
  display: flex; align-items: center; justify-content: center; font-size: 32px; font-weight: 700;
}
.ring-icon.processing { background: var(--color-info-bg); color: var(--color-info); border: 3px solid #9cc2df; }
.ring-icon.success { background: var(--color-brand-green); color: #fff; }
.ring-icon.danger { background: var(--color-danger); color: #fff; }
.ring-icon.warn { background: var(--color-primary-soft); color: var(--color-primary-active); border: 2px solid var(--color-primary); }
.item-pill {
  font-size: 12px; padding: 8px 12px; border-radius: 10px;
  background: var(--color-bg-subtle); border: 1px solid var(--color-border-default); margin-bottom: 16px;
}
.steps { display: flex; justify-content: space-between; font-size: 11px; color: var(--color-text-muted); margin: 12px 0 14px; }
.step { display: flex; flex-direction: column; align-items: center; gap: 4px; flex: 1; }
.step span {
  width: 24px; height: 24px; border-radius: 50%; border: 1.5px solid var(--color-border-strong);
  display: flex; align-items: center; justify-content: center; font-weight: 700;
}
.step.done { color: var(--color-brand-green); }
.step.done span { border-color: var(--color-brand-green); background: var(--color-brand-green-soft); }
.step.curr { color: var(--color-primary); }
.step.curr span { border-color: var(--color-primary); background: var(--color-primary-soft); }
</style>
