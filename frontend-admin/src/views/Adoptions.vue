<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">领养申请审核</div>
      <el-radio-group v-model="query.status" size="small" @change="load(1)">
        <el-radio-button value="all">全部</el-radio-button>
        <el-radio-button :value="0">待审核</el-radio-button>
        <el-radio-button :value="1">已通过</el-radio-button>
        <el-radio-button :value="2">已驳回</el-radio-button>
        <el-radio-button :value="3">已取消</el-radio-button>
      </el-radio-group>
    </div>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索申请人/单号/手机号" clearable style="width: 240px" @keyup.enter="load(1)" />
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无领养申请">
      <el-table-column label="申请单号" width="210">
        <template #default="{ row }">{{ row.application?.appNo }}</template>
      </el-table-column>
      <el-table-column label="申请人" min-width="180">
        <template #default="{ row }">{{ row.application?.realName }}（{{ row.application?.phone }}）</template>
      </el-table-column>
      <el-table-column prop="petName" label="申请宠物" width="120" />
      <el-table-column label="城市/居住" width="160">
        <template #default="{ row }">{{ row.application?.city }} · {{ row.application?.housing }}</template>
      </el-table-column>
      <el-table-column label="提交时间" width="170">
        <template #default="{ row }">{{ fmtTime(row.application?.createTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="stMap[row.application?.status]?.type">{{ stMap[row.application?.status]?.label }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button
            size="small"
            :class="row.application?.status === 0 ? 'btn-orange' : ''"
            @click="$router.push(`/adoptions/${row.application.id}`)"
          >
            {{ row.application?.status === 0 ? '去审核' : '查看详情' }}
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http from '@/api/http'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ status: 'all', keyword: '', page: 1, size: 10 })
const stMap = {
  0: { label: '待审核', type: 'warning' },
  1: { label: '已通过', type: 'success' },
  2: { label: '已驳回', type: 'danger' },
  3: { label: '已取消', type: 'info' },
}
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load(p = query.page) {
  query.page = p
  loading.value = true
  try {
    const res = await http.get('/admin/adoptions', { params: { ...query, status: query.status === 'all' ? undefined : query.status } })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
