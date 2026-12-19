<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">送养审核 <el-tag type="warning" effect="plain" v-if="pendingCount">待审核 {{ pendingCount }} 条</el-tag></div>
      <el-radio-group v-model="query.status" size="small" @change="load(1)">
        <el-radio-button value="all">全部</el-radio-button>
        <el-radio-button :value="0">待审核</el-radio-button>
        <el-radio-button :value="1">已通过</el-radio-button>
        <el-radio-button :value="2">已驳回</el-radio-button>
        <el-radio-button :value="3">已撤回</el-radio-button>
      </el-radio-group>
    </div>

    <div class="review-tip">
      用户发布的宠物领养需在此审核通过后才会正式发布到用户端。通过时请选择归属救助站，后续领养申请由该救助站处理。
    </div>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索宠物昵称" clearable style="width: 220px" @keyup.enter="load(1)" />
      <el-select v-model="query.species" placeholder="物种" clearable style="width: 120px" @change="load(1)">
        <el-option label="猫" value="猫" />
        <el-option label="狗" value="狗" />
        <el-option label="其他" value="其他" />
      </el-select>
      <el-button type="primary" @click="load(1)">查询</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无送养申请">
      <el-table-column label="宠物" min-width="190">
        <template #default="{ row }">
          <div class="pet-cell">
            <img :src="row.cover || '/static/pet/orange.jpg'" class="pet-thumb-img" :alt="row.name" />
            <div>
              <div class="pet-name">{{ row.name }}</div>
              <div class="pet-meta">{{ row.species }} · {{ row.breed || '未知品种' }}</div>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="发布人" min-width="140">
        <template #default="{ row }">
          <div>{{ row.publisherNickname || `用户 #${row.userId}` }}</div>
          <div class="pet-meta">{{ row.city || '未填城市' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="性别/月龄" width="110">
        <template #default="{ row }">{{ row.gender === 1 ? '公' : row.gender === 2 ? '母' : '未知' }} · {{ row.ageMonth ?? '-' }}月</template>
      </el-table-column>
      <el-table-column label="提交时间" width="160">
        <template #default="{ row }">{{ fmtTime(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="stMap[row.status]?.type || 'info'">{{ stMap[row.status]?.label || '-' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="230" fixed="right">
        <template #default="{ row }">
          <el-button link type="primary" @click="openDetail(row)">详情</el-button>
          <template v-if="row.status === 0">
            <el-button link type="success" @click="openApprove(row)">通过</el-button>
            <el-button link type="danger" @click="openReject(row)">驳回</el-button>
          </template>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
    </div>

    <!-- 详情 -->
    <el-dialog v-model="detailOpen" title="送养申请详情" width="680px">
      <div v-if="detail" class="detail-box">
        <div class="d-head">
          <img :src="detail.cover || '/static/pet/orange.jpg'" class="d-cover" :alt="detail.name" />
          <div>
            <div class="d-name">{{ detail.name }}
              <el-tag size="small" :type="stMap[detail.status]?.type || 'info'" style="margin-left:6px">{{ detail.statusText }}</el-tag>
            </div>
            <div class="d-meta">{{ detail.species }} · {{ detail.breed || '未知品种' }} · {{ detail.gender === 1 ? '公' : detail.gender === 2 ? '母' : '未知' }} · {{ detail.ageMonth ?? '-' }} 个月 · {{ detail.size || '中' }}体型</div>
            <div class="d-meta">发布人：{{ detail.publisherNickname || `用户 #${detail.userId}` }}（{{ detail.city || '未填城市' }}） · 提交于 {{ fmtTime(detail.createTime) }}</div>
            <div class="d-tags">
              <el-tag size="small" :type="detail.vaccinated ? 'success' : 'info'">{{ detail.vaccinated ? '已免疫' : '未免疫' }}</el-tag>
              <el-tag size="small" :type="detail.neutered ? 'success' : 'info'">{{ detail.neutered ? '已绝育' : '未绝育' }}</el-tag>
              <el-tag size="small" :type="detail.dewormed ? 'success' : 'info'">{{ detail.dewormed ? '已驱虫' : '未驱虫' }}</el-tag>
            </div>
          </div>
        </div>
        <el-descriptions :column="2" border size="small" style="margin-top:14px">
          <el-descriptions-item label="健康描述" :span="2">{{ detail.health || '-' }}</el-descriptions-item>
          <el-descriptions-item label="性格特点" :span="2">{{ detail.personality || '-' }}</el-descriptions-item>
          <el-descriptions-item label="送养故事" :span="2">{{ detail.story || '-' }}</el-descriptions-item>
          <el-descriptions-item label="归属救助站">{{ detail.shelterName || (detail.suggestedShelterName ? `建议：${detail.suggestedShelterName}` : '审核通过时选择') }}</el-descriptions-item>
          <el-descriptions-item label="审核信息">{{ detail.reviewTime ? `${detail.reviewerName || '管理员'} · ${fmtTime(detail.reviewTime)}` : '-' }}</el-descriptions-item>
          <el-descriptions-item v-if="detail.rejectReason" label="驳回原因" :span="2">
            <span style="color:var(--color-danger)">{{ detail.rejectReason }}</span>
          </el-descriptions-item>
        </el-descriptions>
        <div v-if="detail.images && detail.images.length" class="d-imgs">
          <img v-for="img in detail.images" :key="img" :src="img" class="d-img" alt="宠物图片" />
        </div>
      </div>
      <template #footer>
        <template v-if="detail && detail.status === 0">
          <el-button type="danger" plain @click="openReject(detail)">驳回</el-button>
          <el-button type="success" @click="openApprove(detail)">审核通过并发布</el-button>
        </template>
        <el-button @click="detailOpen = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 通过：选择归属救助站 -->
    <el-dialog v-model="approveOpen" title="审核通过并发布" width="460px">
      <div class="dlg-tip">通过后将生成正式宠物档案并在用户端展示，请选择归属救助站：</div>
      <el-select v-model="approveForm.shelterId" placeholder="请选择归属救助站" style="width: 100%" filterable>
        <el-option v-for="s in shelters" :key="s.id" :label="`${s.name}（${s.address || '地址未填'}）`" :value="s.id" />
      </el-select>
      <div v-if="approveTarget?.suggestedShelterId" class="dlg-hint">已按发布人城市「{{ approveTarget.city }}」推荐：{{ approveTarget.suggestedShelterName }}</div>
      <template #footer>
        <el-button @click="approveOpen = false">取消</el-button>
        <el-button type="success" :loading="submitting" @click="doApprove">确认通过</el-button>
      </template>
    </el-dialog>

    <!-- 驳回：填写原因 -->
    <el-dialog v-model="rejectOpen" title="驳回送养申请" width="460px">
      <div class="dlg-tip">驳回原因会通过站内信发送给发布人，发布人可修改后重新提交。</div>
      <el-input v-model="rejectForm.reason" type="textarea" :rows="4" maxlength="200" show-word-limit placeholder="请填写驳回原因，例如：照片不清晰，请补充宠物正面照" />
      <template #footer>
        <el-button @click="rejectOpen = false">取消</el-button>
        <el-button type="danger" :loading="submitting" @click="doReject">确认驳回</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const pendingCount = ref(0)
const shelters = ref([])
const query = reactive({ status: 0, keyword: '', species: '', page: 1, size: 10 })

const stMap = {
  0: { label: '待审核', type: 'warning' },
  1: { label: '已通过', type: 'success' },
  2: { label: '已驳回', type: 'danger' },
  3: { label: '已撤回', type: 'info' },
}
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

const detailOpen = ref(false)
const detail = ref(null)
const approveOpen = ref(false)
const approveTarget = ref(null)
const approveForm = reactive({ shelterId: null })
const rejectOpen = ref(false)
const rejectForm = reactive({ id: null, reason: '' })
const submitting = ref(false)

async function load(p = query.page) {
  query.page = p
  loading.value = true
  try {
    const res = await http.get('/admin/pet-submissions', {
      params: { ...query, status: query.status === 'all' ? undefined : query.status, species: query.species || undefined },
    })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function reset() {
  query.keyword = ''
  query.species = ''
  load(1)
}

async function refreshPending() {
  try {
    pendingCount.value = await http.get('/admin/pet-submissions/pending-count')
    window.dispatchEvent(new Event('pet-review-changed'))
  } catch { /* ignore */ }
}

async function openDetail(row) {
  detail.value = await http.get(`/admin/pet-submissions/${row.id}`)
  detailOpen.value = true
}

function openApprove(row) {
  approveTarget.value = row
  approveForm.shelterId = row.suggestedShelterId || shelters.value[0]?.id || null
  detailOpen.value = false
  approveOpen.value = true
}

function openReject(row) {
  rejectForm.id = row.id
  rejectForm.reason = ''
  detailOpen.value = false
  rejectOpen.value = true
}

async function doApprove() {
  if (!approveForm.shelterId) return ElMessage.warning('请选择归属救助站')
  const shelter = shelters.value.find((s) => s.id === approveForm.shelterId)
  await ElMessageBox.confirm(
    `确认通过「${approveTarget.value.name}」的送养申请？通过后将发布到用户端，并归属「${shelter?.name || '所选救助站'}」。`,
    '审核确认',
  )
  submitting.value = true
  try {
    await http.post(`/admin/pet-submissions/${approveTarget.value.id}/approve`, { shelterId: approveForm.shelterId })
    ElMessage.success('已通过审核并发布')
    approveOpen.value = false
    await Promise.all([load(1), refreshPending()])
  } finally {
    submitting.value = false
  }
}

async function doReject() {
  const reason = (rejectForm.reason || '').trim()
  if (!reason) return ElMessage.warning('请填写驳回原因')
  submitting.value = true
  try {
    await http.post(`/admin/pet-submissions/${rejectForm.id}/reject`, { reason })
    ElMessage.success('已驳回并通知发布人')
    rejectOpen.value = false
    await Promise.all([load(1), refreshPending()])
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  load(1)
  refreshPending()
  try {
    shelters.value = await http.get('/api/shelters') || []
  } catch { /* ignore */ }
})
</script>

<style scoped>
.review-tip {
  margin-bottom: 14px; padding: 10px 14px; border-radius: 10px; font-size: 13px; line-height: 1.6;
  background: #FFF8EE; border: 1px solid #f4d9b8; color: #8a5a20;
}
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
.pet-cell { display: flex; align-items: center; gap: 10px; }
.pet-thumb-img { width: 44px; height: 44px; border-radius: 10px; object-fit: cover; background: #f3f3f3; flex-shrink: 0; }
.pet-name { font-weight: 600; }
.pet-meta { font-size: 12px; color: var(--color-text-muted); margin-top: 2px; }
.d-head { display: flex; gap: 14px; }
.d-cover { width: 96px; height: 96px; border-radius: 12px; object-fit: cover; background: #f3f3f3; flex-shrink: 0; }
.d-name { font-size: 16px; font-weight: 700; }
.d-meta { font-size: 12px; color: var(--color-text-muted); margin-top: 6px; line-height: 1.6; }
.d-tags { display: flex; gap: 6px; margin-top: 8px; }
.d-imgs { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 12px; }
.d-img { width: 92px; height: 92px; border-radius: 10px; object-fit: cover; }
.dlg-tip { font-size: 13px; color: var(--color-text-secondary); line-height: 1.6; margin-bottom: 12px; }
.dlg-hint { font-size: 12px; color: var(--color-text-muted); margin-top: 8px; }
</style>
