<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">{{ isEdit ? '编辑宠物档案' : '新增宠物档案' }}</div>
      <el-button @click="$router.push('/pets')">返回列表</el-button>
    </div>

    <el-form :model="form" label-width="100px" style="max-width: 720px" v-loading="loading">
      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="宠物昵称" required>
            <el-input v-model="form.name" placeholder="例如：橘子" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="物种" required>
            <el-select v-model="form.species" style="width: 100%">
              <el-option label="猫" value="猫" />
              <el-option label="狗" value="狗" />
              <el-option label="其他" value="其他" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="品种">
            <el-input v-model="form.breed" placeholder="例如：中华田园猫" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="性别">
            <el-radio-group v-model="form.gender">
              <el-radio :value="1">公</el-radio>
              <el-radio :value="2">母</el-radio>
              <el-radio :value="0">未知</el-radio>
            </el-radio-group>
          </el-form-item>
        </el-col>
      </el-row>

      <el-row :gutter="16">
        <el-col :span="12">
          <el-form-item label="年龄(月)">
            <el-input-number v-model="form.ageMonth" :min="0" :max="360" style="width: 100%" />
          </el-form-item>
        </el-col>
        <el-col :span="12">
          <el-form-item label="体型">
            <el-select v-model="form.size" style="width: 100%">
              <el-option label="小" value="小" />
              <el-option label="中" value="中" />
              <el-option label="大" value="大" />
            </el-select>
          </el-form-item>
        </el-col>
      </el-row>

      <el-form-item label="医疗情况">
        <el-checkbox v-model="form.vaccinated" :true-value="1" :false-value="0">已免疫</el-checkbox>
        <el-checkbox v-model="form.neutered" :true-value="1" :false-value="0">已绝育</el-checkbox>
        <el-checkbox v-model="form.dewormed" :true-value="1" :false-value="0">已驱虫</el-checkbox>
      </el-form-item>

      <el-form-item label="健康描述">
        <el-input v-model="form.health" placeholder="例如：健康，已驱虫" />
      </el-form-item>
      <el-form-item label="性格特点">
        <el-input v-model="form.personality" placeholder="例如：亲人、爱撒娇" />
      </el-form-item>
      <el-form-item label="救助故事">
        <el-input v-model="form.story" type="textarea" :rows="4" placeholder="描述它的救助经历和习惯" />
      </el-form-item>
      <el-form-item label="封面图">
        <div style="display:flex;gap:10px;width:100%;align-items:center">
          <el-input v-model="form.cover" placeholder="/static/pet/orange.jpg 或上传后地址" />
          <label class="el-button el-button--default" :class="{ 'is-disabled': uploading }" style="cursor:pointer;margin:0">
            <input type="file" accept="image/*" hidden :disabled="uploading" @change="onUploadCover" />
            {{ uploading ? '上传中...' : '上传图片' }}
          </label>
        </div>
        <img v-if="form.cover" :src="form.cover" alt="封面预览" style="margin-top:8px;width:88px;height:88px;object-fit:cover;border-radius:10px;border:1px solid var(--color-border-default)" @error="(e) => (e.target.style.display = 'none')" />
      </el-form-item>
      <el-form-item v-if="isEdit" label="当前状态">
        <el-tag>{{ { 0: '待领养', 1: '审核中', 2: '已领养', 3: '已下架' }[form.status] || '-' }}</el-tag>
        <span style="margin-left:8px;font-size:12px;color:var(--color-text-muted)">状态由领养审核或列表上下架控制</span>
      </el-form-item>

      <el-form-item>
        <el-button class="btn-orange" :loading="saving" @click="onSave">保存档案（主动删除缓存）</el-button>
        <el-button @click="$router.push('/pets')">取消</el-button>
      </el-form-item>
    </el-form>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { onBeforeRouteLeave, useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const route = useRoute()
const router = useRouter()
const isEdit = computed(() => !!route.params.id)
const loading = ref(false)
const saving = ref(false)
const uploading = ref(false)
const savedSnapshot = ref('')
const form = reactive({
  name: '', species: '猫', breed: '', gender: 1, ageMonth: 6, size: '中',
  vaccinated: 1, neutered: 0, dewormed: 1, health: '', personality: '',
  story: '', cover: '', status: 0,
})
const snapshot = () => JSON.stringify({ ...form, status: undefined })

onMounted(async () => {
  if (!isEdit.value) {
    savedSnapshot.value = snapshot()
    return
  }
  loading.value = true
  try {
    const data = await http.get(`/admin/pets/${route.params.id}`)
    Object.assign(form, data)
    savedSnapshot.value = snapshot()
  } finally {
    loading.value = false
  }
})

onBeforeRouteLeave(async () => {
  if (saving.value || !savedSnapshot.value || snapshot() === savedSnapshot.value) return true
  try {
    await ElMessageBox.confirm('当前宠物档案有未保存的修改，确认离开吗？', '离开提醒', {
      confirmButtonText: '离开', cancelButtonText: '留下编辑', type: 'warning',
    })
    return true
  } catch {
    return false
  }
})

async function onUploadCover(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  if (file.size > 5 * 1024 * 1024) return ElMessage.warning('图片大小不能超过 5MB')
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', file)
    form.cover = await http.post('/api/upload', fd)
    ElMessage.success('图片上传成功')
  } finally {
    uploading.value = false
  }
}

async function onSave() {
  if (!form.name) return ElMessage.warning('请填写宠物昵称')
  saving.value = true
  try {
    const payload = { ...form }
    delete payload.status
    if (isEdit.value) {
      await http.put(`/admin/pets/${route.params.id}`, payload)
      ElMessage.success('档案已更新，对应 Redis 缓存已删除')
    } else {
      await http.post('/admin/pets', payload)
      ElMessage.success('新增成功')
    }
    savedSnapshot.value = snapshot()
    router.push('/pets')
  } finally {
    saving.value = false
  }
}
</script>
