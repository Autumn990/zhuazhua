<template>
  <div v-loading="loading">
    <div class="page-head" style="margin-bottom: 14px">
      <div class="page-title">
        领养申请审核详情
        <el-tag v-if="app" :type="stMap[app.status]?.type">{{ stMap[app.status]?.label }}</el-tag>
      </div>
      <el-button @click="$router.push('/adoptions')">← 返回列表</el-button>
    </div>

    <div v-if="detail" class="a05-grid">
      <!-- 左列：宠物卡片 + 领养人问卷 -->
      <div class="a05-left">
        <div class="page-card" style="margin-bottom: 16px">
          <div class="sec-h">领养宠物信息</div>
          <div class="pet-row">
            <img :src="detail.petCover || '/static/pet/orange.jpg'" class="pet-pic" alt="" />
            <div>
              <strong style="font-size: 18px">{{ detail.petName }}</strong>
              <div class="muted" style="font-size: 12px; margin-top: 4px">宠物 ID：#{{ detail.petId }}</div>
              <div style="margin-top: 8px; display: flex; gap: 6px">
                <el-tag size="small" type="success">{{ detail.shelterName || auth.shelter?.name || '认证救助站' }}</el-tag>
                <el-tag size="small" effect="plain">官方认证档案</el-tag>
              </div>
            </div>
          </div>
        </div>

        <div class="page-card">
          <div class="sec-h">领养人及申请问卷</div>
          <el-descriptions :column="2" border>
            <el-descriptions-item label="申请单号">{{ app.appNo }}</el-descriptions-item>
            <el-descriptions-item label="提交时间">{{ fmtTime(app.createTime) }}</el-descriptions-item>
            <el-descriptions-item label="申请人姓名">{{ app.realName }}</el-descriptions-item>
            <el-descriptions-item label="联系电话">
              <span>{{ plainPhone || app.phone }}</span>
              <el-button v-if="!plainPhone && (app.status === 0 || app.status === 1)" link type="primary" size="small" style="margin-left:8px" @click="revealPhone">
                查看完整号码
              </el-button>
            </el-descriptions-item>
            <el-descriptions-item label="所在城市">{{ app.city }}</el-descriptions-item>
            <el-descriptions-item label="职业">{{ app.occupation || '-' }}</el-descriptions-item>
            <el-descriptions-item label="居住条件">{{ app.housing }}</el-descriptions-item>
            <el-descriptions-item label="养宠经验">{{ app.hasExperience ? '有养宠经验' : '新手' }}</el-descriptions-item>
            <el-descriptions-item label="家人意见" :span="2">{{ app.familyAgree ? '全部同意并支持回访' : '未确认' }}</el-descriptions-item>
            <el-descriptions-item label="领养原因" :span="2">{{ app.reason }}</el-descriptions-item>
            <el-descriptions-item v-if="app.rejectReason" label="驳回原因" :span="2">
              <span style="color: var(--color-danger)">{{ app.rejectReason }}</span>
            </el-descriptions-item>
          </el-descriptions>
        </div>
      </div>

      <!-- 右列：审核意见 + 快捷驳回原因 + 时间线 -->
      <div class="a05-right">
        <div class="page-card" style="margin-bottom: 16px">
          <div class="sec-h">审核意见与处理</div>
          <template v-if="app.status === 0">
            <el-input v-model="rejectReason" type="textarea" :rows="4" placeholder="填写审核意见或驳回原因（驳回时必填，将通知申请人）" />
            <div style="font-size: 12px; color: var(--color-text-muted); margin: 10px 0 6px">快捷驳回原因</div>
            <div class="quick-tags">
              <span v-for="t in quickReasons" :key="t" class="q-tag" @click="rejectReason = t">{{ t }}</span>
            </div>
            <el-button class="btn-orange" style="width: 100%; margin-top: 14px" size="large" :loading="submitting" @click="onApprove">
              ✓ 通过申请（宠物 → 已领养）
            </el-button>
            <el-button type="danger" style="width: 100%; margin: 10px 0 0" size="large" :loading="submitting" @click="onReject">
              ✕ 驳回申请（宠物 → 待领养）
            </el-button>
          </template>
          <div v-else style="color: var(--color-text-secondary); font-size: 13px">
            该申请已完成审核（当前状态：<strong>{{ stMap[app.status]?.label }}</strong>）。
          </div>
        </div>

        <div class="page-card">
          <div class="sec-h">审核时间线</div>
          <el-timeline>
            <el-timeline-item
              v-for="t in detail.timeline"
              :key="t.id"
              :timestamp="fmtTime(t.createTime)"
              placement="top"
              color="#4E7D5B"
            >
              <strong>{{ t.node }}</strong>
              <div style="color: var(--color-text-secondary); margin-top: 4px; font-size: 12px">{{ t.remark }}</div>
            </el-timeline-item>
          </el-timeline>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const route = useRoute()
const auth = useAuthStore()
const loading = ref(false)
const submitting = ref(false)
const detail = ref(null)
const plainPhone = ref('')
const app = computed(() => detail.value?.application)
const rejectReason = ref('')
const quickReasons = ['未封窗/封窗不合格', '家庭意见不一致', '养宠理念不合', '居住不稳定', '电话联系未接通', '资料不完整']
const stMap = { 0: { label: '待审核', type: 'warning' }, 1: { label: '已通过', type: 'success' }, 2: { label: '已驳回', type: 'danger' }, 3: { label: '已取消', type: 'info' } }
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load() {
  loading.value = true
  plainPhone.value = ''
  try { detail.value = await http.get(`/admin/adoptions/${route.params.id}`) } finally { loading.value = false }
}

async function revealPhone() {
  const res = await http.get(`/admin/adoptions/${route.params.id}/contact`)
  plainPhone.value = res.phone || ''
}

async function onApprove() {
  if (submitting.value) return
  await ElMessageBox.confirm('确认通过该领养申请？通过后宠物状态将变更为「已领养」。', '审核确认')
  submitting.value = true
  try {
    await http.post(`/admin/adoptions/${route.params.id}/approve`)
    ElMessage.success('已通过审核')
    window.dispatchEvent(new Event('admin-pending-changed'))
    load()
  } finally {
    submitting.value = false
  }
}

async function onReject() {
  if (submitting.value) return
  if (!rejectReason.value.trim()) return ElMessage.warning('请先填写或点击快捷驳回原因')
  submitting.value = true
  try {
    await http.post(`/admin/adoptions/${route.params.id}/reject`, { reason: rejectReason.value.trim() })
    ElMessage.success('已驳回申请，宠物已恢复待领养')
    window.dispatchEvent(new Event('admin-pending-changed'))
    load()
  } finally {
    submitting.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.a05-grid { display: grid; grid-template-columns: 1.55fr 1fr; gap: 16px; align-items: start; }
.sec-h { font-weight: 700; font-size: 15px; margin-bottom: 14px; }
.pet-row { display: flex; align-items: center; gap: 16px; }
.pet-pic { width: 92px; height: 92px; border-radius: 12px; object-fit: cover; object-position: center 22%; }
.quick-tags { display: flex; gap: 6px; flex-wrap: wrap; }
.q-tag { padding: 3px 9px; border-radius: 6px; font-size: 12px; background: var(--color-bg-subtle); border: 1px solid var(--color-border-default); cursor: pointer; }
.q-tag:hover { border-color: var(--color-primary); color: var(--color-primary); }
@media (max-width: 1000px) { .a05-grid { grid-template-columns: 1fr; } }
</style>
