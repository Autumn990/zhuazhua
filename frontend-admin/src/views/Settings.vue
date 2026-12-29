<template>
  <div class="settings-grid">
    <div class="page-card">
      <div class="page-head">
        <div class="page-title">救助站基本资料</div>
        <el-tag :type="certMap[form.certStatus]?.type || 'info'">{{ certMap[form.certStatus]?.label || '-' }}</el-tag>
      </div>

      <el-form :model="form" label-width="95px">
        <el-form-item label="救助站名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="联系电话"><el-input v-model="form.phone" /></el-form-item>
        <el-form-item label="开放时间"><el-input v-model="form.businessHours" placeholder="09:00-18:00" /></el-form-item>
        <el-form-item label="地址"><el-input v-model="form.address" /></el-form-item>
        <el-form-item label="救助站简介"><el-input v-model="form.intro" type="textarea" :rows="4" /></el-form-item>
        <el-form-item>
          <el-button class="btn-orange" :loading="saving" @click="onSave">保存资料</el-button>
        </el-form-item>
      </el-form>
    </div>

    <div class="page-card">
      <div class="page-head">
        <div class="page-title">机构认证材料</div>
      </div>
      <p style="font-size: 13px; color: var(--color-text-secondary); line-height: 1.6">
        提交机构资质证明图片 URL 后，认证状态将变更为「审核中」，完成认证后在 C 端展示官方救助站徽标。
      </p>
      <el-form label-position="top">
        <el-form-item label="认证材料图片（私有加密存储）">
          <div style="display:flex;gap:8px;width:100%;align-items:center">
            <el-input v-model="certImage" :disabled="form.certStatus === 2" placeholder="请点击右侧按钮上传资质图片" />
            <label v-if="form.certStatus !== 2" class="el-button el-button--default" style="cursor:pointer;margin:0">
              <input type="file" accept="image/*" hidden @change="onUploadCert" />
              上传
            </label>
          </div>
          <div v-if="certPreviewUrl" class="cert-preview-box">
            <img :src="certPreviewUrl" alt="认证材料预览" class="cert-thumb" @click="previewOpen = true" />
            <span class="cert-tip">已通过鉴权加载私有图片（点击放大）</span>
          </div>
          <div v-else-if="certPreviewError" class="cert-tip err">{{ certPreviewError }}</div>
        </el-form-item>
        <el-button type="primary" :disabled="form.certStatus === 2" :loading="certSubmitting" @click="onSubmitCert">
          {{ form.certStatus === 2 ? '已完成认证' : '提交认证材料' }}
        </el-button>
      </el-form>
    </div>

    <el-dialog v-model="previewOpen" title="认证材料预览" width="640px">
      <div style="text-align:center">
        <img v-if="certPreviewUrl" :src="certPreviewUrl" alt="认证材料大图" style="max-width:100%;max-height:70vh;border-radius:8px" />
      </div>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, onUnmounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const saving = ref(false)
const certSubmitting = ref(false)
const certImage = ref('')
const certPreviewUrl = ref('')
const certPreviewError = ref('')
const previewOpen = ref(false)
let blobUrl = ''
let previewSeq = 0
const form = reactive({ name: '', phone: '', businessHours: '', address: '', intro: '', certStatus: 0 })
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
  certPreviewUrl.value = ''
  certPreviewError.value = ''
}

async function loadCertPreview(url) {
  const seq = ++previewSeq
  clearBlob()
  const trimmed = (url || '').trim()
  if (!trimmed) return
  if (trimmed.startsWith('/admin/shelter/cert/file/')) {
    try {
      const blob = await http.get(trimmed, { responseType: 'blob' })
      if (seq !== previewSeq) return
      blobUrl = URL.createObjectURL(blob)
      certPreviewUrl.value = blobUrl
    } catch {
      if (seq === previewSeq) certPreviewError.value = '预览加载失败或无权查看'
    }
  } else if (trimmed) {
    certPreviewError.value = '请通过上传按钮提交私有认证材料'
  }
}

watch(certImage, (val) => {
  loadCertPreview(val)
})

async function load() {
  const data = await http.get('/admin/shelter')
  Object.assign(form, data)
  certImage.value = data.certImage || ''
  auth.shelter = data
}

async function onSave() {
  saving.value = true
  try {
    const data = await http.put('/admin/shelter', form)
    Object.assign(form, data)
    auth.shelter = data
    ElMessage.success('资料已保存')
  } finally {
    saving.value = false
  }
}

async function onUploadCert(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  if (file.size > 5 * 1024 * 1024) return ElMessage.warning('图片大小不能超过 5MB')
  const fd = new FormData()
  fd.append('file', file)
  certImage.value = await http.post('/api/upload/cert', fd)
  ElMessage.success('认证材料已安全上传')
}

async function onSubmitCert() {
  if (certSubmitting.value) return
  if (form.certStatus === 2) return ElMessage.info('该救助站已通过认证')
  if (!certImage.value.trim()) return ElMessage.warning('请上传或填写认证材料 URL')
  certSubmitting.value = true
  try {
    await http.post('/admin/shelter/cert', { certImage: certImage.value.trim() })
    ElMessage.success('已提交认证材料')
    load()
  } finally {
    certSubmitting.value = false
  }
}

onMounted(load)
onUnmounted(clearBlob)
</script>

<style scoped>
.settings-grid { display: grid; grid-template-columns: 1.4fr 1fr; gap: 16px; }
.cert-preview-box { margin-top: 10px; display: flex; align-items: center; gap: 10px; }
.cert-thumb { width: 96px; height: 96px; object-fit: cover; border-radius: 8px; border: 1px solid var(--color-border-default); cursor: pointer; }
.cert-tip { font-size: 12px; color: var(--color-text-muted); }
.cert-tip.err { color: var(--color-danger); margin-top: 6px; }
@media (max-width: 1000px) { .settings-grid { grid-template-columns: 1fr; } }
</style>
