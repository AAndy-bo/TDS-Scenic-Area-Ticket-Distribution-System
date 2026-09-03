<template>
  <div class="query">
    <el-card>
      <div class="toolbar">
        <el-input
          v-model="question"
          type="textarea"
          :rows="2"
          resize="none"
          placeholder="用自然语言问数，例如：本月各渠道的销售额排名？上周退改签票数最多的产品？"
          @keydown.enter.exact.prevent="run"
        />
        <el-button type="primary" :loading="loading" @click="run">问数</el-button>
      </div>

      <el-alert
        v-if="lastQuestion"
        :closable="false"
        type="primary"
        :title="'问题：' + lastQuestion"
        class="q-alert"
      />

      <template v-if="result">
        <el-descriptions :column="3" border class="meta" size="small">
          <el-descriptions-item label="SQL 校验">
            <el-tag :type="result.valid ? 'success' : 'danger'" size="small">
              {{ result.valid ? '通过' : '未通过' }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="返回行数">{{ result.rowCount ?? 0 }}</el-descriptions-item>
          <el-descriptions-item label="耗时">{{ result.costMs ?? 0 }} ms</el-descriptions-item>
        </el-descriptions>

        <el-card shadow="never" class="block">
          <template #header><span>生成的 SQL</span></template>
          <pre class="sql">{{ result.sql || '（降级模式：未生成 SQL）' }}</pre>
        </el-card>

        <el-card shadow="never" class="block" v-if="hasRows">
          <template #header><span>查询结果</span></template>
          <el-table :data="rows" border stripe max-height="360">
            <el-table-column
              v-for="c in columns"
              :key="c"
              :prop="c"
              :label="String(c)"
              min-width="120"
              show-overflow-tooltip
            />
          </el-table>
        </el-card>

        <el-card shadow="never" class="block">
          <template #header><span>AI 解读</span></template>
          <div class="answer" v-html="renderText(result.answer || result.errorMsg || '（暂无解读）')"></div>
        </el-card>
      </template>

      <el-empty v-else-if="!loading" description="输入问题后点击「问数」，AI 将生成 SQL 并解读结果" />
    </el-card>
  </div>
</template>

<script setup>
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { aiQuery } from '@/api/ai'

const question = ref('')
const lastQuestion = ref('')
const loading = ref(false)
const result = ref(null)

const hasRows = computed(() => !!(result.value && columns.value.length && rows.value.length))
const { columns, rows } = (() => {
  const columns = ref([])
  const rows = ref([])
  return { columns, rows }
})()

function normalize(res) {
  // 兼容多种返回结构: { columns:[], rows:[] } 或 { result:[{...}] }
  let cols = []
  let data = []
  if (Array.isArray(res.columns) && Array.isArray(res.rows)) {
    cols = res.columns
    data = res.rows.map((r) => (Array.isArray(r) ? Object.fromEntries(cols.map((c, i) => [c, r[i]])) : r))
  } else if (Array.isArray(res.result) && res.result.length) {
    cols = Object.keys(res.result[0])
    data = res.result
  }
  columns.value = cols
  rows.value = data
  return res
}

async function run() {
  const q = question.value.trim()
  if (!q) {
    ElMessage.warning('请输入问题')
    return
  }
  loading.value = true
  lastQuestion.value = q
  result.value = null
  columns.value = []
  rows.value = []
  try {
    const res = await aiQuery({ question: q })
    result.value = normalize(res || {})
    if (res && res.valid === false && !res.sql) {
      ElMessage.warning('大模型未就绪，已走降级兜底，结果仅供参考')
    } else {
      ElMessage.success('问数完成')
    }
  } catch (e) {
    result.value = { answer: '服务异常，请稍后再试。' }
  } finally {
    loading.value = false
  }
}

const renderText = (t) => {
  if (!t) return ''
  return String(t).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/\n/g, '<br/>')
}
</script>

<style scoped>
.query { padding: 8px; }
.toolbar { display: flex; gap: 10px; align-items: flex-start; margin-bottom: 14px; }
.toolbar .el-button { flex-shrink: 0; }
.q-alert { margin-bottom: 14px; }
.meta { margin-bottom: 14px; }
.block { margin-bottom: 14px; }
.sql { background: #1e1e1e; color: #d4d4d4; padding: 12px 14px; border-radius: 6px; overflow-x: auto; font-family: Consolas, monospace; font-size: 13px; line-height: 1.5; margin: 0; }
.answer { line-height: 1.7; color: #303133; }
</style>
