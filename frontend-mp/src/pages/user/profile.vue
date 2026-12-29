<template>
  <div class="profile-page">
    <!-- M17 暖橘渐变头部 -->
    <div class="profile-hero">
      <template v-if="!user">
        <div class="guest-row">
          <div class="big-av">🐾</div>
          <div style="flex:1">
            <div class="u-name">点击登录爪爪星球</div>
            <div class="u-sub">查看领养进度、公益订单与消息</div>
          </div>
          <router-link to="/pages/user/login" class="login-pill">去登录</router-link>
        </div>
      </template>

      <template v-else>
        <div class="user-row">
          <div class="big-av">
            <img v-if="user.avatar" :src="user.avatar" class="big-av-img" :alt="user.nickname" @error="(e) => e.target.style.display='none'" />
            <span v-else>{{ (user.nickname || '爪').slice(0, 1) }}</span>
          </div>
          <div style="flex:1">
            <div class="u-name">{{ user.nickname }}</div>
            <div class="u-meta">
              <span>📍 {{ user.city || '未设置城市' }}</span>
              <span class="guard-pill">宠物守护者</span>
            </div>
            <router-link to="/pages/user/edit" class="edit-pill">编辑资料 ›</router-link>
          </div>
        </div>
      </template>

      <!-- M17 悬浮 4 列数据卡片 -->
      <div class="stat-float">
        <router-link to="/pages/adoption/progress" class="sf-item">
          <strong class="num">{{ counts.adoptions }}</strong>
          <span>我的领养</span>
        </router-link>
        <router-link :to="user ? `/pages/user/follows?uid=${user.id}&type=following` : '/pages/user/login'" class="sf-item">
          <strong class="num">{{ counts.following }}</strong>
          <span>我的关注</span>
        </router-link>
        <router-link :to="user ? `/pages/user/home?id=${user.id}` : '/pages/user/login'" class="sf-item">
          <strong class="num">{{ counts.posts }}</strong>
          <span>我的动态</span>
        </router-link>
        <router-link to="/pages/user/sign" class="sf-item">
          <strong class="num">{{ user?.points || 0 }}</strong>
          <span>我的积分</span>
        </router-link>
      </div>
    </div>

    <div class="mp-page" style="padding-top: 12px">
      <!-- M17 每日签到卡片 -->
      <div class="mp-card sign-card">
        <div class="sign-icon">📅</div>
        <div style="flex:1">
          <div style="font-weight:700;font-size:15px">每日签到</div>
          <div class="muted" style="font-size:12px">
            {{ signInfo?.signedToday ? `今日已签到 · 连续 ${signInfo.continuousDays} 天` : `已连续签到 ${signInfo?.continuousDays || 0} 天 🐾` }}
          </div>
        </div>
        <router-link to="/pages/user/sign" class="sign-pill">
          {{ signInfo?.signedToday ? '已签到' : '去签到' }}
        </router-link>
      </div>

      <!-- M17 我的服务 4 宫格 -->
      <div class="mp-card">
        <div style="font-weight:700;font-size:14px;margin-bottom:14px">🐾 我的服务</div>
        <div class="srv-grid">
          <router-link to="/pages/adoption/progress" class="srv-item">
            <span class="srv-ic green">🏠<span v-if="unreadState.byType.ADOPTION > 0" class="srv-dot"></span></span>
            <span>我的领养</span>
          </router-link>
          <router-link to="/pages/order/list" class="srv-item">
            <span class="srv-ic orange">📋<span v-if="unreadState.byType.ORDER > 0" class="srv-dot"></span></span>
            <span>公益订单</span>
          </router-link>
          <router-link to="/pages/flash/index" class="srv-item">
            <span class="srv-ic orange">🎁</span>
            <span>公益抢购</span>
          </router-link>
          <router-link :to="user ? `/pages/user/home?id=${user.id}` : '/pages/user/login'" class="srv-item">
            <span class="srv-ic green">💬</span>
            <span>我的动态</span>
          </router-link>
        </div>
      </div>

      <!-- M17 底部菜单列表 -->
      <div class="mp-card menu-card">
        <router-link to="/pages/user/messages" class="menu-row">
          <span class="m-left">💬 消息中心</span>
          <span class="m-right">
            <span v-if="unreadState.count > 0" class="red-badge">{{ unreadState.count > 99 ? '99+' : unreadState.count }}</span>
            <span class="muted">›</span>
          </span>
        </router-link>
        <router-link to="/pages/user/my-pets" class="menu-row">
          <span class="m-left">🐾 我的发布</span>
          <span class="muted">›</span>
        </router-link>
        <router-link to="/pages/pet/favorites" class="menu-row">
          <span class="m-left">❤️ 我的收藏</span>
          <span class="muted">›</span>
        </router-link>
        <router-link to="/pages/supply/orders" class="menu-row">
          <span class="m-left">🛍️ 宠物用品订单</span>
          <span class="muted">›</span>
        </router-link>
        <router-link to="/pages/user/addresses" class="menu-row">
          <span class="m-left">📍 收货地址</span>
          <span class="muted">›</span>
        </router-link>
        <router-link :to="user ? `/pages/user/follows?uid=${user.id}&type=following` : '/pages/user/login'" class="menu-row">
          <span class="m-left">🧡 我的关注</span>
          <span class="muted">›</span>
        </router-link>
        <router-link :to="`/pages/pet/notice?shelterId=${noticeShelterId}`" class="menu-row">
          <span class="m-left">📜 领养须知</span>
          <span class="muted">›</span>
        </router-link>
        <div v-if="user" class="menu-row" style="cursor:pointer;color:var(--color-danger)" @click="logout">
          <span class="m-left">🚪 退出登录</span>
          <span class="muted">›</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { clearAuth, getToken } from '@/utils/request'
import { unreadState, refreshUnread, resetUnread } from '@/utils/unread'
import { normalizeCity } from '@/utils/cities'

const router = useRouter()
const user = ref(null)
const signInfo = ref(null)
const noticeShelterId = ref(1)
const counts = reactive({ adoptions: 0, following: 0, posts: 0 })

onMounted(async () => {
  try {
    const shelters = (await http.get('/api/shelters', { silent: true })) || []
    const city = normalizeCity(user.value?.city || '')
    const matched = shelters.find((s) => city && (s.address || '').replace(/市/g, '').includes(city))
    noticeShelterId.value = matched?.id || shelters[0]?.id || 1
  } catch { /* ignore */ }
  if (!getToken()) {
    resetUnread()
    return
  }
  const me = await http.get('/api/user/me')
  user.value = me
  const [si, ad, hm] = await Promise.all([
    http.get('/api/user/sign/info').catch(() => null),
    http.get('/api/adoptions/mine').catch(() => []),
    http.get(`/api/users/${me.id}/home`).catch(() => ({})),
    refreshUnread(),
  ])
  signInfo.value = si
  counts.adoptions = (ad || []).length
  counts.following = hm?.followingCount || 0
  counts.posts = hm?.postCount || 0
})

async function logout() {
  try { await http.post('/api/auth/logout') } catch { /* ignore */ }
  clearAuth()
  resetUnread()
  user.value = null
  router.replace('/pages/user/login')
}
</script>

<style scoped>
.profile-hero {
  background: linear-gradient(180deg, #FDE8D3 0%, #FFF1E2 100%);
  padding: 12px 14px 18px;
  border-radius: 0 0 24px 24px;
}
.guest-row, .user-row { display: flex; align-items: center; gap: 14px; margin-bottom: 16px; }
.big-av {
  width: 66px; height: 66px; border-radius: 50%; background: #fff; border: 3px solid #fff;
  box-shadow: 0 4px 12px rgba(245,151,73,0.22); display: flex; align-items: center; justify-content: center;
  font-size: 28px; font-weight: 700; color: var(--color-primary-active); flex-shrink: 0; overflow: hidden;
}
.big-av-img { width: 100%; height: 100%; object-fit: cover; display: block; }
.u-name { font-size: 19px; font-weight: 800; color: var(--color-text-primary); }
.u-sub { font-size: 12px; color: var(--color-text-secondary); margin-top: 4px; }
.u-meta { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--color-text-secondary); margin: 4px 0 6px; }
.guard-pill {
  padding: 2px 8px; border-radius: 999px; background: var(--color-brand-green); color: #fff; font-size: 10px; font-weight: 600;
}
.edit-pill {
  display: inline-block; padding: 3px 10px; border-radius: 999px; background: rgba(255,255,255,0.75);
  border: 1px solid rgba(57,59,56,0.12); font-size: 11px; color: var(--color-text-secondary);
}
.login-pill {
  padding: 7px 16px; border-radius: 999px; background: var(--color-primary); color: #fff;
  font-size: 13px; font-weight: 600; box-shadow: var(--shadow-primary-btn);
}
.stat-float {
  background: #fff; border-radius: 16px; padding: 14px 8px;
  display: grid; grid-template-columns: repeat(4, 1fr); text-align: center;
  box-shadow: 0 6px 18px rgba(57,59,56,0.06);
}
.sf-item { display: flex; flex-direction: column; gap: 4px; border-right: 1px solid var(--color-border-default); }
.sf-item:last-child { border-right: none; }
.sf-item strong { font-size: 20px; color: var(--color-primary); }
.sf-item span { font-size: 11px; color: var(--color-text-secondary); }

.sign-card { display: flex; align-items: center; gap: 10px; }
.sign-icon {
  width: 40px; height: 40px; border-radius: 12px; background: var(--color-primary-soft);
  display: flex; align-items: center; justify-content: center; font-size: 20px; flex-shrink: 0;
}
.sign-pill {
  padding: 6px 14px; border-radius: 999px; background: var(--color-primary); color: #fff;
  font-size: 12px; font-weight: 600; flex-shrink: 0;
}
.srv-grid { display: grid; grid-template-columns: repeat(4, 1fr); gap: 8px; text-align: center; }
.srv-item { display: flex; flex-direction: column; align-items: center; gap: 6px; font-size: 12px; }
.srv-ic {
  position: relative;
  width: 42px; height: 42px; border-radius: 14px; display: flex; align-items: center; justify-content: center; font-size: 20px;
}
.srv-dot {
  position: absolute; top: -2px; right: -2px; width: 9px; height: 9px;
  border-radius: 50%; background: var(--color-danger); border: 1.5px solid #fff;
}
.srv-ic.green { background: var(--color-brand-green-soft); }
.srv-ic.orange { background: var(--color-primary-soft); }
.menu-card { padding: 4px 14px; }
.menu-row {
  display: flex; align-items: center; justify-content: space-between; padding: 14px 0;
  border-bottom: 1px solid var(--color-border-default); font-size: 14px;
}
.menu-row:last-child { border-bottom: none; }
.m-right { display: flex; align-items: center; gap: 8px; }
.red-badge {
  min-width: 18px; height: 18px; padding: 0 5px; border-radius: 999px; background: var(--color-danger);
  color: #fff; font-size: 11px; display: inline-flex; align-items: center; justify-content: center;
}
</style>
