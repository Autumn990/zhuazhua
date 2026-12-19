<template>
  <div class="settings-grid">
    <div class="page-card">
      <div class="page-head">
        <div class="page-title">救助站基本资料（A13）</div>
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
        <el-form-item label="认证材料 URL">
          <el-input v-model="certImage" placeholder="请输入已上传的资质图片地址" />
        </el-form-item>
        <el-button type="primary" @click="onSubmitCert">提交认证材料</el-button>
      </el-form>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
const saving = ref(false)
const certImage = ref('')
const form = reactive({ name: '', phone: '', businessHours: '', address: '', intro: '', certStatus: 0 })
const certMap = {
  0: { label: '未认证', type: 'info' },
  1: { label: '审核中', type: 'warning' },
  2: { label: '已认证', type: 'success' },
}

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

async function onSubmitCert() {
  if (!certImage.value.trim()) return ElMessage.warning('请填写认证材料 URL')
  await http.post('/admin/shelter/cert', { certImage: certImage.value.trim() })
  ElMessage.success('已提交认证材料')
  load()
}

onMounted(load)
</script>

<style scoped>
.settings-grid { display: grid; grid-template-columns: 1.4fr 1fr; gap: 16px; }
@media (max-width: 1000px) { .settings-grid { grid-template-columns: 1fr; } }
</style>
