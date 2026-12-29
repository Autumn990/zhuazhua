<template>
  <div class="notice-grid">
    <div class="page-card">
      <div class="page-head">
        <div class="page-title">发布新版领养须知</div>
        <el-tag type="success">当前生效 v{{ currentVersion }}</el-tag>
      </div>
      <el-input
        v-model="content"
        type="textarea"
        :rows="12"
        maxlength="10000"
        show-word-limit
        placeholder="请输入领养须知正文（支持换行）"
      />
      <div style="margin-top: 14px; display: flex; align-items: center; gap: 12px">
        <el-button class="btn-orange" :loading="saving" @click="onPublish">发布新版（先写库再删缓存）</el-button>
        <span style="font-size: 12px; color: var(--color-text-muted)">发布后旧版本自动归档为历史，Redis 缓存将主动失效。</span>
      </div>
    </div>

    <div class="page-card">
      <div class="page-head">
        <div class="page-title">版本历史</div>
      </div>
      <el-timeline>
        <el-timeline-item
          v-for="item in history"
          :key="item.id"
          :color="item.status === 1 ? '#4E7D5B' : '#9FA39E'"
          :timestamp="fmtTime(item.publishTime || item.createTime)"
          placement="top"
        >
          <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 6px">
            <strong>v{{ item.versionNo }}</strong>
            <el-tag size="small" :type="item.status === 1 ? 'success' : 'info'">
              {{ item.status === 1 ? '当前生效' : '历史版本' }}
            </el-tag>
          </div>
          <pre class="notice-pre">{{ item.content }}</pre>
        </el-timeline-item>
      </el-timeline>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const history = ref([])
const content = ref('')
const savedContent = ref('')
const saving = ref(false)

const currentVersion = computed(() => history.value.find((h) => h.status === 1)?.versionNo || 0)
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function load() {
  history.value = await http.get('/admin/notice')
  const cur = history.value.find((h) => h.status === 1)
  if (cur && !content.value) {
    content.value = cur.content
    savedContent.value = cur.content
  }
}

onBeforeRouteLeave(async () => {
  if (saving.value || content.value === savedContent.value) return true
  try {
    await ElMessageBox.confirm('当前领养须知草稿尚未发布，确认离开吗？', '离开提醒', {
      confirmButtonText: '离开', cancelButtonText: '继续编辑', type: 'warning',
    })
    return true
  } catch {
    return false
  }
})

async function onPublish() {
  if (!content.value.trim()) return ElMessage.warning('请输入须知内容')
  await ElMessageBox.confirm('确认发布新版领养须知？', '发布确认')
  saving.value = true
  try {
    await http.post('/admin/notice/publish', { content: content.value.trim() })
    savedContent.value = content.value
    ElMessage.success('新版领养须知已发布，缓存已删除')
    await load()
  } finally {
    saving.value = false
  }
}

onMounted(load)
</script>

<style scoped>
.notice-grid { display: grid; grid-template-columns: 1.2fr 1fr; gap: 16px; }
.notice-pre {
  margin: 0; white-space: pre-wrap; font-family: inherit; font-size: 13px;
  color: var(--color-text-secondary); background: var(--color-bg-subtle);
  padding: 10px 12px; border-radius: 8px;
}
@media (max-width: 1000px) { .notice-grid { grid-template-columns: 1fr; } }
</style>
