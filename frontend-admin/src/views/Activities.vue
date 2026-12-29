<template>
  <div>
    <div class="kpi-row">
      <div class="kpi-mini">
        <div class="label">进行中活动</div>
        <div class="val num">{{ ongoingCount }}</div>
      </div>
      <div class="kpi-mini">
        <div class="label">待开始活动</div>
        <div class="val num">{{ notStartedCount }}</div>
      </div>
      <div class="kpi-mini">
        <div class="label">已预热到 Redis</div>
        <div class="val num">{{ warmedCount }} / {{ list.length }}</div>
      </div>
    </div>

    <div class="page-card">
      <div class="page-head">
        <div class="page-title">抢购活动管理</div>
        <el-button class="btn-orange" @click="openCreate()">
          <el-icon><Plus /></el-icon> 创建抢购活动
        </el-button>
      </div>

      <el-table :data="list" v-loading="loading">
        <el-table-column prop="title" label="活动名称" min-width="180" />
        <el-table-column prop="productName" label="关联公益商品" min-width="150" />
        <el-table-column label="活动时间" width="180">
          <template #default="{ row }">
            <div style="font-size:12px">{{ fmtTime(row.startTime) }}</div>
            <div style="font-size:12px;color:var(--color-text-muted)">至 {{ fmtTime(row.endTime) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="补贴价 / 原价" width="120">
          <template #default="{ row }">
            <div style="color:var(--color-primary);font-weight:700" class="num">¥{{ Number(row.flashPrice || 0).toFixed(2) }}</div>
            <div style="font-size:12px;color:var(--color-text-muted);text-decoration:line-through" class="num">¥{{ Number(row.originalPrice || 0).toFixed(2) }}</div>
          </template>
        </el-table-column>
        <el-table-column label="库存进度" width="160">
          <template #default="{ row }">
            <el-progress :percentage="pct(row)" :color="pct(row) >= 100 ? '#DF534B' : '#4E7D5B'" :stroke-width="8" />
            <div style="font-size:12px;color:var(--color-text-muted)">剩余 {{ row.remainStock }} / {{ row.totalStock }} 份</div>
          </template>
        </el-table-column>
        <el-table-column label="限购规则" width="100">
          <template #default="{ row }"><el-tag size="small" effect="plain">限购 {{ row.limitPerUser }} 份</el-tag></template>
        </el-table-column>
        <el-table-column label="Redis 预热" width="120">
          <template #default="{ row }">
            <el-tag :type="row.warmedUp === 1 ? 'success' : 'warning'" effect="light">
              {{ row.warmedUp === 1 ? '已预热同步' : '待预热' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="phaseMap[row.phase]?.type || 'info'">{{ phaseMap[row.phase]?.label || row.phase }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="290" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openMonitor(row)">库存监控</el-button>
            <el-button v-if="row.warmedUp !== 1 && row.status !== 2" link type="primary" @click="openEditActivity(row)">编辑</el-button>
            <el-button link type="primary" :disabled="row.status === 1" @click="onStatus(row, 1)">
              {{ row.status === 1 ? '已发布' : '发布' }}
            </el-button>
            <el-button link type="success" @click="onWarmup(row)">
              {{ row.status !== 1 ? '预热并发布' : (row.warmedUp === 1 ? '重新预热' : '立即预热') }}
            </el-button>
            <el-button v-if="row.status !== 2" link type="danger" @click="onStatus(row, 2)">关闭</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <el-dialog v-model="dialogOpen" :title="form.id ? '编辑抢购活动' : '创建抢购活动'" width="540px">
      <el-form :model="form" label-width="95px">
        <el-form-item label="活动标题" required><el-input v-model="form.title" maxlength="64" placeholder="例如：公益宠物粮限时抢" /></el-form-item>
        <el-form-item v-if="!form.id" label="商品来源" required>
          <el-radio-group v-model="form.productMode" size="small">
            <el-radio-button value="existing">选择已有商品</el-radio-button>
            <el-radio-button value="new">新建商品</el-radio-button>
          </el-radio-group>
        </el-form-item>
        <template v-if="form.productMode === 'existing' || form.id">
          <el-form-item label="关联商品" required>
            <el-select v-model="form.productId" filterable remote :remote-method="searchProducts" placeholder="输入关键词搜索本救助站商品" style="width: 100%">
              <el-option v-for="p in products" :key="p.id" :label="`${p.name}（${p.category || '未分类'} · ¥${p.price}）`" :value="p.id" />
            </el-select>
          </el-form-item>
        </template>
        <template v-else>
          <div class="new-prod-tip">不限制商品种类，可现场发布任意商品；发布时必须选择分类（也可直接输入新分类后回车）。</div>
          <el-form-item label="商品名称" required><el-input v-model="form.newName" maxlength="64" placeholder="任意商品名称" /></el-form-item>
          <el-form-item label="商品分类" required>
            <el-select v-model="form.newCategory" filterable allow-create default-first-option placeholder="请选择分类，或直接输入新分类后回车" style="width: 100%">
              <el-option v-for="c in categoryOptions" :key="c" :label="c" :value="c" />
            </el-select>
          </el-form-item>
          <el-form-item label="参考价"><el-input-number v-model="form.newPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
          <el-form-item label="商品库存"><el-input-number v-model="form.newStock" :min="0" :max="99999" style="width: 100%" /></el-form-item>
          <el-form-item label="封面图URL"><el-input v-model="form.newCover" maxlength="255" placeholder="/static/prod/food.jpg" /></el-form-item>
          <el-form-item label="商品详情"><el-input v-model="form.newDetail" type="textarea" :rows="2" /></el-form-item>
        </template>
        <el-form-item label="补贴抢购价"><el-input-number v-model="form.flashPrice" :min="0" :precision="2" style="width: 100%" /></el-form-item>
        <el-form-item label="总库存" required><el-input-number v-model="form.totalStock" :min="1" style="width: 100%" /></el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker v-model="form.startTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间" required>
          <el-date-picker v-model="form.endTime" type="datetime" value-format="YYYY-MM-DDTHH:mm:ss" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogOpen = false">取消</el-button>
        <el-button class="btn-orange" :loading="saving" @click="save">{{ form.id ? '保存修改' : '创建活动' }}</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="monOpen" title="Redis / DB 库存实时监控" width="440px">
      <el-descriptions v-if="monData" :column="1" border>
        <el-descriptions-item label="活动 ID">{{ monData.activityId }}</el-descriptions-item>
        <el-descriptions-item label="总库存">{{ monData.totalStock }} 份</el-descriptions-item>
        <el-descriptions-item label="Redis 剩余库存">
          <el-tag :type="monData.redisStock === null ? 'info' : 'success'">
            {{ monData.redisStock === null ? '未预热' : `${monData.redisStock} 份` }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="DB 剩余库存">{{ monData.dbStock }} 份</el-descriptions-item>
        <el-descriptions-item label="Redis 已购用户数">{{ monData.redisBoughtUsers }} 人</el-descriptions-item>
        <el-descriptions-item label="DB 实际订单数">{{ monData.dbOrders }} 单</el-descriptions-item>
      </el-descriptions>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '@/api/http'

const loading = ref(false)
const saving = ref(false)
const list = ref([])
const products = ref([])
const dialogOpen = ref(false)
const monOpen = ref(false)
const monData = ref(null)
const categoryOptions = ref(['宠物粮', '驱虫药', '保暖窝', '猫砂', '零食', '玩具', '清洁护理', '其他'])
const form = reactive({
  id: null, title: '', productMode: 'existing', productId: null, flashPrice: 0, totalStock: 50, startTime: '', endTime: '',
  newName: '', newCategory: '', newPrice: 0, newStock: 100, newCover: '', newDetail: '',
})
let createdNewProductId = null

const ongoingCount = computed(() => list.value.filter((a) => a.phase === 'ONGOING').length)
const notStartedCount = computed(() => list.value.filter((a) => a.phase === 'NOT_STARTED').length)
const warmedCount = computed(() => list.value.filter((a) => a.warmedUp === 1).length)

const phaseMap = {
  DRAFT: { label: '未发布', type: 'info' },
  ONGOING: { label: '进行中', type: 'success' },
  NOT_STARTED: { label: '待开始', type: 'warning' },
  NOT_WARMED: { label: '待预热', type: 'warning' },
  ENDED: { label: '已结束', type: 'info' },
  SOLD_OUT: { label: '已售罄', type: 'danger' },
  CLOSED: { label: '已关闭', type: 'info' },
}
const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')
const pct = (r) => (!r.totalStock ? 0 : Math.min(100, Math.round(((r.totalStock - r.remainStock) / r.totalStock) * 100)))

async function load() {
  loading.value = true
  try {
    list.value = await http.get('/admin/activities')
  } finally {
    loading.value = false
  }
}

async function searchProducts(keyword = '') {
  const res = await http.get('/admin/products', { params: { page: 1, size: 50, keyword: keyword || undefined } })
  products.value = res.list || []
}

async function openCreate() {
  createdNewProductId = null
  await searchProducts()
  Object.assign(form, {
    id: null, title: '', productMode: 'existing', productId: products.value[0]?.id || null, flashPrice: 0, totalStock: 50, startTime: '', endTime: '',
    newName: '', newCategory: '', newPrice: 0, newStock: 100, newCover: '', newDetail: '',
  })
  dialogOpen.value = true
}

async function openEditActivity(row) {
  createdNewProductId = null
  await searchProducts()
  if (row.productId && !products.value.some((p) => p.id === row.productId)) {
    products.value.unshift({ id: row.productId, name: row.productName, category: row.category, price: row.originalPrice })
  }
  Object.assign(form, {
    id: row.id, title: row.title, productMode: 'existing', productId: row.productId,
    flashPrice: row.flashPrice ?? 0, totalStock: row.totalStock ?? 1,
    startTime: row.startTime, endTime: row.endTime,
  })
  dialogOpen.value = true
}

async function save() {
  if (saving.value) return
  const title = (form.title || '').trim()
  if (!title) return ElMessage.warning('请填写活动标题')
  if (!form.startTime || !form.endTime) return ElMessage.warning('请设置活动开始与结束时间')
  if (!form.totalStock || form.totalStock < 1) return ElMessage.warning('总库存必须大于 0')

  saving.value = true
  try {
    let productId = form.productId
    if (!form.id && form.productMode === 'new') {
      if (createdNewProductId) {
        productId = createdNewProductId
      } else {
        const name = (form.newName || '').trim()
        const category = (form.newCategory || '').trim()
        if (!name) return ElMessage.warning('请填写商品名称')
        if (name.length > 64) return ElMessage.warning('商品名称最多 64 个字')
        if (!category) return ElMessage.warning('请选择商品分类')
        if (category.length > 16) return ElMessage.warning('商品分类最多 16 个字')
        if (!categoryOptions.value.includes(category)) categoryOptions.value.push(category)
        const created = await http.post('/admin/products', {
          name, category, price: form.newPrice, stock: form.newStock,
          cover: form.newCover, detail: form.newDetail, status: 1,
        })
        productId = created.id
        createdNewProductId = productId
        form.productId = productId
      }
    } else if (!productId) {
      return ElMessage.warning('请选择关联商品')
    }

    const payload = {
      title, productId, flashPrice: form.flashPrice, totalStock: form.totalStock,
      startTime: form.startTime, endTime: form.endTime,
    }
    if (form.id) {
      await http.put(`/admin/activities/${form.id}`, payload)
      ElMessage.success('活动已更新')
    } else {
      await http.post('/admin/activities', payload)
      ElMessage.success(form.productMode === 'new' ? '商品已发布，抢购活动已创建' : '活动已创建')
    }
    createdNewProductId = null
    dialogOpen.value = false
    load()
  } finally {
    saving.value = false
  }
}

async function onWarmup(row) {
  const draft = row.status !== 1
  await ElMessageBox.confirm(
    draft
      ? `活动「${row.title}」尚未发布，确认预热库存（${row.remainStock} 份）并同步发布到用户端？`
      : `确认将活动「${row.title}」的库存（${row.remainStock} 份）与时间窗口预热至 Redis？`,
    draft ? '预热并发布' : '库存预热',
  )
  await http.post(`/admin/activities/${row.id}/warmup`)
  ElMessage.success(draft ? '活动已预热并发布到用户端' : '库存已成功预热到 Redis，可执行高并发 Lua 抢购')
  load()
}

async function openMonitor(row) {
  monData.value = await http.get(`/admin/activities/${row.id}/monitor`)
  monOpen.value = true
}

async function onStatus(row, status) {
  await http.post(`/admin/activities/${row.id}/status`, null, { params: { status } })
  ElMessage.success(status === 1 ? '活动已发布' : '活动已关闭')
  load()
}

onMounted(load)
</script>

<style scoped>
.new-prod-tip {
  margin: 0 0 14px 95px; padding: 8px 12px; border-radius: 8px; font-size: 12px; line-height: 1.6;
  background: #FFF8EE; border: 1px solid #f4d9b8; color: #8a5a20;
}
.kpi-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; margin-bottom: 16px; }
.kpi-mini {
  background: #fff; border: 1px solid var(--color-border-default); border-radius: var(--radius-md);
  padding: 16px 20px; box-shadow: var(--shadow-sm);
}
.kpi-mini .label { font-size: 13px; color: var(--color-text-secondary); margin-bottom: 6px; }
.kpi-mini .val { font-size: 26px; font-weight: 700; color: var(--color-text-primary); }
</style>
