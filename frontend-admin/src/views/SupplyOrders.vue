<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">宠物用品订单</div>
      <el-radio-group v-model="query.status" size="small" @change="load(1)">
        <el-radio-button value="all">全部</el-radio-button>
        <el-radio-button :value="0">待支付</el-radio-button>
        <el-radio-button :value="1">待发货</el-radio-button>
        <el-radio-button :value="2">已发货</el-radio-button>
        <el-radio-button :value="3">已完成</el-radio-button>
        <el-radio-button :value="4">已取消</el-radio-button>
      </el-radio-group>
    </div>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索订单号/收货人/手机号" clearable style="width: 260px" @keyup.enter="load(1)" />
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无用品订单">
      <el-table-column prop="orderNo" label="订单号" width="200" />
      <el-table-column label="用品" min-width="170">
        <template #default="{ row }">
          <div style="display:flex;align-items:center;gap:8px">
            <img :src="row.cover || '/static/prod/food.jpg'" class="o-thumb" alt="" />
            <div>
              <div>{{ row.productName || '-' }}</div>
              <div style="font-size:12px;color:var(--color-text-muted)">¥{{ Number(row.unitPrice || 0).toFixed(2) }} × {{ row.quantity }}</div>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column prop="buyerNickname" label="下单用户" width="110" />
      <el-table-column label="实付金额" width="110">
        <template #default="{ row }"><span class="num" style="font-weight:700;color:var(--color-primary)">¥{{ Number(row.amount || 0).toFixed(2) }}</span></template>
      </el-table-column>
      <el-table-column label="收货信息" min-width="220">
        <template #default="{ row }">
          <span>{{ row.receiver || '-' }} {{ revealedPhones[row.id] || row.receiverPhone || '' }}</span>
          <el-button
            v-if="!revealedPhones[row.id] && (row.status === 1 || row.status === 2)"
            link type="primary" size="small" style="margin-left:6px" @click="revealContact(row.id)"
          >查看</el-button>
          <div style="font-size:12px;color:var(--color-text-muted)">{{ row.address || '' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="物流" width="170">
        <template #default="{ row }">
          <span v-if="row.logisticsNo">{{ row.logisticsCompany }} {{ row.logisticsNo }}</span>
          <span v-else style="color:var(--color-text-muted)">未发货</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="row.status === 0 || row.status === 1 ? 'warning' : row.status === 2 ? 'primary' : row.status === 4 ? 'info' : 'success'">{{ row.statusName }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="下单时间" width="150">
        <template #default="{ row }">{{ fmt(row.createTime) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="110" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.status === 1" size="small" class="btn-orange" @click="openShip(row)">发货</el-button>
          <span v-else style="color:var(--color-text-muted);font-size:12px">-</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
    </div>

    <el-dialog v-model="shipOpen" title="宠物用品发货" width="420px">
      <el-form :model="shipForm" label-width="85px">
        <el-form-item label="物流公司">
          <el-select v-model="shipForm.company" style="width: 100%">
            <el-option label="顺丰速运" value="顺丰速运" />
            <el-option label="中通快递" value="中通快递" />
            <el-option label="圆通速递" value="圆通速递" />
            <el-option label="京东物流" value="京东物流" />
          </el-select>
        </el-form-item>
        <el-form-item label="物流单号" required>
          <el-input v-model="shipForm.logisticsNo" placeholder="请输入快递单号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="shipOpen = false">取消</el-button>
        <el-button class="btn-orange" :loading="shipping" @click="onShip">确认发货</el-button>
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
const query = reactive({ status: 'all', keyword: '', page: 1, size: 10 })
const shipOpen = ref(false)
const shipping = ref(false)
const currentId = ref(null)
const shipForm = reactive({ company: '顺丰速运', logisticsNo: '' })
const revealedPhones = reactive({})
const fmt = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function revealContact(id) {
  const res = await http.get(`/admin/supply-orders/${id}/contact`)
  revealedPhones[id] = res.receiverPhone || ''
}

async function load(p = query.page) {
  query.page = p
  loading.value = true
  try {
    const res = await http.get('/admin/supply-orders', {
      params: {
        status: query.status === 'all' ? undefined : query.status,
        keyword: query.keyword.trim() || undefined,
        page: query.page,
        size: query.size,
      },
    })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function openShip(row) {
  currentId.value = row.id
  shipForm.logisticsNo = ''
  shipOpen.value = true
}

async function onShip() {
  if (shipping.value) return
  if (!shipForm.logisticsNo.trim()) return ElMessage.warning('请填写物流单号')
  shipping.value = true
  try {
    await http.post(`/admin/supply-orders/${currentId.value}/ship`, {
      company: shipForm.company,
      logisticsNo: shipForm.logisticsNo.trim(),
    })
    ElMessage.success('发货成功，已向用户发送消息通知')
    shipOpen.value = false
    window.dispatchEvent(new Event('admin-pending-changed'))
    load()
  } finally {
    shipping.value = false
  }
}

onMounted(() => load(1))
</script>

<style scoped>
.filter-bar { display: flex; gap: 10px; margin-bottom: 16px; }
.pager { display: flex; justify-content: flex-end; margin-top: 16px; }
.o-thumb { width: 36px; height: 36px; border-radius: 8px; object-fit: cover; flex-shrink: 0; }
</style>
