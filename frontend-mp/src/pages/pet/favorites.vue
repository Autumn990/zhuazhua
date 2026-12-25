<template>
  <div class="mp-page">
    <div v-if="list.length" class="fav-list">
      <router-link v-for="p in list" :key="p.id" :to="`/pages/pet/detail?id=${p.id}`" class="mp-card fav-card">
        <img :src="p.cover || '/static/pet/orange.jpg'" class="fav-img" :alt="p.name" />
        <div class="fav-body">
          <div style="display:flex;align-items:center;gap:6px">
            <strong>{{ p.name }}</strong>
            <span class="mp-tag" :class="p.status === 0 ? 'green' : 'orange'">{{ { 0: '待领养', 1: '审核中', 2: '已领养' }[p.status] || '-' }}</span>
          </div>
          <div class="muted" style="font-size:12px;margin-top:4px">{{ p.species }} · {{ p.breed || '未知品种' }} · {{ p.ageMonth ?? '-' }} 个月</div>
        </div>
      </router-link>
    </div>
    <div v-else class="empty">还没有收藏任何毛孩子</div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http, { getToken, toast } from '@/utils/request'

const router = useRouter()
const list = ref([])

onMounted(async () => {
  if (!getToken()) {
    toast('请先登录')
    router.replace('/pages/user/login')
    return
  }
  list.value = (await http.get('/api/pets/favorites')) || []
})
</script>

<style scoped>
.fav-list { display: flex; flex-direction: column; gap: 10px; }
.fav-card { display: flex; align-items: center; gap: 12px; }
.fav-img { width: 68px; height: 68px; border-radius: 12px; object-fit: cover; flex-shrink: 0; }
.fav-body { flex: 1; min-width: 0; }
</style>
