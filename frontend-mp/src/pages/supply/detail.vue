<template>
  <div v-if="p" class="sd-wrap">
    <img :src="p.cover || '/static/prod/food.jpg'" class="hero-img" :alt="p.name" />

    <!-- 价格横条 -->
    <div class="price-strip">
      <div>
        <div style="display:flex;align-items:baseline;gap:8px">
          <span class="ps-price num">¥{{ Number(p.price || 0).toFixed(2) }}</span>
          <span class="ps-tag">普通售卖</span>
        </div>
        <div style="font-size:11px;opacity:0.9;margin-top:2px">已售 {{ p.sales || 0 }} 件 · 库存 {{ p.stock }} 件</div>
      </div>
      <div style="text-align:right;font-size:11px;opacity:0.92">
        <div>{{ p.city || '同城' }} · {{ p.shelterName || '公益救助站' }}</div>
        <div style="margin-top:2px">🚚 救助站直发</div>
      </div>
    </div>

    <div class="mp-page">
      <div class="mp-card">
        <div style="display:flex;align-items:center;gap:6px;margin-bottom:6px">
          <span class="mp-tag green">{{ p.category }}</span>
          <strong style="font-size:16px">{{ p.name }}</strong>
        </div>
        <div class="muted" style="font-size:12px;margin-bottom:8px">
          {{ p.shelterName || '公益救助站' }} · 售出所得将用于流浪动物救助
        </div>
        <div class="trust-row">
          <span>✓ 正品保障</span><span>✓ 救助站直发</span><span>✓ 支持公益</span><span>✓ 售后无忧</span>
        </div>
      </div>

      <div class="mp-card">
        <strong style="font-size:14px;display:block;margin-bottom:8px">商品详情</strong>
        <div class="detail-text">{{ p.detail || '由公益救助站精选的宠物日常用品，品质可靠，让毛孩子吃得更安心、过冬更温暖。' }}</div>
      </div>

      <div class="mp-card">
        <div class="row-between" style="margin-bottom:10px">
          <strong style="font-size:14px">购买数量</strong>
          <div class="stepper">
            <button :disabled="qty <= 1" @click="qty > 1 && qty--">−</button>
            <span class="num">{{ qty }}</span>
            <button :disabled="qty >= maxQty" @click="qty < maxQty && qty++">＋</button>
          </div>
        </div>
        <div class="muted" style="font-size:12px">
          小计：<span class="num" style="color:var(--color-primary);font-weight:700">¥{{ total.toFixed(2) }}</span>
          <span v-if="maxQty < 99">（最多可购 {{ maxQty }} 件）</span>
        </div>
      </div>

      <div class="mp-card">
        <strong style="font-size:14px;display:block;margin-bottom:8px">收货信息</strong>
        <input v-model="form.receiver" class="mp-input" placeholder="收货人" maxlength="32" style="margin-bottom:8px" />
        <input v-model="form.receiverPhone" class="mp-input" placeholder="手机号" maxlength="11" style="margin-bottom:8px" />
        <input v-model="form.address" class="mp-input" placeholder="收货地址（省市区 + 详细地址）" maxlength="128" />
      </div>
    </div>

    <div class="bottom-bar">
      <router-link to="/pages/supply/orders" class="b-ic"><span>📋</span><small>用品订单</small></router-link>
      <button class="mp-btn mp-btn-primary" style="flex:1" :disabled="loading || p.stock <= 0" @click="onBuy">
        {{ p.stock <= 0 ? '已售罄' : loading ? '提交中...' : `立即购买 ¥${total.toFixed(2)}` }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, getUser, toast } from '@/utils/request'

const route = useRoute()
const router = useRouter()
const p = ref(null)
const loading = ref(false)
const qty = ref(1)
const user = getUser() || {}
const isPlainPhone = (v) => /^1[3-9]\d{9}$/.test(String(v || '').trim())
const form = reactive({
  receiver: user.nickname || '',
  receiverPhone: isPlainPhone(user.phone) ? user.phone : '',
  address: user.city ? `${user.city}` : '',
})

const maxQty = computed(() => Math.min(99, Math.max(1, p.value?.stock ?? 1)))
const total = computed(() => Number(p.value?.price || 0) * qty.value)

onMounted(async () => {
  p.value = await http.get(`/api/mall/supplies/${route.query.id}`)
})

async function onBuy() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (p.value.stock <= 0) { toast('商品已售罄'); return }
  if (!form.receiver.trim()) { toast('请填写收货人'); return }
  if (!/^1[3-9]\d{9}$/.test(form.receiverPhone.trim())) { toast('请填写正确的手机号'); return }
  if (!form.address.trim()) { toast('请填写收货地址'); return }
  loading.value = true
  try {
    const order = await http.post(`/api/mall/supplies/${p.value.id}/orders`, {
      quantity: qty.value,
      receiver: form.receiver.trim(),
      receiverPhone: form.receiverPhone.trim(),
      address: form.address.trim(),
    })
    toast(order?.status === 0 ? '下单成功，请尽快完成支付' : '下单成功，等待救助站发货')
    router.replace('/pages/supply/orders')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.sd-wrap { padding-bottom: 68px; }
.hero-img { width: 100%; height: 250px; object-fit: cover; display: block; }
.price-strip {
  display: flex; align-items: center; justify-content: space-between; padding: 12px 14px;
  background: linear-gradient(90deg, #F59749 0%, #FBA85E 100%); color: #fff;
}
.ps-price { font-size: 26px; font-weight: 800; }
.ps-tag { font-size: 10px; padding: 1px 7px; border-radius: 999px; background: rgba(255,255,255,0.28); }
.trust-row { display: flex; justify-content: space-between; font-size: 11px; color: var(--color-brand-green); }
.detail-text { font-size: 13px; line-height: 1.7; color: var(--color-text-secondary); white-space: pre-wrap; word-break: break-word; }
.stepper { display: inline-flex; align-items: center; gap: 12px; }
.stepper button {
  width: 28px; height: 28px; border-radius: 8px; border: 1px solid var(--color-border-default);
  background: #fff; color: var(--color-text-primary); font-size: 16px; line-height: 1; cursor: pointer;
}
.stepper button:disabled { opacity: 0.4; }
.stepper span { min-width: 20px; text-align: center; font-weight: 700; }
.bottom-bar {
  position: sticky; bottom: 0; background: #fff; border-top: 1px solid var(--color-border-default);
  padding: 10px 14px; display: flex; align-items: center; gap: 14px;
}
.b-ic { display: flex; flex-direction: column; align-items: center; font-size: 11px; color: var(--color-text-secondary); min-width: 48px; }
.b-ic span { font-size: 18px; }
</style>
