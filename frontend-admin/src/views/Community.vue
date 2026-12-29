<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">社区内容管理</div>
      <div class="head-tools">
        <el-radio-group v-if="!isPlatformAdmin" v-model="mode" size="small" @change="onModeChange">
          <el-radio-button value="reports">违规举报</el-radio-button>
          <el-radio-button value="posts">动态内容</el-radio-button>
        </el-radio-group>
        <el-radio-group v-if="mode === 'reports'" v-model="query.status" size="small" @change="load(1)">
          <el-radio-button value="all">全部</el-radio-button>
          <el-radio-button :value="0">待处理</el-radio-button>
          <el-radio-button :value="1">已下架</el-radio-button>
          <el-radio-button :value="2">已驳回</el-radio-button>
        </el-radio-group>
        <el-radio-group v-else v-model="postQuery.status" size="small" @change="loadPosts(1)">
          <el-radio-button value="all">全部</el-radio-button>
          <el-radio-button :value="1">正常</el-radio-button>
          <el-radio-button :value="0">已下架</el-radio-button>
        </el-radio-group>
      </div>
    </div>

    <template v-if="mode === 'reports'">
      <el-table :data="list" v-loading="loading" empty-text="暂无举报记录">
        <el-table-column label="举报动态内容" min-width="240">
          <template #default="{ row }">
            <div class="post-content">{{ row.postContent || '(动态已删除)' }}</div>
            <div style="font-size:12px;color:var(--color-text-muted)">作者：{{ row.postAuthor || '-' }}</div>
          </template>
        </el-table-column>
        <el-table-column prop="reporter" label="举报人" width="120" />
        <el-table-column label="举报原因" min-width="160">
          <template #default="{ row }">{{ row.report?.reason }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="stMap[row.report?.status]?.type">{{ stMap[row.report?.status]?.label }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="180" fixed="right">
          <template #default="{ row }">
            <template v-if="row.report?.status === 0">
              <el-button link type="danger" @click="handle(row, 'takedown')">下架动态</el-button>
              <el-button link type="info" @click="handle(row, 'dismiss')">驳回举报</el-button>
            </template>
            <span v-else style="font-size:12px;color:var(--color-text-muted)">{{ row.report?.handleRemark || '已处理' }}</span>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
      </div>
    </template>

    <template v-else>
      <div class="filter-bar">
        <el-input v-model="postQuery.keyword" placeholder="搜索动态内容" clearable style="width: 240px" @keyup.enter="loadPosts(1)" />
        <el-select v-if="isPlatformAdmin" v-model="postQuery.city" placeholder="全部城市" filterable clearable style="width: 160px" @change="loadPosts(1)">
          <el-option-group v-for="g in CITY_GROUPS" :key="g.province" :label="g.province">
            <el-option v-for="c in g.cities" :key="c" :label="c" :value="c" />
          </el-option-group>
        </el-select>
        <el-button type="primary" @click="loadPosts(1)">查询</el-button>
      </div>
      <el-table :data="postList" v-loading="postLoading" empty-text="暂无动态">
        <el-table-column label="内容" min-width="260">
          <template #default="{ row }">
            <div class="post-content">{{ row.content }}</div>
            <div class="muted-line">{{ row.city || '-' }} · {{ row.topic || '无话题' }} · 作者：{{ row.nickname || '爪友' }}</div>
          </template>
        </el-table-column>
        <el-table-column label="互动" width="140">
          <template #default="{ row }">赞 {{ row.likeCount }} · 评 {{ row.commentCount }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '正常' : '已下架' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="发布时间" width="160">
          <template #default="{ row }">{{ fmt(row.createTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="110" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status === 1" link type="danger" @click="takedownPost(row)">下架</el-button>
            <span v-else class="muted-line">已下架</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pager">
        <el-pagination v-model:current-page="postQuery.page" :page-size="postQuery.size" :total="postTotal" layout="total, prev, pager, next" @current-change="loadPosts" />
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'
import { CITY_GROUPS } from '@/utils/cities'

const auth = useAuthStore()
const isPlatformAdmin = computed(() => auth.user?.role === 'PLATFORM_ADMIN')
const mode = ref(isPlatformAdmin.value ? 'posts' : 'reports')
const loading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ status: 'all', page: 1, size: 10 })
const stMap = {
  0: { label: '待处理', type: 'warning' },
  1: { label: '已下架', type: 'danger' },
  2: { label: '已驳回', type: 'info' },
}

const postLoading = ref(false)
const postList = ref([])
const postTotal = ref(0)
const postQuery = reactive({ status: 'all', keyword: '', city: '', page: 1, size: 10 })

const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load(p = query.page) {
  query.page = p
  loading.value = true
  try {
    const res = await http.get('/admin/reports', { params: { ...query, status: query.status === 'all' ? undefined : query.status } })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

async function loadPosts(p = postQuery.page) {
  postQuery.page = p
  postLoading.value = true
  try {
    const res = await http.get('/admin/posts', {
      params: { ...postQuery, status: postQuery.status === 'all' ? undefined : postQuery.status },
    })
    postList.value = res.list || []
    postTotal.value = res.total || 0
  } finally {
    postLoading.value = false
  }
}

function onModeChange() {
  if (mode.value === 'posts') loadPosts(1)
  else load(1)
}

async function takedownPost(row) {
  await ElMessageBox.confirm('确认下架该动态？下架后用户端将不可见。', '下架动态', { type: 'warning' })
  await http.delete(`/admin/posts/${row.id}`)
  ElMessage.success('已下架')
  window.dispatchEvent(new Event('admin-pending-changed'))
  loadPosts()
}

async function handle(row, action) {
  const { value } = await ElMessageBox.prompt(
    action === 'takedown' ? '请填写下架备注：' : '请填写驳回备注：',
    action === 'takedown' ? '下架违规动态' : '驳回举报',
    { inputPlaceholder: '可选', confirmButtonText: '确定', cancelButtonText: '取消' },
  )
  await http.post(`/admin/reports/${row.report.id}/handle`, { action, remark: value || '' })
  ElMessage.success('处理完成')
  window.dispatchEvent(new Event('admin-pending-changed'))
  load()
}

onMounted(() => (mode.value === 'posts' ? loadPosts(1) : load(1)))
</script>

<style scoped>
.head-tools { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
.post-content {
  line-height: 1.5; word-break: break-word;
  display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden;
}
.muted-line { font-size: 12px; color: var(--color-text-muted); margin-top: 4px; }
</style>
