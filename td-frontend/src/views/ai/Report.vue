<template>
  <div class="report">
    <el-card>
      <div class="toolbar">
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          :shortcuts="shortcuts"
          style="width: 260px"
        />
        <el-select v-model="dimension" placeholder="分析维度" style="width: 150px">
          <el-option label="按日" value="date" />
          <el-option label="按周" value="week" />
          <el-option label="按月" value="month" />
          <el-option label="按渠道" value="channel" />
          <el-option label="按产品" value="product" />
        </el-select>
        <el-button type="primary" :loading="generating" @click="generate">生成报告</el-button>
        <el-button :disabled="!report" :loading="downloading" @click="download">下载报告(.doc)</el-button>
      </div>

      <el-alert
        v-if="polling"
        :closable="false"
        type="warning"
        title="AI 正在生成分析报告，请稍候…"
        class="status"
      />
      <el-alert
        v-else-if="report && report.status === 2"
        :closable="false"
        type="error"
        :title="'生成失败：' + (report.failReason || '未知错误')"
        class="status"
      />

      <el-card v-if="report && report.status === 1" shadow="never" class="doc">
        <template #header>
          <div class="doc-head">
            <span>{{ report.title }}</span>
            <span class="doc-meta">耗时 {{ report.costMs }} ms ｜ {{ report.statRangeStart }} ~ {{ report.statRangeEnd }}</span>
          </div>
        </template>
        <div class="markdown" v-html="renderMd(report.reportText)"></div>
      </el-card>

      <el-empty v-if="!report && !polling" description="选择日期区间与维度，点击「生成报告」获取 AI 销售分析" />
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref, onBeforeUnmount } from 'vue'
import { ElMessage } from 'element-plus'
import { generateReport, getReport } from '@/api/ai'

const dateRange = ref([])
const dimension = ref('date')
const generating = ref(false)
const polling = ref(false)
const downloading = ref(false)
const report = ref(null)
let timer = null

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

async function generate() {
  if (!dateRange.value || dateRange.value.length !== 2) {
    ElMessage.warning('请选择日期区间')
    return
  }
  generating.value = true
  report.value = null
  try {
    const res = await generateReport({
      startDate: dateRange.value[0],
      endDate: dateRange.value[1],
      dimension: dimension.value
    })
    const taskId = res.taskId
    if (!taskId) {
      ElMessage.error('未获取到任务 ID')
      return
    }
    startPolling(taskId)
  } catch (e) {
    // interceptor toast
  } finally {
    generating.value = false
  }
}

function startPolling(taskId) {
  polling.value = true
  let attempts = 0
  const tick = async () => {
    try {
      const r = await getReport(taskId)
      report.value = r
      if (r.status === 1 || r.status === 2) {
        stopPolling()
        if (r.status === 1) ElMessage.success('报告已生成')
      } else if (++attempts >= 40) {
        stopPolling()
        ElMessage.warning('生成超时，请稍后在「报告列表」中查看')
      }
    } catch (e) {
      stopPolling()
    }
  }
  tick()
  timer = setInterval(tick, 1500)
}

function stopPolling() {
  polling.value = false
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

// --------------------------- 客户端导出 .doc(后端无 download 接口, 故前端生成) ---------------------------
function download() {
  if (!report.value) return
  downloading.value = true
  try {
    const html = mdToHtml(report.value.reportText || '')
    const doc =
      '<html xmlns:o="urn:schemas-microsoft-com:office:office" ' +
      'xmlns:w="urn:schemas-microsoft-com:office:word" ' +
      'xmlns="http://www.w3.org/TR/REC-html40"><head><meta charset="utf-8">' +
      '<title>' + (report.value.title || 'AI报告') + '</title></head><body>' + html + '</body></html>'
    const blob = new Blob(['﻿', doc], { type: 'application/msword' })
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = (report.value.title || 'AI报告') + '.doc'
    a.click()
    URL.revokeObjectURL(url)
    ElMessage.success('已导出报告')
  } catch (e) {
    ElMessage.error('导出失败')
  } finally {
    downloading.value = false
  }
}

function mdToHtml(md) {
  if (!md) return '<p>（空）</p>'
  const lines = String(md).split('\n')
  let html = ''
  let inList = false
  const closeList = () => { if (inList) { html += '</ul>'; inList = false } }
  for (let raw of lines) {
    const line = raw.trimEnd()
    if (/^###\s+/.test(line)) { closeList(); html += '<h3>' + esc(inline(line.replace(/^###\s+/, ''))) + '</h3>' }
    else if (/^##\s+/.test(line)) { closeList(); html += '<h2>' + esc(inline(line.replace(/^##\s+/, ''))) + '</h2>' }
    else if (/^#\s+/.test(line)) { closeList(); html += '<h1>' + esc(inline(line.replace(/^#\s+/, ''))) + '</h1>' }
    else if (/^[-*]\s+/.test(line)) { if (!inList) { html += '<ul>'; inList = true } html += '<li>' + esc(inline(line.replace(/^[-*]\s+/, ''))) + '</li>' }
    else if (line === '') { closeList() }
    else { closeList(); html += '<p>' + esc(inline(line)) + '</p>' }
  }
  closeList()
  return html
}
function inline(s) {
  return s.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>').replace(/`(.+?)`/g, '<code>$1</code>')
}
function esc(s) {
  return String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
}

// 简易 markdown 渲染(标题/列表/加粗), 用于页面内展示
function renderMd(md) {
  return mdToHtml(md)
}

onBeforeUnmount(stopPolling)
</script>

<style scoped>
.report { padding: 8px; }
.toolbar { display: flex; flex-wrap: wrap; gap: 10px; margin-bottom: 14px; }
.status { margin-bottom: 14px; }
.doc { margin-top: 4px; }
.doc-head { display: flex; justify-content: space-between; align-items: baseline; gap: 12px; font-weight: 600; }
.doc-meta { font-size: 12px; color: #909399; font-weight: 400; }
.markdown { line-height: 1.8; color: #303133; }
.markdown :deep(h1) { font-size: 20px; margin: 14px 0 8px; }
.markdown :deep(h2) { font-size: 17px; margin: 12px 0 6px; }
.markdown :deep(h3) { font-size: 15px; margin: 10px 0 4px; }
.markdown :deep(p) { margin: 6px 0; }
.markdown :deep(ul) { padding-left: 22px; margin: 6px 0; }
.markdown :deep(li) { margin: 3px 0; }
</style>
