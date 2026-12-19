<template>
  <div class="mp-page">
    <div class="mp-card" v-if="notice">
      <div class="row-between" style="margin-bottom:10px">
        <strong>领养须知</strong>
        <span class="mp-tag green">当前版本 v{{ notice.versionNo }}</span>
      </div>
      <pre class="notice-text">{{ notice.content }}</pre>
    </div>
    <div v-else class="empty">暂无领养须知</div>
    <button class="mp-btn mp-btn-primary" @click="$router.back()">我已阅读并理解</button>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import http from '@/utils/request'

const route = useRoute()
const notice = ref(null)

onMounted(async () => {
  notice.value = await http.get(`/api/shelters/${route.query.shelterId || 1}/notice`)
})
</script>

<style scoped>
.notice-text { margin: 0; white-space: pre-wrap; font-family: inherit; font-size: 13px; line-height: 1.8; color: var(--color-text-secondary); }
</style>
