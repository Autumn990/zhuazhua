<template>
  <div class="page-card">
    <div class="page-head">
      <div class="page-title">订单管理</div>
      <el-radio-group v-model="query.status" size="small" @change="load(1)">
        <el-radio-button value="all">全部</el-radio-button>
        <el-radio-button :value="5">待支付</el-radio-button>
        <el-radio-button :value="1">待发货</el-radio-button>
        <el-radio-button :value="2">已发货</el-radio-button>
        <el-radio-button :value="3">已完成</el-radio-button>
        <el-radio-button :value="6">已取消</el-radio-button>
      </el-radio-group>
    </div>

    <div class="filter-bar">
      <el-input v-model="query.keyword" placeholder="搜索订单号/收货人/手机号" clearable style="width: 240px" @keyup.enter="load(1)" />
      <el-button type="primary" @click="load(1)">查询</el-button>
    </div>

    <el-table :data="list" v-loading="loading" empty-text="暂无公益订单">
      <el-table-column prop="orderNo" label="订单号" width="200" />
      <el-table-column prop="productName" label="公益商品" min-width="150" />
      <el-table-column prop="buyerNickname" label="下单用户" width="120" />
      <el-table-column label="收货信息" min-width="220">
        <template #default="{ row }">
          <span>{{ row.order?.receiver || '-' }} {{ revealedPhones[row.order?.id] || row.order?.receiverPhone || '' }}</span>
          <el-button
            v-if="row.order?.id && !revealedPhones[row.order.id] && (row.statusName === 'PENDING_SHIP' || row.statusName === 'SHIPPED')"
            link type="primary" size="small" style="margin-left:6px" @click="revealContact(row.order.id)"
          >查看</el-button>
          <div style="font-size:12px;color:var(--color-text-muted)">{{ row.order?.address || '' }}</div>
        </template>
      </el-table-column>
      <el-table-column label="物流" width="160">
        <template #default="{ row }">
          <span v-if="row.order?.logisticsNo">{{ row.order.logisticsCompany }} {{ row.order.logisticsNo }}</span>
          <span v-else style="color:var(--color-text-muted)">未发货</span>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="stMap[row.statusName]?.type || 'info'">{{ stMap[row.statusName]?.label || row.statusName }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" fixed="right">
        <template #default="{ row }">
          <el-button v-if="row.statusName === 'PENDING_SHIP'" size="small" class="btn-orange" @click="openShip(row)">发货</el-button>
          <span v-else style="color:var(--color-text-muted);font-size:12px">-</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination v-model:current-page="query.page" :page-size="query.size" :total="total" layout="total, prev, pager, next" @current-change="load" />
    </div>

    <el-dialog v-model="shipOpen" title="公益物资发货" width="420px">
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

const stMap = {
  CREATING: { label: '异步生成中', type: 'warning' },
  WAIT_PAY: { label: '待支付', type: 'warning' },
  PENDING_SHIP: { label: '待发货', type: 'warning' },
  SHIPPED: { label: '已发货', type: 'primary' },
  DONE: { label: '已完成', type: 'success' },
  CANCELLED: { label: '已取消', type: 'info' },
  FAILED: { label: '创建失败', type: 'danger' },
}

async function revealContact(id) {
  const res = await http.get(`/admin/orders/${id}/contact`)
  revealedPhones[id] = res.receiverPhone || ''
}

async function load(p = query.page) {
  query.page = p
  loading.value = true
  try {
    const res = await http.get('/admin/orders', { params: { ...query, status: query.status === 'all' ? undefined : query.status } })
    list.value = res.list || []
    total.value = res.total || 0
  } finally {
    loading.value = false
  }
}

function openShip(row) {
  currentId.value = row.order.id
  shipForm.logisticsNo = ''
  shipOpen.value = true
}

async function onShip() {
  if (shipping.value) return
  if (!shipForm.logisticsNo.trim()) return ElMessage.warning('请填写物流单号')
  shipping.value = true
  try {
    await http.post(`/admin/orders/${currentId.value}/ship`, shipForm)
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
</style>
