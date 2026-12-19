<template>
  <div class="mp-page">
    <div class="tab-underline">
      <button class="utab" :class="{ active: mode === 'following' }" @click="mode = 'following'; load()">关注</button>
      <button class="utab" :class="{ active: mode === 'followers' }" @click="mode = 'followers'; load()">粉丝</button>
    </div>

    <div v-if="list.length">
      <router-link v-for="u in list" :key="u.id" :to="`/pages/user/home?id=${u.id}`" class="mp-card row-between" style="display:flex">
        <div style="display:flex;align-items:center;gap:10px">
          <span class="u-av">{{ (u.nickname || '爪').slice(0, 1) }}</span>
          <div>
            <strong style="font-size:14px">{{ u.nickname }}</strong>
            <div class="muted" style="font-size:11px;margin-top:2px">{{ u.bio || '热爱小动物的爪友' }}</div>
          </div>
        </div>
        <span class="st-pill" :class="u.followed ? 'on' : ''" @click.prevent="toggle(u)">{{ u.followed ? '已关注' : '+ 关注' }}</span>
      </router-link>
    </div>
    <div v-else class="empty">暂无列表</div>
    <div class="muted" style="text-align:center;font-size:11px;margin-top:16px">— 已经到底啦 · 爪爪星球 —</div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http, { getToken, getUser, toast } from '@/utils/request'

const route = useRoute()
const router = useRouter()
const mode = ref(route.query.type || 'following')
const list = ref([])

async function load() {
  const uid = route.query.uid || getUser()?.userId || 3
  const res = await http.get(`/api/users/${uid}/${mode.value}`)
  list.value = res.list || []
}
async function toggle(u) {
  if (!getToken()) { toast('请先登录'); return router.push('/pages/user/login') }
  if (u.followed) { await http.delete(`/api/follow/${u.id}`); u.followed = false; toast('已取消关注') }
  else { await http.post(`/api/follow/${u.id}`); u.followed = true; toast('关注成功') }
}
onMounted(load)
</script>

<style scoped>
.tab-underline { display: flex; justify-content: space-around; border-bottom: 1px solid var(--color-border-default); margin: -12px -14px 12px; background: var(--color-bg-page); }
.utab { border: none; background: transparent; padding: 10px 16px; font-size: 14px; color: var(--color-text-secondary); cursor: pointer; border-bottom: 2.5px solid transparent; }
.utab.active { color: var(--color-text-primary); font-weight: 700; border-bottom-color: var(--color-primary); }
.u-av { width: 42px; height: 42px; border-radius: 50%; background: var(--color-primary-soft); color: var(--color-primary-active); display: flex; align-items: center; justify-content: center; font-weight: 700; font-size: 16px; }
.st-pill { padding: 4px 12px; border-radius: 999px; background: var(--color-brand-green); color: #fff; font-size: 12px; font-weight: 600; }
.st-pill.on { background: #EEECE8; color: var(--color-text-secondary); }
</style>
