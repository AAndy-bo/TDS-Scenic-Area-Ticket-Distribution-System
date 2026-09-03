<template>
  <div class="settle-manage">
    <el-card>
      <div class="toolbar">
        <el-select
          v-if="!isChannel"
          v-model="query.channelId"
          placeholder="渠道商"
          clearable
          filterable
          style="width: 200px"
        >
          <el-option v-for="c in channelOptions" :key="c.id" :label="c.channelName" :value="c.id" />
        </el-select>
        <el-select v-model="query.status" placeholder="结算状态" clearable style="width: 140px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
      </div>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="billNo" label="结算单号" min-width="190" />
        <el-table-column label="渠道商" min-width="140">
          <template #default="{ row }">{{ channelMap[row.channelId] || ('#' + row.channelId) }}</template>
        </el-table-column>
        <el-table-column label="账期" width="200">
          <template #default="{ row }">{{ row.periodStart }} ~ {{ row.periodEnd }}</template>
        </el-table-column>
        <el-table-column label="销售额" width="110">
          <template #default="{ row }">¥{{ row.salesAmount }}</template>
        </el-table-column>
        <el-table-column label="退款" width="100">
          <template #default="{ row }">¥{{ row.refundAmount }}</template>
        </el-table-column>
        <el-table-column label="调整" width="100">
          <template #default="{ row }">¥{{ row.adjustAmount }}</template>
        </el-table-column>
        <el-table-column label="应结" width="110">
          <template #default="{ row }"><b>¥{{ row.payableAmount }}</b></template>
        </el-table-column>
        <el-table-column label="已回款" width="110">
          <template #default="{ row }">¥{{ row.paidAmount }}</template>
        </el-table-column>
        <el-table-column label="状态" width="120">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="isChannel && row.status === 0" link type="success" @click="doConfirm(row)">确认</el-button>
            <el-button v-if="isOperator && row.status === 0" link type="warning" @click="openAdjust(row)">调整</el-button>
            <el-button
              v-if="isOperator && [0, 1, 2].includes(row.status)"
              link type="danger" @click="openPayment(row)"
            >回款登记</el-button>
          </template>
        </el-table-column>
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

    <!-- 结算单详情 -->
    <el-dialog v-model="detailVisible" title="结算单详情" width="900px">
      <el-descriptions :column="3" border size="small" style="margin-bottom: 14px">
        <el-descriptions-item label="结算单号">{{ detail.bill && detail.bill.billNo }}</el-descriptions-item>
        <el-descriptions-item label="渠道商">
          {{ channelMap[detail.bill && detail.bill.channelId] || ('#' + (detail.bill && detail.bill.channelId)) }}
        </el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(detail.bill && detail.bill.status)">
            {{ statusLabel(detail.bill && detail.bill.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="账期">
          {{ detail.bill && detail.bill.periodStart }} ~ {{ detail.bill && detail.bill.periodEnd }}
        </el-descriptions-item>
        <el-descriptions-item label="销售额">¥{{ detail.bill && detail.bill.salesAmount }}</el-descriptions-item>
        <el-descriptions-item label="退款额">¥{{ detail.bill && detail.bill.refundAmount }}</el-descriptions-item>
        <el-descriptions-item label="调整额">¥{{ detail.bill && detail.bill.adjustAmount }}</el-descriptions-item>
        <el-descriptions-item label="应结金额">
          <b>¥{{ detail.bill && detail.bill.payableAmount }}</b>
        </el-descriptions-item>
        <el-descriptions-item label="已回款">¥{{ detail.bill && detail.bill.paidAmount }}</el-descriptions-item>
      </el-descriptions>

      <div class="sub-title">结算明细</div>
      <el-table :data="detail.details" border size="small" max-height="260">
        <el-table-column label="类型" width="100">
          <template #default="{ row }">{{ detailTypeLabel(row.detailType) }}</template>
        </el-table-column>
        <el-table-column label="关联订单" width="110">
          <template #default="{ row }">{{ row.orderId ? '#' + row.orderId : '-' }}</template>
        </el-table-column>
        <el-table-column label="金额" width="120">
          <template #default="{ row }">¥{{ row.amount }}</template>
        </el-table-column>
        <el-table-column label="差异" width="90">
          <template #default="{ row }">
            <el-tag v-if="row.diffFlag === 1" type="warning" size="small">有差异</el-tag>
            <span v-else>-</span>
          </template>
        </el-table-column>
        <el-table-column prop="diffReason" label="差异原因" min-width="140" />
        <el-table-column prop="remark" label="备注" min-width="140" />
      </el-table>

      <div class="sub-title">回款流水</div>
      <el-table :data="payments" border size="small">
        <el-table-column label="金额" width="120">
          <template #default="{ row }">¥{{ row.amount }}</template>
        </el-table-column>
        <el-table-column label="方式" width="110">
          <template #default="{ row }">{{ payWayLabel(row.payWay) }}</template>
        </el-table-column>
        <el-table-column prop="payNo" label="流水号" min-width="160" />
        <el-table-column prop="payTime" label="回款时间" width="170" />
      </el-table>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 金额调整(运营) -->
    <el-dialog v-model="adjustVisible" title="结算金额调整" width="440px">
      <el-form :model="adjustForm" label-width="90px">
        <el-form-item label="调整金额">
          <el-input v-model="adjustForm.amount" type="number" placeholder="正数增加应结, 负数减少应结" />
        </el-form-item>
        <el-form-item label="调整原因">
          <el-input v-model="adjustForm.remark" type="textarea" :rows="2" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAdjust">确定</el-button>
      </template>
    </el-dialog>

    <!-- 回款登记(运营) -->
    <el-dialog v-model="payVisible" title="回款登记" width="460px">
      <el-descriptions :column="1" border size="small" style="margin-bottom: 12px">
        <el-descriptions-item label="结算单号">{{ curRow.billNo }}</el-descriptions-item>
        <el-descriptions-item label="应结金额">¥{{ curRow.payableAmount }}</el-descriptions-item>
        <el-descriptions-item label="已回款">¥{{ curRow.paidAmount }}</el-descriptions-item>
        <el-descriptions-item label="待回款">
          <b>¥{{ remain }}</b>
        </el-descriptions-item>
      </el-descriptions>
      <el-form :model="payForm" label-width="90px">
        <el-form-item label="回款金额">
          <el-input v-model="payForm.amount" type="number" placeholder="不得超过待回款金额" />
        </el-form-item>
        <el-form-item label="回款方式">
          <el-select v-model="payForm.payWay" style="width: 100%">
            <el-option label="微信" :value="1" />
            <el-option label="支付宝" :value="2" />
            <el-option label="银行转账" :value="3" />
            <el-option label="其他" :value="4" />
          </el-select>
        </el-form-item>
        <el-form-item label="流水号">
          <el-input v-model="payForm.payNo" placeholder="对公流水号" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="payVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitPayment">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/store/auth'
import {
  pageSettleBill, getSettleBill, confirmSettleBill,
  adjustSettleBill, addSettlePayment, pageSettlePayment
} from '@/api/settle'
import { pageChannel } from '@/api/channel'

const auth = useAuthStore()
const isChannel = computed(() => auth.roles.includes('CHANNEL'))
const isOperator = computed(() => auth.roles.includes('OPERATOR') || auth.roles.includes('ADMIN'))

const STATUS = {
  0: { label: '待确认', type: 'warning' },
  1: { label: '渠道已确认', type: 'primary' },
  2: { label: '部分回款', type: 'primary' },
  3: { label: '已结清', type: 'success' }
}
const statusOptions = [
  { value: 0, label: '待确认' },
  { value: 1, label: '渠道已确认' },
  { value: 2, label: '部分回款' },
  { value: 3, label: '已结清' }
]
function statusLabel(s) { return (STATUS[s] || {}).label || ('#' + s) }
function statusType(s) { return (STATUS[s] || {}).type || 'info' }
function detailTypeLabel(t) { return { 1: '销售', 2: '退款', 3: '调整' }[t] || ('#' + t) }
function payWayLabel(w) { return { 1: '微信', 2: '支付宝', 3: '银行转账', 4: '其他' }[w] || ('#' + w) }

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ channelId: null, status: null, page: 1, size: 10 })

const channelOptions = ref([])
const channelMap = reactive({})
async function loadChannels() {
  const data = await pageChannel({ page: 1, size: 1000 })
  channelOptions.value = data.list || []
  ;(data.list || []).forEach((c) => { channelMap[c.id] = c.channelName })
}

async function load() {
  loading.value = true
  try {
    const data = await pageSettleBill(query)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}
function onPage(p) { query.page = p; load() }

// ---- 详情 ----
const detailVisible = ref(false)
const detail = reactive({ bill: null, details: [] })
const payments = ref([])
const curRow = reactive({ id: null, billNo: '', payableAmount: 0, paidAmount: 0 })

async function openDetail(row) {
  const data = await getSettleBill(row.id)
  detail.bill = data.bill
  detail.details = data.details || []
  Object.assign(curRow, {
    id: row.id, billNo: row.billNo, payableAmount: row.payableAmount, paidAmount: row.paidAmount
  })
  // 回款流水仅运营可见
  payments.value = []
  detailVisible.value = true
  if (isOperator.value) {
    const p = await pageSettlePayment({ billId: row.id, page: 1, size: 100 })
    payments.value = p.list || []
  }
}

// ---- 渠道确认 ----
async function doConfirm(row) {
  await ElMessageBox.confirm(`确认结算单「${row.billNo}」金额 ¥${row.payableAmount} ?`, '结算确认', { type: 'warning' })
  await confirmSettleBill(row.id)
  ElMessage.success('已确认, 等待回款')
  load()
}

// ---- 运营调整 ----
const adjustVisible = ref(false)
const adjustForm = reactive({ amount: null, remark: '' })
function openAdjust(row) {
  Object.assign(curRow, { id: row.id, billNo: row.billNo, payableAmount: row.payableAmount, paidAmount: row.paidAmount })
  Object.assign(adjustForm, { amount: null, remark: '' })
  adjustVisible.value = true
}
async function submitAdjust() {
  if (adjustForm.amount === null || adjustForm.amount === '') {
    ElMessage.warning('请输入调整金额')
    return
  }
  submitting.value = true
  try {
    await adjustSettleBill(curRow.id, { amount: Number(adjustForm.amount), remark: adjustForm.remark })
    ElMessage.success('调整成功, 应结金额已重算')
    adjustVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

// ---- 回款登记 ----
const payVisible = ref(false)
const payForm = reactive({ amount: null, payWay: 3, payNo: '' })
const remain = computed(() => {
  const r = Number(curRow.payableAmount || 0) - Number(curRow.paidAmount || 0)
  return Math.round(r * 100) / 100
})
function openPayment(row) {
  Object.assign(curRow, { id: row.id, billNo: row.billNo, payableAmount: row.payableAmount, paidAmount: row.paidAmount })
  Object.assign(payForm, { amount: remain.value, payWay: 3, payNo: '' })
  payVisible.value = true
}
async function submitPayment() {
  const amt = Number(payForm.amount)
  if (!amt || amt <= 0) {
    ElMessage.warning('请输入回款金额')
    return
  }
  if (amt > remain.value) {
    ElMessage.warning(`回款金额不得超过待回款 ¥${remain.value}`)
    return
  }
  submitting.value = true
  try {
    await addSettlePayment({
      billId: curRow.id, amount: amt, payWay: payForm.payWay, payNo: payForm.payNo
    })
    ElMessage.success(amt >= remain.value ? '回款已登记, 结算单已结清' : '回款已登记, 结算单部分回款')
    payVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  loadChannels()
  load()
})
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
.sub-title { margin: 14px 0 6px; font-size: 13px; font-weight: 600; color: #303133; }
</style>
