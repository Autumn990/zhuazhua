<template>
  <div>
    <div class="kpi-row">
      <div class="kpi-mini">
        <div class="label">在售公益商品</div>
        <div class="val num">{{ summary.onShelf }}</div>
      </div>
      <div class="kpi-mini">
        <div class="label">商品总数</div>
        <div class="val num">{{ summary.total }}</div>
      </div>
      <div class="kpi-mini">
        <div class="label">已下架商品</div>
        <div class="val num">{{ summary.offShelf }}</div>
      </div>
    </div>

    <div class="page-card">
      <div class="page-head">
        <div class="page-title">商品管理</div>
        <el-button class="btn-orange" @click="openEdit()">
          <el-icon><Plus /></el-icon> 新增商品
        </el-button>
      </div>

      <div class="prod-tip">
        这里发布的商品会同时用于「宠物用品商城」与「公益限时抢购」——不限制商品种类，可自由发布任意商品；发布时<strong>必须选择分类</strong>（也可直接输入新分类）。
      </div>

      <div class="filter-bar">
        <el-input v-model="query.keyword" placeholder="搜索商品名称" clearable style="width: 220px" @keyup.enter="load(1)" />
        <el-select v-model="query.category" placeholder="全部分类（可输入）" clearable filterable allow-create default-first-option style="width: 170px" @change="load(1)">
          <el-option v-for="c in categoryOptions" :key="c" :label="c" :value="c" />
        </el-select>
        <el-button type="primary" @click="load(1)">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading" style="width: 100%">
        <el-table-column label="商品信息" min-width="220">
          <template #default="{ row }">
            <div style="display:flex;align-items:center;gap:10px">
              <img :src="row.cover || '/static/prod/food.jpg'" class="prod-thumb" alt="" />
              <span>{{ row.name }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="category" label="分类" width="100" />
        <el-table-column label="参考价" width="100">
          <template #default="{ row }"><span class="num" style="color:var(--color-primary);font-weight:700">¥{{ Number(row.price || 0).toFixed(2) }}</span></template>
        </el-table-column>
        <el-table-column label="库存 / 销量" width="130">
          <template #default="{ row }">
            <span class="num" :style="{ color: (row.stock ?? 0) <= 10 ? 'var(--color-danger)' : 'inherit', fontWeight: 600 }">{{ row.stock ?? 0 }}</span>
            <span class="muted" style="font-size:12px"> / 已售 {{ row.sales ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '上架' : '下架' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'danger' : 'success'" @click="toggle(row)">
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pager">
        <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
      </div>
    </div>

    <el-dialog v-model="dialogOpen" :title="form.id ? '编辑商品' : '新增商品'" width="520px">
      <el-form :model="form" label-width="85px">
        <el-form-item label="商品名称" required><el-input v-model="form.name" maxlength="64" show-word-limit placeholder="任意商品名称" /></el-form-item>
        <el-form-item label="商品分类" required>
          <el-select
            v-model="form.category"
            placeholder="请选择分类，或直接输入新分类后回车"
            filterable
            allow-create
            default-first-option
            style="width: 100%"
          >
            <el-option v-for="c in categoryOptions" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="参考价"><el-input-number v-model="form.price" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="库存"><el-input-number v-model="form.stock" :min="0" :max="99999" style="width: 100%" /></el-form-item>
        <el-form-item label="封面图">
          <div style="display:flex;gap:8px;width:100%;align-items:center">
            <el-input v-model="form.cover" maxlength="255" placeholder="/static/prod/food.jpg 或上传后地址" />
            <label class="el-button el-button--default" style="cursor:pointer;margin:0">
              <input type="file" accept="image/*" hidden @change="onUploadCover" />
              上传
            </label>
          </div>
        </el-form-item>
        <el-form-item label="商品详情"><el-input v-model="form.detail" type="textarea" :rows="3" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button class="btn-orange" :loading="saving" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '@/api/http'

const loading = ref(false)
const list = ref([])
const total = ref(0)
const summary = reactive({ total: 0, onShelf: 0, offShelf: 0 })
const categoryOptions = ref(['宠物粮', '驱虫药', '保暖窝', '猫砂', '零食', '玩具', '清洁护理', '其他'])
const query = reactive({ keyword: '', category: '', page: 1, size: 10 })
const dialogOpen = ref(false)
const saving = ref(false)
const form = reactive({ id: null, name: '', category: '宠物粮', price: 0, stock: 100, cover: '', detail: '', status: 1 })

async function loadSummary() {
  try {
    Object.assign(summary, await http.get('/admin/products/summary'))
  } catch { /* ignore */ }
}

async function load(p = query.page) {
  query.page = p; loading.value = true
  try {
    const [res] = await Promise.all([
      http.get('/admin/products', { params: query }),
      loadSummary(),
    ])
    list.value = res.list || []; total.value = res.total || 0
  } finally { loading.value = false }
}

async function onUploadCover(e) {
  const file = e.target.files?.[0]
  e.target.value = ''
  if (!file) return
  if (file.size > 5 * 1024 * 1024) return ElMessage.warning('图片大小不能超过 5MB')
  const fd = new FormData()
  fd.append('file', file)
  form.cover = await http.post('/api/upload', fd)
  ElMessage.success('上传成功')
}
function openEdit(row) {
  if (row) Object.assign(form, row)
  else Object.assign(form, { id: null, name: '', category: '宠物粮', price: 0, stock: 100, cover: '', detail: '', status: 1 })
  dialogOpen.value = true
}
async function save() {
  if (saving.value) return
  const name = (form.name || '').trim()
  const category = (form.category || '').trim()
  if (!name) return ElMessage.warning('请填写商品名称')
  if (name.length > 64) return ElMessage.warning('商品名称最多 64 个字')
  if (!category) return ElMessage.warning('请选择商品分类')
  if (category.length > 16) return ElMessage.warning('商品分类最多 16 个字')
  // 输入的新分类同步进下拉选项，便于后续筛选复用
  if (!categoryOptions.value.includes(category)) categoryOptions.value.push(category)
  const payload = { ...form, name, category }
  saving.value = true
  try {
    if (form.id) await http.put(`/admin/products/${form.id}`, payload)
    else await http.post('/admin/products', payload)
    ElMessage.success('已保存'); dialogOpen.value = false; load()
  } finally {
    saving.value = false
  }
}
async function toggle(row) {
  await http.put(`/admin/products/${row.id}`, { ...row, status: row.status === 1 ? 0 : 1 })
  ElMessage.success('状态已更新'); load()
}
onMounted(() => load(1))
</script>

<style scoped>
.kpi-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; margin-bottom: 16px; }
.kpi-mini { background: #fff; border: 1px solid var(--color-border-default); border-radius: var(--radius-md); padding: 16px 20px; box-shadow: var(--shadow-sm); }
.kpi-mini .label { font-size: 13px; color: var(--color-text-secondary); margin-bottom: 6px; }
.kpi-mini .val { font-size: 26px; font-weight: 700; }
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; }
.prod-tip {
  margin-bottom: 14px; padding: 10px 14px; border-radius: 10px; font-size: 13px; line-height: 1.6;
  background: #FFF8EE; border: 1px solid #f4d9b8; color: #8a5a20;
}
.prod-thumb { width: 40px; height: 40px; border-radius: 8px; object-fit: cover; flex-shrink: 0; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
</style>
