<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">全站用户治理</div>
    </div>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="用户名 / 昵称 / 手机号" clearable style="width: 240px" @keyup.enter="load(1)" />
      <el-select v-model="query.role" placeholder="全部角色" clearable style="width: 160px" @change="load(1)">
        <el-option label="普通用户" value="USER" />
        <el-option label="救助站管理员" value="SHELTER_ADMIN" />
        <el-option label="平台超管" value="PLATFORM_ADMIN" />
      </el-select>
      <el-select v-model="query.status" placeholder="全部状态" clearable style="width: 130px" @change="load(1)">
        <el-option label="正常" :value="1" />
        <el-option label="已禁用" :value="0" />
      </el-select>
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无用户">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" width="140" />
      <el-table-column prop="nickname" label="昵称" min-width="140" />
      <el-table-column prop="phone" label="手机号" width="130" />
      <el-table-column label="角色" width="130">
        <template #default="{ row }">
          <el-tag :type="roleTag[row.role]?.type || 'info'" size="small">{{ roleTag[row.role]?.label || row.role }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="city" label="城市" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 ? 'danger' : 'success'" size="small">{{ row.status === 0 ? '已禁用' : '正常' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="注册时间" width="160">
        <template #default="{ row }">{{ fmt(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <el-button
            v-if="row.status !== 0"
            link
            type="danger"
            :disabled="isMe(row.id)"
            @click="toggleStatus(row, 0)"
          >
            {{ isMe(row.id) ? '当前账号' : '禁用并踢下线' }}
          </el-button>
          <el-button v-else link type="success" @click="toggleStatus(row, 1)">启用</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        :page-size="query.size"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="load"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ keyword: '', role: '', status: undefined, page: 1, size: 10 })
const roleTag = {
  USER: { label: '普通用户', type: 'info' },
  SHELTER_ADMIN: { label: '救助站管理员', type: 'warning' },
  PLATFORM_ADMIN: { label: '平台超管', type: 'danger' },
}

const isMe = (id) => Number(auth.user?.userId) === Number(id)
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load(p = query.page) {
  query.page = p
  loading.value = true
  try {
    const params = {
      keyword: query.keyword || undefined,
      role: query.role || undefined,
      status: query.status,
      page: query.page,
      size: query.size,
    }
    const res = await http.get('/admin/platform/users', { params })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

async function toggleStatus(row, status) {
  const { value } = await ElMessageBox.prompt(
    status === 0 ? `禁用「${row.nickname || row.username}」后将立即踢下线，请填写备注：` : `确认启用「${row.nickname || row.username}」？备注（可选）：`,
    status === 0 ? '禁用用户账号' : '启用用户账号',
    { inputPlaceholder: '可选', confirmButtonText: '确定', cancelButtonText: '取消' },
  )
  await http.post(`/admin/platform/users/${row.id}/status`, { status, remark: value || '' })
  ElMessage.success(status === 0 ? '账号已禁用并踢下线' : '账号已启用')
  load()
}

onMounted(() => load(1))
</script>

<style scoped>
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
