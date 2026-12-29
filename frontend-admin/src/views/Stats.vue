<template>
  <div class="stats-page">
    <div class="page-card" style="margin-bottom: 16px">
      <div class="page-head">
        <div class="page-title">数据统计 · 近 {{ days }} 日业务趋势</div>
        <el-radio-group v-model="days" size="small" @change="loadTrend">
          <el-radio-button :value="7">近7天</el-radio-button>
          <el-radio-button :value="30">近30天</el-radio-button>
        </el-radio-group>
      </div>
      <div ref="trendRef" style="height: 300px"></div>
    </div>

    <div class="pie-grid">
      <div class="page-card">
        <div class="page-title" style="margin-bottom: 12px">宠物物种分布</div>
        <div ref="speciesRef" style="height: 260px"></div>
      </div>
      <div class="page-card">
        <div class="page-title" style="margin-bottom: 12px">宠物领养状态</div>
        <div ref="statusRef" style="height: 260px"></div>
      </div>
      <div class="page-card">
        <div class="page-title" style="margin-bottom: 12px">订单商品类别</div>
        <div ref="orderRef" style="height: 260px"></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, LegendComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import http from '@/api/http'

echarts.use([BarChart, LineChart, PieChart, GridComponent, LegendComponent, TooltipComponent, CanvasRenderer])

const days = ref(30)
const trendRef = ref(null)
const speciesRef = ref(null)
const statusRef = ref(null)
const orderRef = ref(null)
const charts = []

const colors = ['#4E7D5B', '#F59749', '#4A7FA8', '#DF534B', '#9FA39E']

function makePie(el, data) {
  if (!el) return
  const c = echarts.init(el)
  charts.push(c)
  c.setOption({
    color: colors,
    tooltip: { trigger: 'item' },
    legend: { bottom: 0 },
    series: [{ type: 'pie', radius: ['42%', '70%'], data: data && data.length ? data : [{ name: '暂无数据', value: 0 }] }],
  })
}

async function loadTrend() {
  const rows = await http.get('/admin/stats/trend', { params: { days: days.value } })
  await nextTick()
  let c = echarts.getInstanceByDom(trendRef.value)
  if (!c) {
    c = echarts.init(trendRef.value)
    charts.push(c)
  }
  c.setOption({
    tooltip: { trigger: 'axis' },
    legend: { right: 12, data: ['新增宠物', '新增申请', '成功领养', '新增订单'] },
    grid: { left: 40, right: 20, top: 36, bottom: 28 },
    xAxis: { type: 'category', data: rows.map((r) => r.date.slice(5)) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '新增宠物', type: 'bar', color: '#A6C0AD', data: rows.map((r) => r.newPets) },
      { name: '新增申请', type: 'line', smooth: 0.25, color: '#F59749', data: rows.map((r) => r.newApplications) },
      { name: '成功领养', type: 'line', smooth: 0.25, color: '#4E7D5B', data: rows.map((r) => r.adopted) },
      { name: '新增订单', type: 'line', smooth: 0.25, color: '#4A7FA8', data: rows.map((r) => r.newOrders) },
    ],
  })
}

const onResize = () => charts.forEach((c) => c.resize())

onMounted(async () => {
  try {
    await loadTrend()
    const cat = await http.get('/admin/stats/category')
    await nextTick()
    makePie(speciesRef.value, cat.petSpecies)
    makePie(statusRef.value, cat.petStatus)
    makePie(orderRef.value, cat.orderCategory)
  } catch { /* error shown by interceptor */ }
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  charts.forEach((c) => c.dispose())
})
</script>

<style scoped>
.pie-grid { display: grid; grid-template-columns: repeat(3, 1fr); gap: 16px; }
@media (max-width: 1100px) { .pie-grid { grid-template-columns: 1fr; } }
</style>
