<template>
  <div class="dashboard">
    <!-- 指标卡 -->
    <el-row :gutter="16">
      <el-col v-for="c in cards" :key="c.label" :span="6">
        <el-card shadow="hover" class="metric">
          <div class="label">{{ c.label }}</div>
          <div class="value tds-figure" :class="{ accent: c.accent }">{{ c.value }}</div>
          <div class="sub">{{ c.sub }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="chart-row">
      <!-- 近30日趋势 -->
      <el-col :span="isChannel ? 24 : 16">
        <el-card shadow="hover">
          <template #header>
            <span>近 30 日销售趋势</span>
          </template>
          <div ref="trendRef" v-loading="loading" class="chart chart-trend" />
        </el-card>
      </el-col>

      <!-- 渠道占比(仅运营/管理员) -->
      <el-col v-if="!isChannel" :span="8">
        <el-card shadow="hover">
          <template #header>
            <span>近 30 日渠道销售占比</span>
          </template>
          <div ref="shareRef" v-loading="loading" class="chart chart-pie" />
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="chart-row">
      <!-- 待办事项 -->
      <el-col :span="isChannel ? 24 : 12">
        <el-card shadow="hover">
          <template #header>
            <span>待办事项</span>
          </template>
          <el-empty v-if="todoList.length === 0" description="暂无待办" :image-size="70" />
          <div v-else class="todo">
            <div v-for="t in todoList" :key="t.label" class="todo-item" @click="goto(t.path)">
              <div class="todo-left">
                <el-badge :value="t.count" :hidden="!t.count" :max="9999">
                  <el-icon :size="22" :color="t.color"><component :is="t.icon" /></el-icon>
                </el-badge>
                <span class="todo-label">{{ t.label }}</span>
              </div>
              <el-icon><ArrowRight /></el-icon>
            </div>
          </div>
        </el-card>
      </el-col>

      <!-- 票码状态概览 -->
      <el-col v-if="!isChannel" :span="12">
        <el-card shadow="hover">
          <template #header>
            <span>票码核销概览</span>
          </template>
          <div class="verify-stat">
            <div v-for="v in verifyStats" :key="v.label" class="v-item">
              <div class="v-value tds-figure" :style="{ color: v.color }">{{ v.value }}</div>
              <div class="v-label">{{ v.label }}</div>
            </div>
          </div>
          <el-progress :percentage="verifyPct" :stroke-width="14" text-inside class="v-bar" />
          <div class="v-tip">核销率 = 已核销 / (已核销 + 未使用)，作废票码不计入分母</div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts/core'
import { LineChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { dashboard } from '@/api/report'
import { useAuthStore } from '@/store/auth'

echarts.use([LineChart, PieChart, GridComponent, TooltipComponent, LegendComponent, CanvasRenderer])

const auth = useAuthStore()
const router = useRouter()
const isChannel = computed(() => auth.roles.includes('CHANNEL'))

const loading = ref(false)
const trendRef = ref(null)
const shareRef = ref(null)
let trendChart = null
let shareChart = null

const data = ref({})
const todoData = ref({})

const money = (v) => '¥' + Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
const num = (v) => Number(v || 0).toLocaleString('zh-CN')
const pct = (v) => (Number(v || 0) * 100).toFixed(2) + '%'

const cards = computed(() => [
  // 仅「今日销售额」用品牌蓝强调，其余走文本色：单一强调色，避免四色噪音
  { label: '今日销售额', value: money(data.value.todaySales), sub: `${num(data.value.todayOrders)} 单`, accent: true },
  { label: '本月销售额', value: money(data.value.monthSales), sub: `${num(data.value.monthOrders)} 单` },
  { label: '本月退款额', value: money(data.value.monthRefund), sub: '已退款订单' },
  { label: '核销率', value: pct(data.value.verifyRate), sub: `已核销 ${num(data.value.verifiedQty)} 张` }
])

const verifyStats = computed(() => [
  { label: '已核销', value: num(data.value.verifiedQty), color: '#2f855a' },
  { label: '待核销', value: num(data.value.unusedQty), color: '#1e4fa8' },
  { label: '已作废', value: num(data.value.voidedQty), color: '#8b97a8' }
])
const verifyPct = computed(() => Math.round(Number(data.value.verifyRate || 0) * 10000) / 100)

const todoList = computed(() => {
  const t = todoData.value || {}
  const all = [
    { key: 'pendingAuditChannel', label: '待审核渠道', path: '/channel', icon: 'OfficeBuilding', color: '#e6a23c' },
    { key: 'pendingRefund', label: '待审核退款', path: '/order', icon: 'RefreshLeft', color: '#f56c6c' },
    { key: 'pendingSettleConfirm', label: '待确认结算单', path: '/settle', icon: 'Money', color: '#409eff' }
  ]
  // 渠道只看与自己相关的待办
  return all
    .filter((x) => !isChannel.value || x.key !== 'pendingAuditChannel')
    .map((x) => ({ ...x, count: Number(t[x.key] || 0) }))
})

const goto = (path) => router.push(path)

const renderTrend = () => {
  if (!trendRef.value) return
  trendChart = trendChart || echarts.init(trendRef.value)
  const list = data.value.trend30 || []
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['销售额', '订单数'], bottom: 0 },
    grid: { left: 60, right: 40, top: 24, bottom: 46 },
    xAxis: { type: 'category', data: list.map((i) => i.period), boundaryGap: false },
    yAxis: [
      { type: 'value', name: '销售额(元)', axisLabel: { formatter: (v) => (v >= 10000 ? v / 10000 + '万' : v) } },
      { type: 'value', name: '订单数', splitLine: { show: false } }
    ],
    series: [
      {
        name: '销售额', type: 'line', smooth: true, data: list.map((i) => i.amount),
        itemStyle: { color: '#1e4fa8' }, areaStyle: { color: 'rgba(30,79,168,0.12)' }
      },
      { name: '订单数', type: 'line', smooth: true, yAxisIndex: 1, data: list.map((i) => i.orders), itemStyle: { color: '#3d7bd9' } }
    ]
  })
}

const renderShare = () => {
  if (!shareRef.value || isChannel.value) return
  shareChart = shareChart || echarts.init(shareRef.value)
  const list = data.value.channelShare || []
  shareChart.setOption({
    // 蓝色单色系阶梯 + 单一强调色，替代 echarts 默认多色盘
    color: ['#1e4fa8', '#3d7bd9', '#6284c2', '#8fa7d4', '#bccae5', '#ffc107', '#2f855a'],
    tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
    legend: { type: 'scroll', orient: 'vertical', right: 8, top: 12, bottom: 12, width: 120 },
    series: [
      {
        type: 'pie', radius: ['42%', '68%'], center: ['36%', '52%'], avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fff', borderWidth: 2 },
        label: { show: false },
        data: list.map((i) => ({ name: i.channelName, value: Number(i.amount || 0) }))
      }
    ]
  })
}

const resize = () => {
  trendChart && trendChart.resize()
  shareChart && shareChart.resize()
}

const load = async () => {
  loading.value = true
  try {
    // 拦截器已解包 Result -> 这里拿到的就是 data 载荷本身
    const res = await dashboard()
    data.value = res || {}
    todoData.value = data.value.todo || {}
    await nextTick()
    renderTrend()
    renderShare()
  } catch (e) {
    ElMessage.error(e?.message || e?.msg || '看板数据加载失败')
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  load()
  window.addEventListener('resize', resize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  trendChart && trendChart.dispose()
  shareChart && shareChart.dispose()
})
</script>

<style scoped>
.dashboard {
  padding: 8px;
}
.metric {
  margin-bottom: 16px;
}
.label {
  color: var(--tds-ink-3);
  font-size: 13px;
  letter-spacing: 0.01em;
}
.value {
  font-size: 28px;
  font-weight: 600;
  margin-top: 8px;
  color: var(--tds-ink);
  letter-spacing: -0.015em;
}
.value.accent {
  color: var(--tds-blue);
}
.sub {
  color: var(--tds-ink-3);
  font-size: 12px;
  margin-top: 6px;
}
.chart-row {
  margin-top: 0;
}
.chart {
  width: 100%;
}
.chart-trend {
  height: 320px;
}
.chart-pie {
  height: 320px;
}
.todo-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 14px 8px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
  transition: background-color 0.2s ease, transform 0.2s ease;
}
.todo-item:last-child {
  border-bottom: none;
}
.todo-item:hover {
  background: var(--tds-tint-2);
  transform: translateX(2px);
}
.todo-left {
  display: flex;
  align-items: center;
  gap: 14px;
}
.todo-label {
  font-size: 14px;
  color: var(--tds-ink);
}
.verify-stat {
  display: flex;
  justify-content: space-around;
  padding: 12px 0 20px;
}
.v-item {
  text-align: center;
}
.v-value {
  font-size: 24px;
  font-weight: 600;
  letter-spacing: -0.015em;
}
.v-label {
  color: var(--tds-ink-3);
  font-size: 13px;
  margin-top: 4px;
}
.v-bar {
  margin-top: 6px;
}
.v-tip {
  color: var(--tds-ink-3);
  font-size: 12px;
  margin-top: 12px;
  line-height: 1.6;
}
</style>
