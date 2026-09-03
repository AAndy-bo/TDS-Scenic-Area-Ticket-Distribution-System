<template>
  <div class="order-manage">
    <el-card>
      <div class="toolbar">
        <el-input v-model="query.orderNo" placeholder="订单号" clearable style="width: 190px" @keyup.enter="load" />
        <el-select v-model="query.status" placeholder="订单状态" clearable style="width: 130px">
          <el-option v-for="s in statusOptions" :key="s.value" :label="s.label" :value="s.value" />
        </el-select>
        <el-date-picker
          v-model="dateRange"
          type="daterange"
          value-format="YYYY-MM-DD"
          start-placeholder="下单开始日"
          end-placeholder="下单结束日"
          style="width: 250px"
        />
        <el-button type="primary" @click="load">查询</el-button>
        <el-button v-if="isChannel" type="success" @click="openCreate">新建订单</el-button>
      </div>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="orderNo" label="订单号" min-width="180" />
        <el-table-column label="金额" width="110">
          <template #default="{ row }">¥{{ row.totalAmount }}</template>
        </el-table-column>
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="payTime" label="支付时间" width="170" />
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button v-if="isChannel && row.status === 0" link type="success" @click="doPay(row)">支付</el-button>
            <el-button v-if="isChannel && row.status === 0" link type="info" @click="doCancel(row)">取消</el-button>
            <el-button
              v-if="isChannel && [1, 2, 3].includes(row.status)"
              link type="warning" @click="doRefund(row)"
            >申请退款</el-button>
            <el-button
              v-if="isOperator && row.status === 5"
              link type="danger" @click="openAudit(row)"
            >退款审核</el-button>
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

    <!-- 新建订单(渠道) -->
    <el-dialog v-model="createVisible" title="新建订单" width="560px">
      <el-form ref="createRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="门票产品" prop="productId">
          <el-select v-model="form.productId" placeholder="选择产品(仅上架)" filterable style="width: 100%">
            <el-option v-for="p in productOptions" :key="p.id" :label="p.productName + ' (¥' + p.facePrice + ')'" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="游玩日期" prop="travelDate">
          <el-date-picker
            v-model="form.travelDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择游玩日期"
            :disabled-date="disablePast"
            style="width: 100%"
          />
        </el-form-item>
        <el-form-item label="数量" prop="quantity">
          <el-input v-model.number="form.quantity" type="number" :min="1" />
          <span v-if="available !== null" class="hint" :class="{ danger: available <= 0 }">
            当日可售 {{ available }} 张
          </span>
          <span v-else class="hint">选择产品与日期后显示可售库存</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitCreate">确定下单</el-button>
      </template>
    </el-dialog>

    <!-- 订单详情 -->
    <el-dialog v-model="detailVisible" title="订单详情" width="900px">
      <el-descriptions :column="3" border size="small" style="margin-bottom: 14px">
        <el-descriptions-item label="订单号">{{ detail.order && detail.order.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="订单金额">¥{{ detail.order && detail.order.totalAmount }}</el-descriptions-item>
        <el-descriptions-item label="状态">
          <el-tag :type="statusType(detail.order && detail.order.status)">
            {{ statusLabel(detail.order && detail.order.status) }}
          </el-tag>
        </el-descriptions-item>
        <el-descriptions-item label="支付时间">{{ detail.order && detail.order.payTime }}</el-descriptions-item>
        <el-descriptions-item label="创建时间">{{ detail.order && detail.order.createTime }}</el-descriptions-item>
        <el-descriptions-item label="退款原因">{{ (detail.order && detail.order.refundReason) || '-' }}</el-descriptions-item>
      </el-descriptions>

      <div class="sub-title">订单明细</div>
      <el-table :data="detail.items" border size="small">
        <el-table-column prop="productName" label="产品" min-width="140" />
        <el-table-column prop="travelDate" label="游玩日期" width="120" />
        <el-table-column prop="quantity" label="数量" width="80" />
        <el-table-column label="单价" width="90">
          <template #default="{ row }">¥{{ row.unitPrice }}</template>
        </el-table-column>
        <el-table-column label="小计" width="100">
          <template #default="{ row }">¥{{ row.subtotal }}</template>
        </el-table-column>
      </el-table>

      <div class="sub-title">票码</div>
      <el-table :data="detail.tickets" border size="small" max-height="220">
        <el-table-column prop="ticketCode" label="票码" min-width="200" />
        <el-table-column prop="travelDate" label="游玩日期" width="120" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="ticketStatusType(row.status)">{{ ticketStatusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="verifyTime" label="核销时间" width="170" />
      </el-table>

      <div class="sub-title">资金流水</div>
      <el-table :data="detail.payments" border size="small">
        <el-table-column label="类型" width="110">
          <template #default="{ row }">{{ payTypeLabel(row.bizType) }}</template>
        </el-table-column>
        <el-table-column label="金额" width="110">
          <template #default="{ row }">¥{{ row.amount }}</template>
        </el-table-column>
        <el-table-column prop="payNo" label="流水号" min-width="160" />
        <el-table-column prop="payTime" label="时间" width="170" />
      </el-table>
      <template #footer>
        <el-button @click="detailVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 退款审核(运营) -->
    <el-dialog v-model="auditVisible" title="退款审核" width="440px">
      <el-descriptions :column="1" border size="small" style="margin-bottom: 12px">
        <el-descriptions-item label="订单号">{{ auditRow.orderNo }}</el-descriptions-item>
        <el-descriptions-item label="订单金额">¥{{ auditRow.totalAmount }}</el-descriptions-item>
        <el-descriptions-item label="退款原因">{{ auditRow.refundReason || '-' }}</el-descriptions-item>
      </el-descriptions>
      <el-form :model="auditForm" label-width="90px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.approved">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="审核意见">
          <el-input v-model="auditForm.reason" type="textarea" :rows="2" placeholder="通过后票码将作废并释放库存" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAudit">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref, watch, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useAuthStore } from '@/store/auth'
import { pageOrder, getOrder, createOrder, payOrder, cancelOrder, applyRefund, auditRefund } from '@/api/order'
import { pageProduct } from '@/api/product'
import { calendarStock } from '@/api/stock'

const auth = useAuthStore()
const isChannel = computed(() => auth.roles.includes('CHANNEL'))
const isOperator = computed(() => auth.roles.includes('OPERATOR') || auth.roles.includes('ADMIN'))

const statusOptions = [
  { value: 0, label: '待支付' },
  { value: 1, label: '已出票' },
  { value: 2, label: '部分核销' },
  { value: 3, label: '已完成' },
  { value: 4, label: '已取消' },
  { value: 5, label: '退款中' },
  { value: 6, label: '已退款' }
]
const STATUS_MAP = {
  0: { label: '待支付', type: 'warning' },
  1: { label: '已出票', type: 'primary' },
  2: { label: '部分核销', type: 'primary' },
  3: { label: '已完成', type: 'success' },
  4: { label: '已取消', type: 'info' },
  5: { label: '退款中', type: 'warning' },
  6: { label: '已退款', type: 'danger' }
}
function statusLabel(s) { return (STATUS_MAP[s] || {}).label || ('#' + s) }
function statusType(s) { return (STATUS_MAP[s] || {}).type || 'info' }

function ticketStatusLabel(s) { return ['未使用', '已核销', '已作废'][s] || ('#' + s) }
function ticketStatusType(s) { return ['info', 'success', 'danger'][s] || 'info' }
function payTypeLabel(t) { return { 1: '订单支付', 2: '订单退款', 3: '结算回款' }[t] || ('#' + t) }

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ orderNo: '', status: null, startDate: '', endDate: '', page: 1, size: 10 })
const dateRange = ref([])

async function load() {
  loading.value = true
  try {
    if (dateRange.value && dateRange.value.length === 2) {
      query.startDate = dateRange.value[0]
      query.endDate = dateRange.value[1]
    } else {
      query.startDate = ''
      query.endDate = ''
    }
    const data = await pageOrder(query)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}
function onPage(p) { query.page = p; load() }

// ---- 新建订单 ----
const createVisible = ref(false)
const createRef = ref()
const productOptions = ref([])
const available = ref(null)
const form = reactive({ productId: null, travelDate: '', quantity: 1 })
const rules = {
  productId: [{ required: true, message: '请选择产品', trigger: 'change' }],
  travelDate: [{ required: true, message: '请选择游玩日期', trigger: 'change' }],
  quantity: [{ required: true, message: '请输入数量', trigger: 'blur' }]
}
function disablePast(d) {
  const t = new Date(); t.setHours(0, 0, 0, 0)
  return d < t
}

async function loadProducts() {
  const data = await pageProduct({ status: 1, page: 1, size: 1000 })
  productOptions.value = data.list
}

watch(() => [form.productId, form.travelDate], async () => {
  if (!form.productId || !form.travelDate) { available.value = null; return }
  try {
    const rows = await calendarStock({ productId: form.productId, month: form.travelDate.slice(0, 7) })
    const hit = (rows || []).find((s) => s.travelDate === form.travelDate)
    available.value = hit ? (hit.totalQty - hit.lockedQty - hit.soldQty) : 0
  } catch (e) {
    available.value = null
  }
})

function openCreate() {
  Object.assign(form, { productId: null, travelDate: '', quantity: 1 })
  available.value = null
  createVisible.value = true
}

async function submitCreate() {
  await createRef.value.validate()
  if (available.value !== null && form.quantity > available.value) {
    ElMessage.warning(`可售库存不足, 当日仅剩 ${available.value} 张`)
    return
  }
  submitting.value = true
  try {
    const id = await createOrder({
      items: [{ productId: form.productId, travelDate: form.travelDate, quantity: Number(form.quantity) }]
    })
    ElMessage.success('下单成功, 订单号已生成, 请尽快支付')
    createVisible.value = false
    load()
    openDetailById(id)
  } finally {
    submitting.value = false
  }
}

// ---- 详情 ----
const detailVisible = ref(false)
const detail = reactive({ order: null, items: [], tickets: [], payments: [] })

async function openDetailById(id) {
  if (!id) return
  const data = await getOrder(id)
  detail.order = data.order
  detail.items = data.items || []
  detail.tickets = data.tickets || []
  detail.payments = data.payments || []
  detailVisible.value = true
}
function openDetail(row) { openDetailById(row.id) }

// ---- 支付 / 取消 / 退款 ----
async function doPay(row) {
  const codes = await payOrder(row.id)
  ElMessage.success(`支付成功, 已出票 ${(codes || []).length} 张`)
  load()
}
async function doCancel(row) {
  await ElMessageBox.confirm(`确认取消订单「${row.orderNo}」? 将释放锁定的库存。`, '提示', { type: 'warning' })
  await cancelOrder(row.id)
  ElMessage.success('订单已取消, 库存已释放')
  load()
}
async function doRefund(row) {
  const { value } = await ElMessageBox.prompt('请填写退款原因', '申请退款', {
    inputPlaceholder: '如: 行程变更',
    type: 'warning'
  })
  await applyRefund(row.id, value)
  ElMessage.success('退款申请已提交, 等待运营审核')
  load()
}

// ---- 退款审核 ----
const auditVisible = ref(false)
const auditRow = reactive({ id: null, orderNo: '', totalAmount: '', refundReason: '' })
const auditForm = reactive({ approved: true, reason: '' })

function openAudit(row) {
  Object.assign(auditRow, {
    id: row.id, orderNo: row.orderNo, totalAmount: row.totalAmount, refundReason: row.refundReason
  })
  Object.assign(auditForm, { approved: true, reason: '' })
  auditVisible.value = true
}
async function submitAudit() {
  submitting.value = true
  try {
    await auditRefund(auditRow.id, { approved: auditForm.approved, reason: auditForm.reason })
    ElMessage.success(auditForm.approved ? '审核通过, 票码已作废且库存已释放' : '已驳回退款申请')
    auditVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

onMounted(() => {
  load()
  if (isChannel.value) loadProducts()
})
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
.hint { color: #909399; font-size: 12px; margin-left: 8px; }
.hint.danger { color: #f56c6c; }
.sub-title { margin: 14px 0 6px; font-size: 13px; font-weight: 600; color: #303133; }
</style>
