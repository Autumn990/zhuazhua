<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">敏感操作审计日志</div>
      <div class="head-tools">
        <el-select v-model="action" placeholder="全部操作类型" clearable style="width: 220px" @change="load(1)">
          <el-option v-for="a in actions" :key="a" :label="a" :value="a" />
        </el-select>
        <el-button size="small" @click="load(page)">刷新</el-button>
      </div>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无审计日志">
      <el-table-column label="时间" width="170">
        <template #default="{ row }">{{ fmt(row.createTime) }}</template>
      </el-table-column>
      <el-table-column prop="action" label="动作" width="190" />
      <el-table-column prop="operatorId" label="操作人ID" width="95" />
      <el-table-column prop="role" label="角色" width="130" />
      <el-table-column prop="target" label="目标对象" width="150" show-overflow-tooltip />
      <el-table-column prop="detail" label="详情" min-width="220" show-overflow-tooltip />
      <el-table-column prop="traceId" label="TraceId" width="160" show-overflow-tooltip />
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        :page-size="size"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="load"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http from '@/api/http'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const action = ref('')
const actions = [
  'REVIEW_SHELTER_CERT',
  'UPDATE_USER_STATUS',
  'TAKEDOWN_POST',
  'HANDLE_REPORT',
  'VIEW_ADOPTION_CONTACT',
  'VIEW_ORDER_CONTACT',
  'VIEW_SUPPLY_ORDER_CONTACT',
  'CHANGE_PASSWORD',
]
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 19) : '-')

async function load(p = page.value) {
  page.value = p
  loading.value = true
  try {
    const res = await http.get('/admin/platform/audit-logs', {
      params: { action: action.value || undefined, page: page.value, size },
    })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.head-tools { display: flex; align-items: center; gap: 10px; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
