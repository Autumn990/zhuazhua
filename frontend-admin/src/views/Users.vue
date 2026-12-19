<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">用户管理（A11） <el-tag type="info" effect="plain">仅展示与本站有申请/订单往来的用户</el-tag></div>
    </div>

    <div class="filter-bar">
      <el-input v-model="keyword" placeholder="搜索昵称或手机号" clearable style="width: 240px" @keyup.enter="load" />
      <el-button type="primary" @click="load">查询</el-button>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无关联用户">
      <el-table-column prop="id" label="ID" width="80" />
      <el-table-column prop="nickname" label="昵称" min-width="140" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column prop="city" label="城市" width="110" />
      <el-table-column prop="points" label="积分" width="100" />
      <el-table-column prop="bio" label="个人简介" min-width="200" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'danger'">{{ row.status === 1 ? '正常' : '禁用' }}</el-tag>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http from '@/api/http'

const loading = ref(false)
const list = ref([])
const keyword = ref('')

async function load() {
  loading.value = true
  try {
    list.value = await http.get('/admin/users', { params: { keyword: keyword.value || undefined } })
  } finally {
    loading.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; }
</style>
