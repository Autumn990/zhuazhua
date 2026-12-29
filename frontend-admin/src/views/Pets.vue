<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">宠物管理 <el-tag type="info" effect="plain">共 {{ total }} 只</el-tag></div>
      <el-button class="btn-orange" @click="$router.push('/pets/new')">
        <el-icon><Plus /></el-icon> 新增宠物
      </el-button>
    </div>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索宠物昵称" clearable style="width: 200px" @keyup.enter="load(1)" />
      <el-select v-model="query.species" placeholder="物种" clearable style="width: 120px" @change="load(1)">
        <el-option label="猫" value="猫" />
        <el-option label="狗" value="狗" />
        <el-option label="其他" value="其他" />
      </el-select>
      <el-select v-model="query.status" placeholder="状态" clearable style="width: 130px" @change="load(1)">
        <el-option label="待领养" :value="0" />
        <el-option label="审核中" :value="1" />
        <el-option label="已领养" :value="2" />
        <el-option label="已下架" :value="3" />
      </el-select>
      <el-button type="primary" @click="load(1)">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

    <el-table :data="list" v-loading="loading">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="宠物" min-width="180">
        <template #default="{ row }">
          <div class="pet-cell">
            <img :src="row.cover || '/static/pet/orange.jpg'" loading="lazy" class="pet-thumb-img" :alt="row.name" @error="(e) => (e.target.src = '/static/pet/orange.jpg')" />
            <div>
              <div class="pet-name">{{ row.name }}</div>
              <div class="pet-meta">{{ row.species }} · {{ row.breed || '未知品种' }}</div>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="性别/月龄" width="120">
        <template #default="{ row }">{{ row.gender === 1 ? '公' : row.gender === 2 ? '母' : '未知' }} · {{ row.ageMonth ?? '-' }}月</template>
      </el-table-column>
      <el-table-column prop="size" label="体型" width="80" />
      <el-table-column label="医疗状态" width="170">
        <template #default="{ row }">
          <el-tag size="small" :type="row.vaccinated ? 'success' : 'info'" style="margin-right:4px">
            {{ row.vaccinated ? '已免疫' : '未免疫' }}
          </el-tag>
          <el-tag size="small" :type="row.neutered ? 'success' : 'info'">
            {{ row.neutered ? '已绝育' : '未绝育' }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="statusMap[row.status]?.type || 'info'">{{ statusMap[row.status]?.label || '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="200" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="$router.push(`/pets/${row.id}/edit`)">编辑</el-button>
          <el-button
            v-if="row.status !== 3"
            link
            type="danger"
            :disabled="row.status === 1 || row.status === 2"
            :title="row.status === 1 ? '审核中不可下架' : row.status === 2 ? '已领养不可下架' : ''"
            @click="toggleStatus(row, 3)"
          >下架</el-button>
          <el-button v-else link type="success" @click="toggleStatus(row, 0)">重新上架</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="query.page"
        v-model:page-size="query.pageSize"
        :total="total"
        layout="total, prev, pager, next"
        @current-change="load"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({
  keyword: route.query.keyword || '',
  species: route.query.species || '',
  status: route.query.status !== undefined && route.query.status !== '' ? Number(route.query.status) : undefined,
  page: Number(route.query.page) || 1,
  pageSize: 10,
})

const statusMap = {
  0: { label: '待领养', type: 'success' },
  1: { label: '审核中', type: 'warning' },
  2: { label: '已领养', type: 'info' },
  3: { label: '已下架', type: 'danger' },
}

async function load(p = query.page) {
  query.page = p
  router.replace({
    query: {
      ...(query.keyword ? { keyword: query.keyword } : {}),
      ...(query.species ? { species: query.species } : {}),
      ...(query.status !== undefined ? { status: String(query.status) } : {}),
      ...(query.page > 1 ? { page: String(query.page) } : {}),
    },
  }).catch(() => {})
  loading.value = true
  try {
    const res = await http.get('/admin/pets/page', { params: query })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

watch(() => route.query.keyword, (val) => {
  const next = val || ''
  if (next !== query.keyword) {
    query.keyword = next
    load(1)
  }
})

function reset() {
  query.keyword = ''
  query.species = ''
  query.status = undefined
  load(1)
}

async function toggleStatus(row, status) {
  await ElMessageBox.confirm(`确认将「${row.name}」${status === 3 ? '下架' : '重新上架'}吗？操作将同步清理详情缓存。`, '提示')
  await http.post(`/admin/pets/${row.id}/status`, null, { params: { status } })
  ElMessage.success('状态已更新，缓存已刷新')
  load()
}

onMounted(() => load(1))
</script>

<style scoped>
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }
.pet-cell { display: flex; align-items: center; gap: 10px; }
.pet-thumb-img { width: 38px; height: 38px; border-radius: 10px; object-fit: cover; flex-shrink: 0; }
.pet-name { font-weight: 600; }
.pet-meta { font-size: 12px; color: var(--color-text-muted); }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
