<template>
  <div v-if="act" class="fd-wrap">
    <img :src="act.cover || '/static/prod/food.jpg'" class="hero-img" :alt="act.title" />

    <!-- M09 橙色补贴价横条 -->
    <div class="price-strip">
      <div>
        <div class="ps-tag">公益补贴价</div>
        <div style="display:flex;align-items:baseline;gap:8px">
          <span class="ps-price num">¥{{ Number(act.flashPrice || 0).toFixed(2) }}</span>
          <span class="ps-orig num">原价 ¥{{ Number(act.originalPrice || 0).toFixed(2) }}</span>
        </div>
      </div>
      <div style="text-align:right">
        <div style="font-size:11px;opacity:0.9">剩余 {{ act.remainStock }} / {{ act.totalStock }} 份</div>
        <div class="ps-prog"><div class="ps-fill" :style="{ width: pct + '%' }"></div></div>
      </div>
    </div>

    <div class="mp-page">
      <div class="mp-card">
        <div style="display:flex;align-items:center;gap:6px;margin-bottom:6px">
          <span class="mp-tag green">爱心定制</span>
          <strong style="font-size:16px">{{ act.title }}</strong>
        </div>
        <div class="muted" style="font-size:12px;margin-bottom:10px">{{ act.productName }} · 公益补贴全额用于流浪动物救助</div>
        <div class="warn-strip">⚠️ 每人限购 {{ act.limitPerUser }} 份 · 抢购成功后将自动生成订单</div>
        <div class="trust-row">
          <span>✓ 公益保障</span><span>✓ 流浪救助</span><span>✓ 正品直供</span><span>✓ 透明公示</span>
        </div>
      </div>

      <div class="mp-card">
        <strong style="font-size:14px;display:block;margin-bottom:8px">收货信息</strong>
        <input v-model="form.receiver" class="mp-input" placeholder="收货人" style="margin-bottom:8px" />
        <input v-model="form.receiverPhone" class="mp-input" placeholder="手机号" maxlength="11" style="margin-bottom:8px" />
        <input v-model="form.address" class="mp-input" placeholder="收货地址" />
      </div>
    </div>

    <div class="bottom-bar">
      <router-link to="/pages/order/list" class="b-ic"><span>📋</span><small>公益订单</small></router-link>
      <button class="mp-btn mp-btn-primary" style="flex:1" :disabled="loading || !canGrab" @click="onGrab">
        {{ loading ? '抢购中...' : (canGrab ? `立即抢购 ¥${Number(act.flashPrice || 0).toFixed(2)}` : grabUnavailableText) }}
      </button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, toast } from '@/utils/request'

const route = useRoute()
const router = useRouter()
const act = ref(null)
const loading = ref(false)
const form = reactive({ receiver: '', receiverPhone: '', address: '' })
const canGrab = computed(() => act.value?.phase === 'ONGOING' && Number(act.value?.remainStock) > 0)
const grabUnavailableText = computed(() => act.value?.phase === 'NOT_WARMED' ? '活动暂不可抢，请联系管理员' : (act.value?.phase === 'NOT_STARTED' ? '活动尚未开始' : '当前不可抢购'))
const pct = computed(() => (!act.value?.totalStock ? 0 : Math.min(100, Math.round(((act.value.totalStock - act.value.remainStock) / act.value.totalStock) * 100))))

onMounted(async () => { act.value = await http.get(`/api/mall/activities/${route.query.id}`) })

async function onGrab() {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (!form.receiver.trim()) return toast('请填写收货人')
  if (!/^1[3-9]\d{9}$/.test(form.receiverPhone.trim())) return toast('请填写正确的 11 位手机号')
  if (!form.address.trim()) return toast('请填写收货地址')
  loading.value = true
  try {
    const res = await http.post(`/api/mall/flash/${route.query.id}/grab`, form)
    router.replace({
      path: '/pages/flash/result',
      query: { state: res.state, orderNo: res.orderNo || '', msg: res.message || '', title: act.value?.title || '', price: act.value?.flashPrice ?? 0 },
    })
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.fd-wrap { padding-bottom: 68px; }
.hero-img { width: 100%; height: 260px; object-fit: cover; display: block; }
.price-strip {
  display: flex; align-items: center; justify-content: space-between; padding: 12px 14px;
  background: linear-gradient(90deg, #F59749 0%, #FBA85E 100%); color: #fff;
}
.ps-tag { display: inline-block; font-size: 10px; padding: 1px 7px; border-radius: 999px; background: rgba(255,255,255,0.28); margin-bottom: 3px; }
.ps-price { font-size: 26px; font-weight: 800; }
.ps-orig { font-size: 12px; text-decoration: line-through; opacity: 0.85; }
.ps-prog { width: 100px; height: 6px; border-radius: 999px; background: rgba(255,255,255,0.35); overflow: hidden; margin-top: 5px; }
.ps-fill { height: 100%; background: #fff; }
.warn-strip {
  padding: 8px 10px; border-radius: 8px; background: #FFF8EE; border: 1px solid #f4d9b8;
  font-size: 12px; color: #A66524; margin-bottom: 10px;
}
.trust-row { display: flex; justify-content: space-between; font-size: 11px; color: var(--color-brand-green); }
.bottom-bar {
  position: sticky; bottom: 0; background: #fff; border-top: 1px solid var(--color-border-default);
  padding: 10px 14px; display: flex; align-items: center; gap: 14px;
}
.b-ic { display: flex; flex-direction: column; align-items: center; font-size: 11px; color: var(--color-text-secondary); min-width: 48px; }
.b-ic span { font-size: 18px; }
</style>
