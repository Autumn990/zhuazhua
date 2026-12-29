<template>
  <div class="dashboard">
    <div class="kpi-grid">
      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-icon green"><el-icon><Guide /></el-icon></span>
          <span class="kpi-label">在站待领养宠物</span>
        </div>
        <div class="kpi-val"><span class="num">{{ kpi.waitingPets }}</span> <small>只</small></div>
        <div class="kpi-sub">档案总数 {{ kpi.totalPets }} 只 · 已领养 {{ kpi.adoptedPets }} 只</div>
      </div>

      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-icon orange"><el-icon><DocumentChecked /></el-icon></span>
          <span class="kpi-label">待审核领养申请</span>
        </div>
        <div class="kpi-val"><span class="num">{{ kpi.pendingApplications }}</span> <small>份</small></div>
        <div class="kpi-sub">请及时审核并联动宠物状态</div>
      </div>

      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-icon green"><el-icon><Goods /></el-icon></span>
          <span class="kpi-label">今日公益订单</span>
        </div>
        <div class="kpi-val"><span class="num">{{ kpi.todayOrders }}</span> <small>笔</small></div>
        <div class="kpi-sub">待发货 {{ kpi.toShipOrders }} 笔</div>
      </div>

      <div class="kpi-card">
        <div class="kpi-top">
          <span class="kpi-icon orange"><el-icon><Lightning /></el-icon></span>
          <span class="kpi-label">进行中抢购活动</span>
        </div>
        <div class="kpi-val"><span class="num">{{ kpi.ongoingActivities }}</span> <small>场</small></div>
        <div class="kpi-sub">待处理举报 {{ kpi.pendingReports }} 条</div>
      </div>
    </div>

    <div class="mid-grid">
      <div class="page-card chart-card">
        <div class="page-head">
          <div class="page-title">近30日领养与订单趋势</div>
          <el-radio-group v-model="days" size="small" @change="loadTrend">
            <el-radio-button :value="7">近7天</el-radio-button>
            <el-radio-button :value="30">近30天</el-radio-button>
          </el-radio-group>
        </div>
        <div ref="chartRef" class="chart-box"></div>
      </div>

      <div class="page-card quick-card">
        <div class="page-title" style="margin-bottom: 14px">快捷操作</div>
        <div class="quick-grid">
          <div class="quick-item" @click="$router.push('/pets/new')">
            <span class="q-icon green"><el-icon><Plus /></el-icon></span>
            <div>
              <div class="q-title">新增宠物</div>
              <div class="q-desc">发布新救助动物档案</div>
            </div>
          </div>
          <div class="quick-item" @click="$router.push('/adoptions')">
            <span class="q-icon orange"><el-icon><Checked /></el-icon></span>
            <div>
              <div class="q-title">审核申请</div>
              <div class="q-desc">处理待审核领养单</div>
            </div>
          </div>
          <div class="quick-item" @click="$router.push('/activities')">
            <span class="q-icon orange"><el-icon><Lightning /></el-icon></span>
            <div>
              <div class="q-title">创建抢购</div>
              <div class="q-desc">活动发布与库存预热</div>
            </div>
          </div>
          <div class="quick-item" @click="$router.push('/orders')">
            <span class="q-icon green"><el-icon><Van /></el-icon></span>
            <div>
              <div class="q-title">订单发货</div>
              <div class="q-desc">录入公益物资物流</div>
            </div>
          </div>
        </div>
        <div class="todo-bar" @click="$router.push('/adoptions')">
          <el-icon color="#F59749"><BellFilled /></el-icon>
          <span>待办提醒：{{ kpi.pendingApplications }} 项待审批申请，{{ kpi.toShipOrders }} 项待发货订单</span>
          <el-icon><ArrowRight /></el-icon>
        </div>
      </div>
    </div>

    <div class="page-card">
      <div class="page-head">
        <div class="page-title">待处理领养申请</div>
        <el-button link type="primary" @click="$router.push('/adoptions')">查看全部 →</el-button>
      </div>
      <el-table :data="pendingApps" empty-text="暂无待审核申请">
        <el-table-column label="申请单号" width="210">
          <template #default="{ row }">{{ row.application?.appNo }}</template>
        </el-table-column>
        <el-table-column label="申请人">
          <template #default="{ row }">{{ row.application?.realName }}（{{ row.application?.phone }}）</template>
        </el-table-column>
        <el-table-column prop="petName" label="申请宠物" width="140" />
        <el-table-column label="申请时间" width="180">
          <template #default="{ row }">{{ fmtTime(row.application?.createTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default><el-tag type="warning" effect="light">待审核</el-tag></template>
        </el-table-column>
        <el-table-column label="操作" width="130">
          <template #default="{ row }">
            <el-button size="small" class="btn-orange" @click="$router.push(`/adoptions/${row.application.id}`)">
              去审核
            </el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts/core'
import { LineChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import http from '@/api/http'

echarts.use([LineChart, GridComponent, LegendComponent, TooltipComponent, CanvasRenderer])

const kpi = reactive({
  totalPets: 0, waitingPets: 0, adoptedPets: 0, pendingApplications: 0,
  todayOrders: 0, toShipOrders: 0, ongoingActivities: 0, pendingReports: 0,
})
const days = ref(30)
const pendingApps = ref([])
const chartRef = ref(null)
let chart = null

const fmtTime = (v) => (v ? String(v).replace('T', ' ').slice(0, 16) : '-')

async function loadTrend() {
  const rows = await http.get('/admin/stats/trend', { params: { days: days.value } })
  await nextTick()
  if (!chartRef.value) return
  if (!chart) chart = echarts.init(chartRef.value)
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { right: 12, top: 0, data: ['新增申请', '成功领养', '新增订单'] },
    grid: { left: 40, right: 20, top: 36, bottom: 28 },
    xAxis: { type: 'category', data: rows.map((r) => r.date.slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '新增申请', type: 'line', smooth: 0.25, color: '#F59749', areaStyle: { color: 'rgba(245,151,73,0.12)' }, data: rows.map((r) => r.newApplications) },
      { name: '成功领养', type: 'line', smooth: 0.25, color: '#4E7D5B', areaStyle: { color: 'rgba(78,125,91,0.12)' }, data: rows.map((r) => r.adopted) },
      { name: '新增订单', type: 'line', smooth: 0.25, color: '#4A7FA8', data: rows.map((r) => r.newOrders) },
    ],
  })
}

function onResize() {
  chart?.resize()
}

onMounted(async () => {
  try {
    const [d, apps] = await Promise.all([
      http.get('/admin/dashboard'),
      http.get('/admin/adoptions', { params: { status: 0, page: 1, size: 5 } }),
    ])
    Object.assign(kpi, d)
    pendingApps.value = apps.list || []
    await loadTrend()
  } catch { /* error shown by interceptor */ }
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  chart?.dispose()
})
</script>

<style scoped>
.kpi-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 16px;
  margin-bottom: 16px;
}
.kpi-card {
  background: #fff;
  border: 1px solid var(--color-border-default);
  border-radius: var(--radius-md);
  padding: 18px 20px;
  box-shadow: var(--shadow-sm);
}
.kpi-top {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}
.kpi-icon {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
}
.kpi-icon.green, .q-icon.green {
  background: var(--color-brand-green-soft);
  color: var(--color-brand-green);
}
.kpi-icon.orange, .q-icon.orange {
  background: var(--color-primary-soft);
  color: var(--color-primary);
}
.kpi-label {
  color: var(--color-text-secondary);
  font-size: 13px;
}
.kpi-val {
  font-size: 28px;
  font-weight: 700;
  color: var(--color-text-primary);
  margin-bottom: 6px;
}
.kpi-val small {
  font-size: 13px;
  font-weight: 400;
  color: var(--color-text-secondary);
}
.kpi-sub {
  font-size: 12px;
  color: var(--color-text-muted);
}
.mid-grid {
  display: grid;
  grid-template-columns: 2fr 1fr;
  gap: 16px;
  margin-bottom: 16px;
}
.chart-box {
  height: 260px;
  width: 100%;
}
.quick-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-bottom: 14px;
}
.quick-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 12px;
  border-radius: var(--radius-sm);
  border: 1px solid var(--color-border-default);
  background: var(--color-bg-subtle);
  cursor: pointer;
  transition: all var(--transition-fast);
}
.quick-item:hover {
  border-color: var(--color-brand-green);
  background: var(--color-brand-green-soft);
}
.q-icon {
  width: 34px;
  height: 34px;
  border-radius: 10px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.q-title {
  font-weight: 600;
  font-size: 13px;
}
.q-desc {
  font-size: 11px;
  color: var(--color-text-muted);
}
.todo-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 12px;
  border-radius: var(--radius-sm);
  background: var(--color-primary-soft);
  color: var(--color-text-primary);
  font-size: 12px;
  cursor: pointer;
}
.todo-bar span {
  flex: 1;
}
@media (max-width: 1100px) {
  .kpi-grid { grid-template-columns: repeat(2, 1fr); }
  .mid-grid { grid-template-columns: 1fr; }
}
</style>
