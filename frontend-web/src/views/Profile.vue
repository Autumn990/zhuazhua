<template>
  <div class="container">
    <div v-if="!userStore.isLoggedIn" class="empty-box">
      <p>登录后管理您的领养申请、公益订单、每日签到与消息通知</p>
      <router-link :to="'/login?redirect=/profile'" class="btn btn-primary">立即登录</router-link>
    </div>

    <div v-else class="profile-grid">
      <aside class="card side-card">
        <div class="u-big">{{ (userStore.user?.nickname || '爪').slice(0, 1) }}</div>
        <h2 style="margin:10px 0 4px">{{ userStore.user?.nickname }}</h2>
        <div class="muted" style="font-size:13px">{{ userStore.user?.city || '未设置城市' }} · 积分 <strong class="num">{{ signInfo?.points ?? userStore.user?.points ?? 0 }}</strong></div>

        <div class="side-stats">
          <router-link to="/profile?tab=adoptions" class="ss-item"><strong class="num">{{ adoptions.length }}</strong><span>我的领养</span></router-link>
          <router-link :to="`/users/${uid}/follows?type=following`" class="ss-item"><strong class="num">{{ counts.following }}</strong><span>我的关注</span></router-link>
          <router-link :to="`/users/${uid}`" class="ss-item"><strong class="num">{{ counts.posts }}</strong><span>我的动态</span></router-link>
          <router-link to="/profile?tab=sign" class="ss-item"><strong class="num">{{ signInfo?.points ?? 0 }}</strong><span>我的积分</span></router-link>
        </div>

        <div class="sign-mini">
          <div style="flex:1;text-align:left">
            <div style="font-weight:700;font-size:13px">📅 每日签到</div>
            <div class="muted" style="font-size:12px;margin-top:2px">
              {{ signInfo?.signedToday ? `今日已签到 · 连续 ${signInfo.continuousDays} 天` : `已连续签到 ${signInfo?.continuousDays || 0} 天` }}
            </div>
          </div>
          <button class="btn btn-primary btn-sm" :disabled="signInfo?.signedToday" @click="onSign">
            {{ signInfo?.signedToday ? '已签到' : '去签到 +5' }}
          </button>
        </div>

        <div class="side-nav">
          <button v-for="t in tabs" :key="t.k" :class="{ active: tab === t.k }" @click="tab = t.k">
            {{ t.l }}<span v-if="t.k === 'messages' && unread > 0" class="red-badge">{{ unread }}</span>
          </button>
          <router-link to="/my-pets" class="side-link">🐾 我的发布</router-link>
          <router-link to="/supplies/orders" class="side-link">🛍️ 宠物用品订单</router-link>
          <router-link :to="`/users/${uid}`" class="side-link">🏠 我的主页</router-link>
          <router-link :to="`/users/${uid}/follows?type=following`" class="side-link">🧡 我的关注 / 粉丝</router-link>
          <button class="side-link" @click="openNotice">📜 领养须知</button>
          <button class="danger" @click="onLogout">退出登录</button>
        </div>
      </aside>

      <section class="card main-panel">
        <!-- 我的领养申请 -->
        <template v-if="tab === 'adoptions'">
          <h3 style="margin-top:0">我的领养申请</h3>
          <div v-if="adoptions.length" class="row-list">
            <div v-for="a in adoptions" :key="a.application.id" class="item-box">
              <div class="banner" :class="a.application.status === 1 ? 'green' : a.application.status === 2 ? 'red' : a.application.status === 3 ? 'gray' : 'orange'">
                {{ { 0: '⏳ 审核中 · 预计 1–2 个工作日内完成', 1: '🎉 恭喜，您的领养申请已通过', 2: '✕ 很遗憾，本次申请未通过', 3: '已撤回本次领养申请' }[a.application.status] || '已取消' }}
              </div>
              <div class="order-top" style="margin-top:12px">
                <div style="display:flex;align-items:center;gap:12px">
                  <img :src="a.petCover || '/static/pet/orange.jpg'" class="a-pic" alt="" />
                  <div>
                    <strong style="font-size:15px">{{ a.petName }}</strong>
                    <div class="muted" style="font-size:12px">单号：{{ a.application.appNo }}</div>
                    <div class="muted" style="font-size:12px">提交时间：{{ fmt(a.application.createTime) }}</div>
                  </div>
                </div>
                <span class="tag" :class="a.application.status === 1 ? 'tag-green' : a.application.status === 2 ? 'tag-red' : a.application.status === 3 ? '' : 'tag-orange'">
                  {{ { 0: '审核中', 1: '已通过', 2: '已驳回', 3: '已取消' }[a.application.status] }}
                </span>
              </div>

              <div class="timeline">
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

              <div style="margin-top:10px;display:flex;gap:8px;flex-wrap:wrap">
                <button class="btn btn-soft btn-sm" @click="toggleTimeline(a.application.id)">
                  {{ timelines[a.application.id] ? '收起详细进度' : '查看真实进度' }}
                </button>
                <button v-if="a.application.status === 0" class="btn btn-outline btn-sm" @click="onCancelAdoption(a.application.id)">取消申请</button>
              </div>
              <div v-if="timelines[a.application.id]" class="timeline" style="margin-top:10px">
                <div v-for="tn in timelines[a.application.id]" :key="tn.id" class="tl-step done">
                  <span>✓</span>
                  <div><strong>{{ tn.node }}</strong><small>{{ tn.remark }} · {{ fmt(tn.createTime) }}</small></div>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="empty-box">暂无领养申请</div>
        </template>

        <!-- 我的公益订单 -->
        <template v-else-if="tab === 'orders'">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:10px">
            <h3 style="margin:0">我的公益订单</h3>
            <div class="ord-tabs">
              <button
                v-for="t in orderTabs"
                :key="String(t.v)"
                class="ord-tab"
                :class="{ active: orderStatus === t.v }"
                @click="switchOrderStatus(t.v)"
              >{{ t.l }}</button>
            </div>
          </div>
          <div v-if="orders.length" class="row-list" style="margin-top:14px">
            <div v-for="o in orders" :key="o.orderNo" class="item-box">
              <div class="item-top">
                <span class="muted" style="font-size:12px">订单号：{{ o.orderNo }}</span>
                <span class="tag" :class="o.statusName === 'DONE' || o.statusName === 'SHIPPED' ? 'tag-green' : o.statusName === 'FAILED' ? 'tag-red' : o.statusName === 'CANCELLED' ? '' : 'tag-orange'">
                  {{ orderSt[o.statusName] || o.statusName }}
                </span>
              </div>
              <div class="order-body">
                <img :src="o.cover || '/static/prod/food.jpg'" class="o-pic" alt="" />
                <div style="flex:1;min-width:0">
                  <strong>{{ o.productName || '公益物资' }}</strong>
                  <div class="muted" style="font-size:12px;margin:3px 0">数量：1 · 每人限购 1 份</div>
                  <div class="num" style="color:var(--color-primary);font-weight:700">实付 ¥{{ Number(o.order?.amount || 0).toFixed(2) }}</div>
                </div>
                <div style="display:flex;gap:6px;flex-wrap:wrap">
                  <button v-if="o.statusName === 'WAIT_PAY'" class="btn btn-primary btn-sm" @click="onPayOrder(o.orderNo)">立即支付</button>
                  <button v-if="o.statusName === 'WAIT_PAY' || o.statusName === 'PENDING_SHIP'" class="btn btn-outline btn-sm" @click="onCancelOrder(o.orderNo)">取消</button>
                  <button v-if="o.statusName === 'SHIPPED'" class="btn btn-green btn-sm" @click="onConfirm(o.orderNo)">确认收货</button>
                </div>
              </div>
              <div v-if="o.order?.logisticsNo" class="log-strip">🚚 物流信息：{{ o.order.logisticsCompany }} {{ o.order.logisticsNo }}</div>
              <div class="muted" style="font-size:12px;margin-top:6px">下单时间：{{ fmt(o.order?.createTime) }}</div>
            </div>
          </div>
          <div v-else class="empty-box" style="margin-top:14px">{{ orderStatus ? '该状态下暂无公益订单' : '暂无公益订单' }}</div>
          <div v-if="orderPages > 1" class="pager-bar">
            <button class="btn btn-outline btn-sm" :disabled="orderPage <= 1" @click="loadOrders(orderPage - 1)">上一页</button>
            <span class="muted" style="font-size:13px">{{ orderPage }} / {{ orderPages }}</span>
            <button class="btn btn-outline btn-sm" :disabled="orderPage >= orderPages" @click="loadOrders(orderPage + 1)">下一页</button>
          </div>
        </template>

        <!-- 消息中心 -->
        <template v-else-if="tab === 'messages'">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <h3 style="margin:0">消息中心 <span v-if="unread > 0" class="muted" style="font-size:13px;font-weight:400">（{{ unread }} 条未读）</span></h3>
            <button class="btn btn-soft btn-sm" @click="onReadAll">全部已读</button>
          </div>
          <div class="msg-cats">
            <button type="button" class="mc-item" style="border:none;background:transparent;cursor:pointer" @click="filterMessages('')">
              <span class="mc-ic orange">📬</span><small>全部消息</small>
            </button>
            <button type="button" class="mc-item" style="border:none;background:transparent;cursor:pointer" @click="filterMessages('ADOPTION')">
              <span class="mc-ic green">🐾</span><small>领养通知</small>
            </button>
            <button type="button" class="mc-item" style="border:none;background:transparent;cursor:pointer" @click="filterMessages('ORDER')">
              <span class="mc-ic orange">🎁</span><small>订单通知</small>
            </button>
            <button type="button" class="mc-item" style="border:none;background:transparent;cursor:pointer" @click="filterMessages('INTERACT')">
              <span class="mc-ic green">💬</span><small>互动消息</small>
            </button>
          </div>
          <div v-if="messages.length" class="row-list">
            <div
              v-for="m in messages"
              :key="m.id"
              class="item-box msg-row"
              :class="{ unread: !m.isRead }"
              :title="m.isRead ? '' : '点击标为已读'"
              @click="onReadOne(m)"
            >
              <span class="m-ic" :class="m.type === 'ORDER' ? 'green' : 'orange'">{{ m.type === 'ORDER' ? '🎁' : m.type === 'ADOPTION' ? '🐾' : '📢' }}</span>
              <div style="flex:1;min-width:0">
                <div class="item-top">
                  <strong>{{ m.title }} <span v-if="!m.isRead" class="unread-dot"></span></strong>
                  <span class="muted" style="font-size:12px">{{ fmt(m.createTime) }}</span>
                </div>
                <div class="secondary" style="font-size:13px;line-height:1.6">{{ m.content }}</div>
              </div>
            </div>
          </div>
          <div v-else class="empty-box" style="margin-top:12px">暂无消息</div>
          <div v-if="msgPages > 1" class="pager-bar">
            <button class="btn btn-outline btn-sm" :disabled="msgPage <= 1" @click="loadMessages(msgPage - 1)">上一页</button>
            <span class="muted" style="font-size:13px">{{ msgPage }} / {{ msgPages }}</span>
            <button class="btn btn-outline btn-sm" :disabled="msgPage >= msgPages" @click="loadMessages(msgPage + 1)">下一页</button>
          </div>
        </template>

        <!-- 每日签到 -->
        <template v-else-if="tab === 'sign'">
          <div class="sign-hero">
            <div class="big-days">已连续签到 <span class="num">{{ signInfo?.continuousDays || 0 }}</span> 天</div>
            <div class="muted" style="font-size:13px;margin-bottom:14px">当前积分：<strong class="num">{{ signInfo?.points || 0 }}</strong> · 坚持签到助力流浪动物公益能量</div>
            <button class="btn btn-primary" :disabled="signInfo?.signedToday" @click="onSign">
              {{ signInfo?.signedToday ? '✓ 今日已签到' : '今日立即签到 · 领积分' }}
            </button>
            <div class="milestones">
              <div v-for="m in [3, 7, 14, 21]" :key="m" class="ms-item" :class="{ done: (signInfo?.continuousDays || 0) >= m }">
                <span>{{ (signInfo?.continuousDays || 0) >= m ? '✓' : '·' }}</span>
                <small>连签 {{ m }} 天</small>
              </div>
            </div>
          </div>

          <div class="calendar">
            <div class="cal-top">
              <strong>📅 {{ year }} 年 {{ month }} 月</strong>
              <span class="muted" style="font-size:12px">本月已签 {{ signInfo?.monthSignedDays?.length || 0 }} 天</span>
            </div>
            <div class="cal-head"><span v-for="w in ['一','二','三','四','五','六','日']" :key="w">{{ w }}</span></div>
            <div class="cal-grid">
              <span v-for="b in leadingBlanks" :key="'b' + b"></span>
              <span
                v-for="d in daysInMonth"
                :key="d"
                class="cal-day"
                :class="{ signed: signedSet.has(d), today: d === todayDate }"
              >{{ d }}</span>
            </div>
          </div>
        </template>

        <!-- 我的收藏 -->
        <template v-else-if="tab === 'favorites'">
          <h3 style="margin-top:0">我的收藏</h3>
          <div v-if="favorites.length" class="row-list">
            <router-link v-for="fp in favorites" :key="fp.id" :to="`/pets/${fp.id}`" class="item-box" style="display:flex;align-items:center;gap:12px">
              <img :src="fp.cover || '/static/pet/orange.jpg'" class="a-pic" alt="" />
              <div style="flex:1;min-width:0">
                <strong style="font-size:15px">{{ fp.name }}</strong>
                <div class="muted" style="font-size:12px">{{ fp.species }} · {{ fp.breed || '未知品种' }} · {{ fp.ageMonth ?? '-' }} 个月</div>
              </div>
              <span class="tag" :class="fp.status === 0 ? 'tag-green' : 'tag-orange'">{{ { 0: '待领养', 1: '审核中', 2: '已领养' }[fp.status] || '-' }}</span>
            </router-link>
          </div>
          <div v-else class="empty-box">还没有收藏任何毛孩子，去领养大厅逛逛吧</div>
        </template>

        <!-- 资料编辑 -->
        <template v-else>
          <h3 style="margin-top:0">编辑个人资料</h3>
          <div style="max-width:460px;display:flex;flex-direction:column;gap:12px">
            <label>昵称<input v-model="pForm.nickname" class="input" maxlength="20" /></label>
            <label>所在城市
              <select v-model="pForm.city" class="select">
                <option value="">请选择城市</option>
                <option v-if="pForm.city && !ALL_CITIES.includes(pForm.city)" :value="pForm.city">{{ pForm.city }}</option>
                <optgroup v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
                  <option v-for="c in g.cities" :key="c" :value="c">{{ c }}</option>
                </optgroup>
              </select>
            </label>
            <label>个人简介<textarea v-model="pForm.bio" class="textarea" rows="3" maxlength="200" placeholder="介绍一下自己"></textarea></label>
            <label>联系方式
              <span class="phone-row">
                <span class="secondary">{{ phone || '未绑定' }}</span>
                <span class="tag tag-green">已保护</span>
              </span>
            </label>
            <button class="btn btn-primary" style="align-self:flex-start" @click="onSaveProfile">保存资料</button>
          </div>

          <div class="pwd-card">
            <h4 style="margin:0 0 12px">修改登录密码</h4>
            <div style="max-width:460px;display:flex;flex-direction:column;gap:12px">
              <label>原密码<input v-model="pwdForm.oldPassword" type="password" class="input" placeholder="请输入原密码" /></label>
              <label>新密码<input v-model="pwdForm.newPassword" type="password" class="input" placeholder="6~32 位新密码" /></label>
              <label>确认新密码<input v-model="pwdForm.confirmPassword" type="password" class="input" placeholder="再次输入新密码" /></label>
              <button class="btn btn-outline" style="align-self:flex-start" :disabled="pwdSaving" @click="onChangePassword">
                {{ pwdSaving ? '提交中...' : '修改密码并重新登录' }}
              </button>
            </div>
          </div>
        </template>
      </section>
    </div>

    <div v-if="noticeOpen" class="modal-mask" @click.self="noticeOpen = false">
      <div class="modal-box">
        <h3 style="margin-top:0">领养须知 <span v-if="notice" class="tag tag-green" style="margin-left:6px">当前版本 v{{ notice.versionNo }}</span></h3>
        <pre class="notice-pre">{{ notice?.content || '暂无须知' }}</pre>
        <div style="text-align:right;margin-top:16px"><button class="btn btn-primary btn-sm" @click="noticeOpen = false">我已阅读并理解</button></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { toast } from '@/api/http'
import { useUserStore } from '@/stores/user'
import { ALL_CITIES, CITY_GROUPS, normalizeCity } from '@/utils/cities'
import { syncCityFromUser } from '@/utils/city'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const tabKeys = ['adoptions', 'favorites', 'orders', 'messages', 'sign', 'edit']
const tab = ref(tabKeys.includes(route.query.tab) ? route.query.tab : 'adoptions')
const tabs = [
  { k: 'adoptions', l: '🐾 领养申请' },
  { k: 'favorites', l: '❤️ 我的收藏' },
  { k: 'orders', l: '📋 公益订单' },
  { k: 'messages', l: '💬 消息中心' },
  { k: 'sign', l: '📅 每日签到' },
  { k: 'edit', l: '✏️ 资料编辑' },
]
const orderSt = { CREATING: '订单生成中', WAIT_PAY: '待支付', PENDING_SHIP: '待发货', SHIPPED: '已发货', DONE: '已完成', CANCELLED: '已取消', FAILED: '失败' }
const orderTabs = [
  { v: undefined, l: '全部' },
  { v: 5, l: '待支付' },
  { v: 1, l: '待发货' },
  { v: 2, l: '已发货' },
  { v: 3, l: '已完成' },
  { v: 6, l: '已取消' },
]
const orderStatus = ref(undefined)
const orderPage = ref(1)
const orderSize = 10
const orderTotal = ref(0)
const orderPages = computed(() => Math.max(1, Math.ceil(orderTotal.value / orderSize)))
const msgPage = ref(1)
const msgSize = 15
const msgTotal = ref(0)
const msgPages = computed(() => Math.max(1, Math.ceil(msgTotal.value / msgSize)))
const adoptions = ref([])
const favorites = ref([])
const timelines = reactive({})
const msgType = ref('')
const orders = ref([])
const messages = ref([])
const unread = ref(0)
const signInfo = ref(null)
const notice = ref(null)
const noticeOpen = ref(false)
const phone = ref('')
const counts = reactive({ following: 0, posts: 0, followers: 0 })
const pForm = reactive({ nickname: '', city: '', bio: '' })
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdSaving = ref(false)
const uid = computed(() => userStore.user?.userId)
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '')

// 签到日历
const now = new Date()
const year = now.getFullYear()
const month = now.getMonth() + 1
const todayDate = now.getDate()
const daysInMonth = new Date(year, month, 0).getDate()
const firstDow = new Date(year, month - 1, 1).getDay()
const leadingBlanks = (firstDow + 6) % 7
const signedSet = computed(() => new Set(signInfo.value?.monthSignedDays || []))

async function loadOrders(p = orderPage.value) {
  orderPage.value = p
  const res = await http.get('/api/orders/mine', { params: { status: orderStatus.value, page: orderPage.value, size: orderSize } })
  orders.value = res.list || []
  orderTotal.value = res.total || 0
}
async function loadMessages(p = msgPage.value) {
  msgPage.value = p
  const [ms, ur] = await Promise.all([
    http.get('/api/messages', { params: { type: msgType.value || undefined, page: msgPage.value, size: msgSize } }),
    http.get('/api/messages/unread-count'),
  ])
  messages.value = ms.list || []
  msgTotal.value = ms.total || 0
  unread.value = ur.count || 0
}

function filterMessages(t) {
  msgType.value = t
  loadMessages(1)
}

async function toggleTimeline(appId) {
  if (timelines[appId]) {
    delete timelines[appId]
    return
  }
  const detail = await http.get(`/api/adoptions/${appId}`)
  timelines[appId] = detail.timeline || []
}

async function loadAll() {
  if (!userStore.isLoggedIn) return
  const me = await userStore.fetchMe()
  phone.value = me?.phone || ''
  Object.assign(pForm, { nickname: me.nickname || '', city: normalizeCity(me.city) || '', bio: me.bio || '' })
  syncCityFromUser(me)
  const [si, ad, fv, hm] = await Promise.all([
    http.get('/api/user/sign/info').catch(() => null),
    http.get('/api/adoptions/mine').catch(() => []),
    http.get('/api/pets/favorites').catch(() => []),
    http.get(`/api/users/${me.id}/home`).catch(() => null),
  ])
  signInfo.value = si
  adoptions.value = ad || []
  favorites.value = fv || []
  counts.following = hm?.followingCount || 0
  counts.posts = hm?.postCount || 0
  counts.followers = hm?.followerCount || 0
  await Promise.all([loadOrders(), loadMessages()])
}

function switchOrderStatus(v) {
  orderStatus.value = v
  loadOrders(1)
}

async function onSign() {
  signInfo.value = await http.post('/api/user/sign')
  try { await userStore.fetchMe() } catch { /* ignore */ }
  toast(`签到成功！获得 ${signInfo.value.pointsGain} 积分`)
}

async function onCancelAdoption(id) {
  await http.post(`/api/adoptions/${id}/cancel`)
  toast('已撤回申请，宠物已恢复待领养')
  adoptions.value = await http.get('/api/adoptions/mine')
}

async function onPayOrder(orderNo) {
  await http.post(`/api/orders/${orderNo}/pay`)
  toast('支付成功，等待救助站发货')
  loadOrders()
}

async function onCancelOrder(orderNo) {
  if (!window.confirm('确认取消该公益订单吗？')) return
  await http.post(`/api/orders/${orderNo}/cancel`)
  toast('订单已取消，库存已退回')
  loadOrders()
}

async function onConfirm(orderNo) {
  await http.post(`/api/orders/${orderNo}/confirm`)
  toast('已确认收货')
  loadOrders()
}

async function onReadOne(m) {
  if (m.isRead) return
  await http.post(`/api/messages/${m.id}/read`)
  m.isRead = 1
  unread.value = Math.max(0, unread.value - 1)
}

async function onReadAll() {
  await http.post('/api/messages/read-all')
  toast('已全部标为已读')
  loadMessages()
}

async function onSaveProfile() {
  if (!pForm.nickname || !pForm.nickname.trim()) return toast('昵称不能为空白')
  await http.put('/api/user/me', pForm)
  await userStore.fetchMe()
  syncCityFromUser({ city: pForm.city })
  toast('资料已更新')
  loadAll()
}

async function onChangePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword || !pwdForm.confirmPassword) {
    return toast('请完整填写密码信息')
  }
  if (pwdForm.newPassword.length < 6 || pwdForm.newPassword.length > 32) {
    return toast('新密码长度需在 6~32 位之间')
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    return toast('两次输入的新密码不一致')
  }
  pwdSaving.value = true
  try {
    await http.post('/api/user/password', pwdForm)
    toast('密码修改成功，请重新登录')
    await userStore.logout()
    router.push('/login')
  } finally {
    pwdSaving.value = false
  }
}

async function openNotice() {
  if (!notice.value) {
    let shelterId = 1
    try {
      const shelters = await http.get('/api/shelters') || []
      const city = normalizeCity(userStore.user?.city || '')
      const matched = shelters.find((s) => city && (s.address || '').replace(/市/g, '').includes(city))
      shelterId = matched?.id || shelters[0]?.id || 1
    } catch { /* ignore */ }
    try { notice.value = await http.get(`/api/shelters/${shelterId}/notice`) } catch { /* ignore */ }
  }
  noticeOpen.value = true
}

async function onLogout() {
  await userStore.logout()
  router.push('/')
}

watch(() => route.query.tab, (t) => {
  if (tabKeys.includes(t)) tab.value = t
})
onMounted(loadAll)
</script>

<style scoped>
.profile-grid { display: grid; grid-template-columns: 280px 1fr; gap: 20px; align-items: start; }
.side-card { padding: 22px 18px; text-align: center; }
.u-big {
  width: 68px; height: 68px; border-radius: 50%; margin: 0 auto; background: var(--color-primary-soft);
  color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-size: 28px; font-weight: 700;
}
.side-stats {
  display: grid; grid-template-columns: repeat(4, 1fr); gap: 4px; margin-top: 14px; padding: 12px 0;
  border-top: 1px solid var(--color-border-default); border-bottom: 1px solid var(--color-border-default);
}
.ss-item { display: flex; flex-direction: column; align-items: center; gap: 2px; color: var(--color-text-secondary); font-size: 11px; }
.ss-item strong { font-size: 18px; color: var(--color-primary); }
.ss-item:hover strong { color: var(--color-primary-hover); }
.sign-mini {
  display: flex; align-items: center; gap: 8px; margin-top: 12px; padding: 10px 12px;
  border-radius: var(--radius-md); background: var(--color-primary-soft);
}
.side-nav { display: flex; flex-direction: column; gap: 6px; margin-top: 16px; text-align: left; }
.side-nav button, .side-link {
  padding: 9px 12px; border-radius: var(--radius-sm); border: none; background: transparent;
  cursor: pointer; text-align: left; color: var(--color-text-secondary); font-size: 14px;
  display: flex; align-items: center; gap: 6px;
}
.side-nav button:hover, .side-link:hover { background: var(--color-bg-subtle); color: var(--color-text-primary); }
.side-nav button.active { background: var(--color-brand-green); color: #fff; font-weight: 600; }
.side-nav button.active .red-badge { background: #fff; color: var(--color-danger); }
.side-nav button.danger { color: var(--color-danger); margin-top: 8px; }
.red-badge {
  margin-left: auto; min-width: 18px; height: 18px; padding: 0 5px; border-radius: 999px; background: var(--color-danger);
  color: #fff; font-size: 11px; display: inline-flex; align-items: center; justify-content: center;
}
.main-panel { padding: 24px; min-height: 420px; }
.main-panel h3 { margin-top: 0; }
.main-panel label { font-size: 13px; color: var(--color-text-secondary); display: flex; flex-direction: column; gap: 5px; }
.row-list { display: flex; flex-direction: column; gap: 12px; }
.item-box { padding: 14px 16px; border-radius: var(--radius-md); background: var(--color-bg-subtle); border: 1px solid var(--color-border-default); }
.item-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 4px; gap: 10px; }

/* 领养进度 */
.banner { padding: 9px 12px; border-radius: 10px; font-size: 13px; font-weight: 600; }
.banner.orange { background: #FCE9D7; color: #C97024; }
.banner.green { background: #EAF2EC; color: #4E7D5B; }
.banner.red { background: #FDECEC; color: #DF534B; }
.banner.gray { background: #EEECE8; color: #6E726D; }
.order-top { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
.a-pic { width: 58px; height: 58px; border-radius: 12px; object-fit: cover; object-position: center 22%; }
.timeline { margin-top: 12px; padding-top: 12px; border-top: 1px dashed var(--color-border-default); display: flex; flex-direction: column; gap: 10px; }
.tl-step { display: flex; align-items: flex-start; gap: 10px; font-size: 12px; color: var(--color-text-muted); }
.tl-step > span { width: 20px; height: 20px; border-radius: 50%; background: #EFECE7; display: flex; align-items: center; justify-content: center; font-size: 11px; flex-shrink: 0; }
.tl-step.done > span { background: var(--color-brand-green); color: #fff; }
.tl-step.curr > span { background: var(--color-primary); color: #fff; }
.tl-step strong { display: block; color: var(--color-text-primary); font-size: 13px; }
.tl-step small { display: block; font-size: 11px; color: var(--color-text-muted); }

/* 订单 */
.ord-tabs { display: flex; gap: 6px; }
.ord-tab {
  border: 1px solid var(--color-border-default); background: #fff; border-radius: var(--radius-pill);
  padding: 4px 12px; font-size: 12px; color: var(--color-text-secondary); cursor: pointer;
}
.ord-tab.active { background: var(--color-primary); border-color: var(--color-primary); color: #fff; font-weight: 600; }
.order-body { display: flex; align-items: center; gap: 12px; margin-top: 6px; }
.o-pic { width: 64px; height: 64px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.log-strip { margin-top: 8px; padding: 6px 10px; border-radius: 8px; background: var(--color-brand-green-soft); color: var(--color-brand-green); font-size: 12px; }

/* 消息 */
.msg-cats { display: grid; grid-template-columns: repeat(4, 1fr); text-align: center; padding: 14px 8px; margin-bottom: 12px; }
.mc-item { display: flex; flex-direction: column; align-items: center; gap: 6px; font-size: 12px; color: var(--color-text-secondary); }
.mc-ic, .m-ic { width: 42px; height: 42px; border-radius: 50%; display: inline-flex; align-items: center; justify-content: center; font-size: 19px; flex-shrink: 0; }
.m-ic { width: 38px; height: 38px; font-size: 18px; }
.mc-ic.orange, .m-ic.orange { background: #FCE9D7; }
.mc-ic.green, .m-ic.green { background: #EAF2EC; }
.msg-row { display: flex; gap: 12px; align-items: flex-start; cursor: pointer; transition: border-color var(--transition-fast); }
.msg-row.unread { border-color: #f4cfa9; background: #FFF9F2; }
.msg-row:hover { border-color: var(--color-primary); }
.unread-dot { display: inline-block; width: 7px; height: 7px; border-radius: 50%; background: var(--color-primary); margin-left: 4px; vertical-align: middle; }

/* 签到 */
.sign-hero { text-align: center; padding: 10px 0 18px; border-bottom: 1px dashed var(--color-border-default); }
.big-days { font-size: 20px; font-weight: 800; margin-bottom: 4px; }
.big-days span { font-size: 34px; color: var(--color-primary); margin: 0 3px; }
.milestones { display: grid; grid-template-columns: repeat(4, 1fr); margin-top: 16px; font-size: 12px; color: var(--color-text-muted); }
.ms-item { display: flex; flex-direction: column; align-items: center; gap: 4px; }
.ms-item span { width: 24px; height: 24px; border-radius: 50%; background: #EFECE7; display: flex; align-items: center; justify-content: center; font-weight: 700; }
.ms-item.done { color: var(--color-brand-green); }
.ms-item.done span { background: var(--color-brand-green); color: #fff; }
.calendar { padding-top: 16px; }
.cal-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 10px; }
.cal-head, .cal-grid { display: grid; grid-template-columns: repeat(7, 1fr); text-align: center; gap: 6px; }
.cal-head { font-size: 12px; color: var(--color-text-muted); margin-bottom: 8px; }
.cal-day { height: 36px; display: flex; align-items: center; justify-content: center; border-radius: 50%; font-size: 13px; }
.cal-day.signed { background: var(--color-brand-green); color: #fff; font-weight: 600; }
.cal-day.today:not(.signed) { border: 2px solid var(--color-primary); color: var(--color-primary); font-weight: 700; }

.phone-row { display: inline-flex; align-items: center; gap: 8px; padding: 9px 0; }
.notice-pre { margin: 0; white-space: pre-wrap; font-family: inherit; line-height: 1.8; font-size: 13px; color: var(--color-text-secondary); }
.pwd-card { margin-top: 24px; padding-top: 20px; border-top: 1px dashed var(--color-border-default); }
.pager-bar { display: flex; align-items: center; justify-content: center; gap: 12px; margin-top: 16px; }

@media (max-width: 860px) { .profile-grid { grid-template-columns: 1fr; } }
</style>
