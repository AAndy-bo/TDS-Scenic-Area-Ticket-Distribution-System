<template>
  <div class="report-manage">
    <el-card>
      <div class="toolbar">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          :shortcuts="shortcuts"
          style="width: 250px"
        />
        <el-select v-model="query.granularity" placeholder="粒度" style="width: 100px">
          <el-option label="按日" value="day" />
          <el-option label="按周" value="week" />
          <el-option label="按月" value="month" />
        </el-select>
        <el-select v-model="query.channelId" placeholder="渠道商" clearable filterable style="width: 190px">
          <el-option v-for="c in channels" :key="c.id" :label="c.channelName" :value="c.id" />
        </el-select>
        <el-select v-model="query.productId" placeholder="产品" clearable filterable style="width: 190px">
          <el-option v-for="p in products" :key="p.id" :label="p.productName" :value="p.id" />
        </el-select>
        <el-button type="primary" @click="loadAll">查询</el-button>
        <el-button @click="resetQuery">重置</el-button>
        <el-button type="success" :loading="exporting" @click="doExport">导出 CSV</el-button>
      </div>

      <el-alert
        v-if="summaryText"
        type="info"
        :closable="false"
        :title="summaryText"
        class="summary"
      />

      <el-tabs v-model="activeTab">
        <!-- 销售趋势 -->
        <el-tab-pane label="销售趋势" name="trend">
          <div ref="trendRef" v-loading="loading.trend" class="chart" />
        </el-tab-pane>

        <!-- 产品排行 -->
        <el-tab-pane label="产品排行" name="rank">
          <div class="inline-bar">
            <span>显示 TOP</span>
            <el-input-number v-model="topN" :min="3" :max="30" size="small" @change="loadRank" />
          </div>
          <div ref="rankRef" v-loading="loading.rank" class="chart" />
        </el-tab-pane>

        <!-- 渠道占比 -->
        <el-tab-pane label="渠道占比" name="share">
          <div ref="shareRef" v-loading="loading.share" class="chart chart-square" />
          <el-table :data="shareList" border stripe class="mini-table">
            <el-table-column prop="channelName" label="渠道商" min-width="180" />
            <el-table-column label="销售额" width="140">
              <template #default="{ row }">¥{{ money(row.amount) }}</template>
            </el-table-column>
            <el-table-column prop="orders" label="订单数" width="100" />
            <el-table-column label="占比" min-width="220">
              <template #default="{ row }">
                <el-progress :percentage="Math.round(Number(row.ratio || 0) * 10000) / 100" :stroke-width="12" />
              </template>
            </el-table-column>
          </el-table>
        </el-tab-pane>

        <!-- 核销率 -->
        <el-tab-pane label="核销率" name="verify">
          <div ref="verifyRef" v-loading="loading.verify" class="chart" />
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import * as echarts from 'echarts/core'
import { LineChart, BarChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent, DataZoomComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { salesTrend, productRank, channelShare, verifyRate, exportSalesCsv } from '@/api/report'
import { pageChannel } from '@/api/channel'
import { listProduct } from '@/api/product'

echarts.use([
  LineChart, BarChart, PieChart,
  GridComponent, TooltipComponent, LegendComponent, DataZoomComponent,
  CanvasRenderer
])

const activeTab = ref('trend')
const topN = ref(10)
const exporting = ref(false)
const dateRange = ref([])
const channels = ref([])
const products = ref([])
const shareList = ref([])
const trendList = ref([])

const query = reactive({ granularity: 'day', channelId: null, productId: null })
const loading = reactive({ trend: false, rank: false, share: false, verify: false })

const trendRef = ref(null)
const rankRef = ref(null)
const shareRef = ref(null)
const verifyRef = ref(null)
const charts = { trend: null, rank: null, share: null, verify: null }

const money = (v) => Number(v || 0).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })

const shortcuts = [
  { text: '近 7 天', value: () => rangeDays(6) },
  { text: '近 30 天', value: () => rangeDays(29) },
  { text: '近 90 天', value: () => rangeDays(89) },
  { text: '本月', value: () => { const n = new Date(); return [new Date(n.getFullYear(), n.getMonth(), 1), n] } }
]
function rangeDays(n) {
  const end = new Date()
  const start = new Date()
  start.setDate(start.getDate() - n)
  return [start, end]
}

const params = computed(() => ({
  startDate: dateRange.value?.[0] || '',
  endDate: dateRange.value?.[1] || '',
  granularity: query.granularity,
  channelId: query.channelId || '',
  productId: query.productId || ''
}))

const summaryText = computed(() => {
  if (!trendList.value.length) return ''
  const amt = trendList.value.reduce((s, i) => s + Number(i.amount || 0), 0)
  const orders = trendList.value.reduce((s, i) => s + Number(i.orders || 0), 0)
  const qty = trendList.value.reduce((s, i) => s + Number(i.qty || 0), 0)
  const rg = dateRange.value?.length === 2
    ? `${dateRange.value[0]} ~ ${dateRange.value[1]}` : '近 30 天'
  return `${rg}：销售额 ¥${money(amt)} ｜ 订单 ${orders.toLocaleString('zh-CN')} 单 ｜ 票数 ${qty.toLocaleString('zh-CN')} 张`
})

const getChart = (key, dom) => {
  if (!dom) return null
  if (!charts[key]) charts[key] = echarts.init(dom)
  return charts[key]
}

const loadTrend = async () => {
  loading.trend = true
  try {
    const res = await salesTrend(params.value)
    trendList.value = res || []
    await nextTick()
    const c = getChart('trend', trendRef.value)
    if (!c) return
    c.setOption({
      tooltip: { trigger: 'axis' },
      legend: { data: ['销售额', '票数', '订单数'], bottom: 0 },
      grid: { left: 70, right: 50, top: 24, bottom: 70 },
      dataZoom: [{ type: 'slider', height: 18, bottom: 26 }],
      xAxis: { type: 'category', data: trendList.value.map((i) => i.period), boundaryGap: false },
      yAxis: [
        { type: 'value', name: '销售额(元)', axisLabel: { formatter: (v) => (v >= 10000 ? v / 10000 + '万' : v) } },
        { type: 'value', name: '数量', splitLine: { show: false } }
      ],
      series: [
        {
          name: '销售额', type: 'line', smooth: true, data: trendList.value.map((i) => i.amount),
          itemStyle: { color: '#409eff' }, areaStyle: { color: 'rgba(64,158,255,0.15)' }
        },
        { name: '票数', type: 'line', smooth: true, yAxisIndex: 1, data: trendList.value.map((i) => i.qty), itemStyle: { color: '#67c23a' } },
        { name: '订单数', type: 'line', smooth: true, yAxisIndex: 1, data: trendList.value.map((i) => i.orders), itemStyle: { color: '#e6a23c' } }
      ]
    }, true)
  } catch (e) {
    ElMessage.error(e?.msg || '趋势数据加载失败')
  } finally {
    loading.trend = false
  }
}

const loadRank = async () => {
  loading.rank = true
  try {
    const res = await productRank({ ...params.value, top: topN.value })
    const list = res || []
    await nextTick()
    const c = getChart('rank', rankRef.value)
    if (!c) return
    c.setOption({
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 70, right: 50, top: 24, bottom: 90 },
      xAxis: {
        type: 'category', data: list.map((i) => i.productName),
        axisLabel: { interval: 0, rotate: 30, width: 90, overflow: 'truncate' }
      },
      yAxis: [
        { type: 'value', name: '销售额(元)', axisLabel: { formatter: (v) => (v >= 10000 ? v / 10000 + '万' : v) } },
        { type: 'value', name: '销量(张)', splitLine: { show: false } }
      ],
      series: [
        { name: '销售额', type: 'bar', barMaxWidth: 34, data: list.map((i) => i.amount), itemStyle: { color: '#409eff', borderRadius: [4, 4, 0, 0] } },
        { name: '销量', type: 'bar', barMaxWidth: 34, yAxisIndex: 1, data: list.map((i) => i.qty), itemStyle: { color: '#67c23a', borderRadius: [4, 4, 0, 0] } }
      ],
      legend: { data: ['销售额', '销量'], bottom: 0 }
    }, true)
  } catch (e) {
    ElMessage.error(e?.msg || '排行数据加载失败')
  } finally {
    loading.rank = false
  }
}

const loadShare = async () => {
  loading.share = true
  try {
    const res = await channelShare(params.value)
    shareList.value = res || []
    await nextTick()
    const c = getChart('share', shareRef.value)
    if (!c) return
    c.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
      legend: { type: 'scroll', orient: 'vertical', right: 10, top: 16, bottom: 16, width: 130 },
      series: [
        {
          type: 'pie', radius: ['40%', '66%'], center: ['34%', '52%'],
          itemStyle: { borderColor: '#fff', borderWidth: 2 },
          label: { formatter: '{d}%', color: '#606266' },
          data: shareList.value.map((i) => ({ name: i.channelName, value: Number(i.amount || 0) }))
        }
      ]
    }, true)
  } catch (e) {
    ElMessage.error(e?.msg || '渠道占比加载失败')
  } finally {
    loading.share = false
  }
}

const loadVerify = async () => {
  loading.verify = true
  try {
    const res = await verifyRate(params.value)
    const list = res || []
    await nextTick()
    const c = getChart('verify', verifyRef.value)
    if (!c) return
    c.setOption({
      tooltip: {
        trigger: 'axis',
        formatter: (ps) => {
          const p = ps[0]
          const d = list[p.dataIndex]
          return `${d.period}<br/>核销率 ${(Number(d.rate || 0) * 100).toFixed(2)}%<br/>已核销 ${d.verified} 张<br/>待核销 ${d.unused} 张<br/>作废 ${d.voided} 张`
        }
      },
      legend: { data: ['核销率', '已核销', '待核销'], bottom: 0 },
      grid: { left: 60, right: 50, top: 24, bottom: 70 },
      dataZoom: [{ type: 'slider', height: 18, bottom: 26 }],
      xAxis: { type: 'category', data: list.map((i) => i.period), boundaryGap: false },
      yAxis: [
        { type: 'value', name: '核销率', max: 1, axisLabel: { formatter: (v) => (v * 100).toFixed(0) + '%' } },
        { type: 'value', name: '票数', splitLine: { show: false } }
      ],
      series: [
        { name: '核销率', type: 'line', smooth: true, data: list.map((i) => i.rate), itemStyle: { color: '#f56c6c' } },
        { name: '已核销', type: 'line', smooth: true, yAxisIndex: 1, data: list.map((i) => i.verified), itemStyle: { color: '#67c23a' } },
        { name: '待核销', type: 'line', smooth: true, yAxisIndex: 1, data: list.map((i) => i.unused), itemStyle: { color: '#409eff' } }
      ]
    }, true)
  } catch (e) {
    ElMessage.error(e?.msg || '核销率加载失败')
  } finally {
    loading.verify = false
  }
}

const loadAll = () => {
  loadTrend()
  loadRank()
  loadShare()
  loadVerify()
}

const resetQuery = () => {
  dateRange.value = []
  query.granularity = 'day'
  query.channelId = null
  query.productId = null
  loadAll()
}

const doExport = async () => {
  exporting.value = true
  try {
    // blob 分支返回 { blob, headers }, 文件名优先取后端 Content-Disposition
    const res = await exportSalesCsv(params.value)
    const cd = res?.headers?.['content-disposition'] || ''
    const m = /filename\*=UTF-8''(.+)$/.exec(cd)
    const name = m ? decodeURIComponent(m[1]) : `销售明细_${params.value.startDate || '近30天'}_${params.value.endDate || ''}.csv`
    const url = URL.createObjectURL(new Blob([res.blob], { type: 'text/csv;charset=utf-8' }))
    const a = document.createElement('a')
    a.href = url
    a.download = name
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error(e?.message || e?.msg || '导出失败')
  } finally {
    exporting.value = false
  }
}

const loadOptions = async () => {
  try {
    // 0待审核 1已通过 2已驳回 3已冻结 —— 报表下拉只取已通过渠道
    const c = await pageChannel({ page: 1, size: 500, status: 1 })
    channels.value = c?.list || []
  } catch { /* 下拉可选, 失败不影响主流程 */ }
  try {
    // /product/list 只支持 status 过滤; 报表口径需覆盖历史订单涉及的下架产品, 故不传 status
    const p = await listProduct()
    products.value = Array.isArray(p) ? p : (p?.list || [])
  } catch { /* 同上 */ }
}

const resize = () => Object.values(charts).forEach((c) => c && c.resize())

// 切换 tab 时重绘, 避免容器在隐藏状态下初始化导致尺寸为 0
watch(activeTab, async (t) => {
  await nextTick()
  if (t === 'trend') loadTrend()
  if (t === 'rank') loadRank()
  if (t === 'share') loadShare()
  if (t === 'verify') loadVerify()
})

onMounted(() => {
  loadOptions()
  loadAll()
  window.addEventListener('resize', resize)
})
onBeforeUnmount(() => {
  window.removeEventListener('resize', resize)
  Object.values(charts).forEach((c) => c && c.dispose())
})
</script>

<style scoped>
.report-manage {
  padding: 8px;
}
.toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-bottom: 14px;
}
.summary {
  margin-bottom: 14px;
}
.chart {
  width: 100%;
  height: 400px;
}
.chart-square {
  height: 340px;
}
.inline-bar {
  display: flex;
  align-items: center;
  gap: 10px;
  color: #606266;
  font-size: 13px;
  margin-bottom: 6px;
}
.mini-table {
  margin-top: 16px;
}
</style>
