<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">机构认证审批</div>
      <div class="head-tools">
        <el-radio-group v-model="certStatus" size="small" @change="load">
          <el-radio-button value="all">全部</el-radio-button>
          <el-radio-button :value="1">审核中</el-radio-button>
          <el-radio-button :value="2">已认证</el-radio-button>
          <el-radio-button :value="0">未认证</el-radio-button>
        </el-radio-group>
        <el-button size="small" @click="load">刷新</el-button>
      </div>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无救助站记录">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="name" label="救助站名称" min-width="180" />
      <el-table-column prop="address" label="地址" min-width="220" show-overflow-tooltip />
      <el-table-column prop="phone" label="联系电话" width="130" />
      <el-table-column label="认证状态" width="110">
        <template #default="{ row }">
          <el-tag :type="certMap[row.certStatus]?.type || 'info'">{{ certMap[row.certStatus]?.label || '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="认证材料" width="140">
        <template #default="{ row }">
          <el-button v-if="row.certImage" link type="primary" @click="openPreview(row)">查看材料</el-button>
          <span v-else class="muted">未提交</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="180" fixed="right">
        <template #default="{ row }">
          <template v-if="row.certStatus === 1">
            <el-button link type="success" @click="review(row, true)">通过认证</el-button>
            <el-button link type="danger" @click="review(row, false)">驳回</el-button>
          </template>
          <el-button v-else-if="row.certStatus === 2" link type="warning" @click="review(row, false)">撤销认证</el-button>
          <span v-else class="muted">等待提交</span>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="previewVisible" :title="`认证材料 - ${previewTitle}`" width="640px" @closed="clearBlob">
      <div style="text-align:center;min-height:180px;display:flex;align-items:center;justify-content:center">
        <img v-if="previewUrl" :src="previewUrl" alt="认证材料" style="max-width:100%;max-height:70vh;border-radius:8px" />
        <span v-else class="muted">{{ previewMsg || '加载中...' }}</span>
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const loading = ref(false)
const list = ref([])
const certStatus = ref('all')
const previewVisible = ref(false)
const previewTitle = ref('')
const previewUrl = ref('')
const previewMsg = ref('')
let blobUrl = ''

const certMap = {
  0: { label: '未认证', type: 'info' },
  1: { label: '审核中', type: 'warning' },
  2: { label: '已认证', type: 'success' },
}

function clearBlob() {
  if (blobUrl) {
    URL.revokeObjectURL(blobUrl)
    blobUrl = ''
  }
  previewUrl.value = ''
  previewMsg.value = ''
}

async function load() {
  loading.value = true
  try {
    const params = certStatus.value === 'all' ? {} : { certStatus: certStatus.value }
    list.value = (await http.get('/admin/platform/shelters/certs', { params })) || []
  } finally {
    loading.value = false
  }
}

async function openPreview(row) {
  clearBlob()
  previewTitle.value = row.name
  previewVisible.value = true
  const raw = (row.certImage || '').trim()
  if (raw.startsWith('/admin/shelter/cert/file/')) {
    try {
      const blob = await http.get(raw, { responseType: 'blob' })
      blobUrl = URL.createObjectURL(blob)
      previewUrl.value = blobUrl
    } catch {
      previewMsg.value = '认证材料加载失败或文件不存在'
    }
  } else {
    previewMsg.value = '非法认证材料路径，已拒绝加载外部资源'
  }
}

async function review(row, approve) {
  const { value } = await ElMessageBox.prompt(
    approve ? `确认通过「${row.name}」的机构认证？备注（可选）：` : `请填写驳回/撤销「${row.name}」认证的原因：`,
    approve ? '通过机构认证' : '驳回机构认证',
    { inputPlaceholder: approve ? '审核通过' : '材料不清晰或不完整', confirmButtonText: '确定', cancelButtonText: '取消' },
  )
  await http.post(`/admin/platform/shelters/${row.id}/cert/review`, { approve, remark: value || '' })
  ElMessage.success(approve ? '已通过认证' : '已驳回认证')
  window.dispatchEvent(new Event('admin-pending-changed'))
  load()
}

onMounted(load)
onUnmounted(clearBlob)
</script>

<style scoped>
.head-tools { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.muted { font-size: 12px; color: var(--color-text-muted); }
</style>
