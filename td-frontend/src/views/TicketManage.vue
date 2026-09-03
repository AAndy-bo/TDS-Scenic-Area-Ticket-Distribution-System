<template>
  <div class="ticket-manage">
    <!-- 核销操作(仅运营/管理员) -->
    <el-card v-if="canVerify" style="margin-bottom: 14px">
      <template #header>
        <span class="card-title">票码核销</span>
      </template>
      <div class="verify-bar">
        <el-input
          ref="codeInput"
          v-model="verifyCode"
          placeholder="请扫描或输入 22 位票码"
          clearable
          style="width: 340px"
          @keyup.enter="doVerify"
        />
        <el-button type="primary" :loading="verifying" @click="doVerify">核销</el-button>
        <span class="hint">未到游玩日 / 重复核销 / 已作废的票码会被系统拒绝</span>
      </div>

      <el-alert
        v-if="lastResult"
        :title="lastResult.title"
        :type="lastResult.type"
        :description="lastResult.desc"
        show-icon
        closable
        style="margin-top: 12px"
        @close="lastResult = null"
      />
    </el-card>

    <el-card>
      <div class="toolbar">
        <el-input v-model="query.ticketCode" placeholder="票码" clearable style="width: 220px" @keyup.enter="load" />
        <el-date-picker
          v-model="query.travelDate"
          type="date"
          value-format="YYYY-MM-DD"
          placeholder="游玩日期"
          style="width: 160px"
        />
        <el-select v-model="query.status" placeholder="票码状态" clearable style="width: 130px">
          <el-option label="未使用" :value="0" />
          <el-option label="已核销" :value="1" />
          <el-option label="已作废" :value="2" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="ticketCode" label="票码" min-width="210" />
        <el-table-column label="产品" min-width="150">
          <template #default="{ row }">{{ productMap[row.productId] || ('#' + row.productId) }}</template>
        </el-table-column>
        <el-table-column prop="travelDate" label="游玩日期" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="verifyTime" label="核销时间" width="170" />
        <el-table-column prop="createTime" label="出票时间" width="170" />
      </el-table>

      <el-pagination
        class="pager"
        background
        layout="total, prev, pager, next"
        :total="total"
        :current-page="query.page"
        :page-size="query.size"
        @current-change="onPage"
      />
    </el-card>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/store/auth'
import { pageTicket, verifyTicket } from '@/api/ticket'
import { pageProduct } from '@/api/product'

const auth = useAuthStore()
const canVerify = computed(() => auth.roles.includes('OPERATOR') || auth.roles.includes('ADMIN'))

const STATUS = ['未使用', '已核销', '已作废']
const STATUS_TYPE = ['info', 'success', 'danger']
function statusLabel(s) { return STATUS[s] || ('#' + s) }
function statusType(s) { return STATUS_TYPE[s] || 'info' }

const loading = ref(false)
const verifying = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ ticketCode: '', travelDate: '', status: null, page: 1, size: 10 })

const productMap = reactive({})
async function loadProducts() {
  const data = await pageProduct({ page: 1, size: 1000 })
  ;(data.list || []).forEach((p) => { productMap[p.id] = p.productName })
}

async function load() {
  loading.value = true
  try {
    const data = await pageTicket(query)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}
function onPage(p) { query.page = p; load() }

// ---- 核销 ----
const codeInput = ref()
const verifyCode = ref('')
const lastResult = ref(null)

async function doVerify() {
  const code = (verifyCode.value || '').trim()
  if (!code) {
    ElMessage.warning('请输入票码')
    return
  }
  verifying.value = true
  try {
    const ticket = await verifyTicket(code)
    lastResult.value = {
      type: 'success',
      title: '核销成功',
      desc: `票码 ${ticket.ticketCode}｜游玩日期 ${ticket.travelDate}｜核销时间 ${ticket.verifyTime}`
    }
    verifyCode.value = ''
    ElMessage.success('核销成功')
    load()
  } catch (e) {
    // 错误信息已由 request 拦截器统一提示(3101/3102/3103/3104)
    lastResult.value = {
      type: 'error',
      title: '核销失败',
      desc: e && e.message ? e.message : '该票码无法核销'
    }
  } finally {
    verifying.value = false
    nextTick(() => codeInput.value && codeInput.value.focus())
  }
}

onMounted(() => {
  loadProducts()
  load()
})
</script>

<style scoped>
.card-title { font-weight: 600; }
.verify-bar { display: flex; gap: 10px; align-items: center; flex-wrap: wrap; }
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
.hint { color: #909399; font-size: 12px; }
</style>
