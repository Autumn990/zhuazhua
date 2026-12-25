<template>
  <div class="container">
    <div style="margin-bottom:14px"><router-link to="/supplies" class="muted">← 返回宠物用品商城</router-link></div>

    <div v-if="p" class="detail-grid">
      <div class="card pic-box">
        <img :src="p.cover || '/static/prod/food.jpg'" :alt="p.name" class="sup-img" />
      </div>
      <div class="card info-box">
        <span class="tag tag-green">{{ p.category }}</span>
        <span class="tag tag-orange" style="margin-left:6px">普通售卖</span>
        <h1 style="margin:10px 0 6px">{{ p.name }}</h1>
        <div class="muted" style="font-size:13px">
          📍 {{ p.city || '同城' }} · {{ p.shelterName || '公益救助站' }} 直发
        </div>

        <div class="price-bar">
          <span class="fp num">¥{{ Number(p.price || 0).toFixed(2) }}</span>
          <span class="muted" style="font-size:13px">已售 {{ p.sales || 0 }} 件 · 库存 {{ p.stock }} 件</span>
        </div>

        <div class="detail-text">{{ p.detail || '由公益救助站精选的宠物日常用品，品质可靠，让毛孩子吃得更安心、过冬更温暖。' }}</div>

        <div class="qty-row">
          <span style="font-size:13px;font-weight:600">购买数量</span>
          <div class="stepper">
            <button :disabled="qty <= 1" @click="qty > 1 && qty--">−</button>
            <span class="num">{{ qty }}</span>
            <button :disabled="qty >= maxQty" @click="qty < maxQty && qty++">＋</button>
          </div>
          <span class="muted" style="font-size:12px">小计 <strong class="num" style="color:var(--color-primary)">¥{{ total.toFixed(2) }}</strong></span>
        </div>

        <div class="addr-form">
          <input v-model="form.receiver" class="input" placeholder="收货人姓名" maxlength="32" />
          <input v-model="form.receiverPhone" class="input" placeholder="收货手机号" maxlength="11" />
          <input v-model="form.address" class="input" placeholder="收货地址（省市区 + 详细地址）" maxlength="128" />
        </div>

        <button class="btn btn-primary" style="width:100%;margin-top:14px" :disabled="buying || p.stock <= 0" @click="onBuy">
          {{ p.stock <= 0 ? '已售罄' : buying ? '正在提交...' : `🛍️ 立即购买 ¥${total.toFixed(2)}` }}
        </button>
        <div class="muted" style="font-size:12px;margin-top:10px;text-align:center">
          下单后由救助站发货，可在 <router-link to="/supplies/orders" style="color:var(--color-primary)">我的用品订单</router-link> 查看物流
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const p = ref(null)
const buying = ref(false)
const qty = ref(1)
const isPlainPhone = (v) => /^1[3-9]\d{9}$/.test(String(v || '').trim())
const form = reactive({
  receiver: userStore.user?.nickname || '',
  receiverPhone: isPlainPhone(userStore.user?.phone) ? userStore.user.phone : '',
  address: userStore.user?.city ? `${userStore.user.city}` : '',
})

const maxQty = computed(() => Math.min(99, Math.max(1, p.value?.stock ?? 1)))
const total = computed(() => Number(p.value?.price || 0) * qty.value)

onMounted(async () => {
  p.value = await http.get(`/api/mall/supplies/${route.params.id}`)
  if (userStore.isLoggedIn && !form.receiverPhone) {
    try {
      const me = await http.get('/api/user/me')
      form.receiver = form.receiver || me.nickname || ''
      if (isPlainPhone(me.phone)) form.receiverPhone = me.phone
      form.address = form.address || (me.city ? `${me.city}` : '')
    } catch { /* ignore */ }
  }
})

async function onBuy() {
  if (!userStore.isLoggedIn) {
    toast('请先登录后购买')
    return router.push(`/login?redirect=${encodeURIComponent(route.fullPath)}`)
  }
  if (p.value.stock <= 0) { toast('商品已售罄'); return }
  if (!form.receiver.trim()) { toast('请填写收货人'); return }
  if (!/^1[3-9]\d{9}$/.test(form.receiverPhone.trim())) { toast('请填写正确的手机号'); return }
  if (!form.address.trim()) { toast('请填写收货地址'); return }
  buying.value = true
  try {
    const order = await http.post(`/api/mall/supplies/${p.value.id}/orders`, {
      quantity: qty.value,
      receiver: form.receiver.trim(),
      receiverPhone: form.receiverPhone.trim(),
      address: form.address.trim(),
    })
    toast(order?.status === 0 ? '下单成功，请尽快完成支付' : '下单成功，等待救助站发货')
    router.push('/supplies/orders')
  } finally {
    buying.value = false
  }
}
</script>

<style scoped>
.detail-grid { display: grid; grid-template-columns: 1fr 1.2fr; gap: 22px; }
.pic-box { min-height: 380px; overflow: hidden; }
.sup-img { width: 100%; height: 100%; min-height: 380px; object-fit: cover; display: block; }
.info-box { padding: 28px; }
.price-bar {
  display: flex; align-items: baseline; gap: 12px; margin: 16px 0;
  padding: 12px 16px; border-radius: var(--radius-md); background: var(--color-primary-soft);
}
.fp { font-size: 30px; font-weight: 800; color: var(--color-primary); }
.detail-text {
  font-size: 14px; line-height: 1.7; color: var(--color-text-secondary);
  white-space: pre-wrap; word-break: break-word; margin-bottom: 16px;
}
.qty-row { display: flex; align-items: center; gap: 14px; margin-bottom: 14px; }
.stepper { display: inline-flex; align-items: center; gap: 10px; }
.stepper button {
  width: 28px; height: 28px; border-radius: 8px; border: 1px solid var(--color-border-default);
  background: #fff; color: var(--color-text-primary); font-size: 16px; line-height: 1; cursor: pointer;
}
.stepper button:disabled { opacity: 0.4; cursor: not-allowed; }
.stepper span { min-width: 20px; text-align: center; font-weight: 700; }
.addr-form { display: flex; flex-direction: column; gap: 8px; }
@media (max-width: 820px) { .detail-grid { grid-template-columns: 1fr; } }
</style>
