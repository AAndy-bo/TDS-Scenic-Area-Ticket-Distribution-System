<template>
  <div class="stock-manage">
    <el-card>
      <div class="toolbar">
        <el-select v-model="productId" placeholder="选择产品" filterable clearable style="width: 220px" @change="onProductChange">
          <el-option v-for="p in productOptions" :key="p.id" :label="p.productName" :value="p.id" />
        </el-select>
        <el-date-picker v-model="month" type="month" value-format="YYYY-MM" placeholder="选择月份" style="width: 160px" @change="loadCalendar" />
        <el-button type="primary" :disabled="!productId" @click="openPlan">生成库存计划</el-button>
        <el-button type="warning" :disabled="!productId" @click="openAdjust">调整某日库存</el-button>
      </div>

      <el-tabs v-model="activeTab" @tab-change="onTabChange">
        <!-- 日历库存 -->
        <el-tab-pane label="日历库存" name="calendar">
          <el-table :data="calendar" v-loading="calLoading" border stripe>
            <el-table-column prop="travelDate" label="游玩日期" width="130" />
            <el-table-column prop="totalQty" label="计划总量" width="100" />
            <el-table-column prop="lockedQty" label="锁定" width="90" />
            <el-table-column prop="soldQty" label="已售" width="90" />
            <el-table-column label="可售" width="90">
              <template #default="{ row }">
                <el-tag :type="available(row) > 0 ? 'success' : 'danger'">{{ available(row) }}</el-tag>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!productId" description="请先选择产品与月份" />
        </el-tab-pane>

        <!-- 变更流水 -->
        <el-tab-pane label="变更流水" name="log">
          <el-table :data="logs" v-loading="logLoading" border stripe>
            <el-table-column prop="id" label="ID" width="70" />
            <el-table-column prop="productId" label="产品ID" width="90" />
            <el-table-column prop="travelDate" label="游玩日期" width="120" />
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                <el-tag>{{ changeTypeLabel(row.changeType) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column prop="changeQty" label="变动量" width="90" />
            <el-table-column prop="beforeQty" label="变动前可售" width="100" />
            <el-table-column prop="afterQty" label="变动后可售" width="100" />
            <el-table-column prop="bizNo" label="业务单号" min-width="150" show-overflow-tooltip />
            <el-table-column prop="createTime" label="时间" min-width="160" />
          </el-table>
          <el-pagination
            class="pager"
            background
            layout="total, prev, pager, next"
            :total="logTotal"
            :current-page="logQuery.page"
            :page-size="logQuery.size"
            @current-change="onLogPage"
          />
        </el-tab-pane>

        <!-- 每日快照 -->
        <el-tab-pane label="每日快照" name="snapshot">
          <el-table :data="snapshots" v-loading="snapLoading" border stripe>
            <el-table-column prop="snapshotDate" label="快照日期" width="130" />
            <el-table-column prop="productId" label="产品ID" width="90" />
            <el-table-column prop="totalQty" label="计划总量" width="100" />
            <el-table-column prop="lockedQty" label="锁定" width="90" />
            <el-table-column prop="soldQty" label="已售" width="90" />
            <el-table-column prop="availableQty" label="可售" width="90" />
            <el-table-column label="较上日" width="100">
              <template #default="{ row }">
                <span :style="{ color: (row.diffQty || 0) >= 0 ? '#67c23a' : '#f56c6c' }">
                  {{ row.diffQty >= 0 ? '+' : '' }}{{ row.diffQty }}
                </span>
              </template>
            </el-table-column>
          </el-table>
          <el-pagination
            class="pager"
            background
            layout="total, prev, pager, next"
            :total="snapTotal"
            :current-page="snapQuery.page"
            :page-size="snapQuery.size"
            @current-change="onSnapPage"
          />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <!-- 生成库存计划 -->
    <el-dialog v-model="planVisible" title="生成库存计划" width="440px">
      <el-form :model="planForm" label-width="90px">
        <el-form-item label="开始日期">
          <el-date-picker v-model="planForm.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束日期">
          <el-date-picker v-model="planForm.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="每日库存">
          <el-input v-model.number="planForm.dailyQty" type="number" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="planVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitPlan">生成</el-button>
      </template>
    </el-dialog>

    <!-- 调整某日库存 -->
    <el-dialog v-model="adjustVisible" title="调整某日总库存" width="440px">
      <el-form :model="adjustForm" label-width="90px">
        <el-form-item label="游玩日期">
          <el-date-picker v-model="adjustForm.travelDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="计划总量">
          <el-input v-model.number="adjustForm.totalQty" type="number" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAdjust">调整</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { pageProduct } from '@/api/product'
import {
  generateStockPlan, adjustStock, calendarStock, pageStockLog, pageStockSnapshot
} from '@/api/stock'

const productId = ref(null)
const month = ref('')
const productOptions = ref([])
const activeTab = ref('calendar')

const changeTypeMap = { 1: '下单锁定', 2: '支付扣减', 3: '取消释放', 4: '退款释放', 5: '手动调整', 6: '计划生成' }
function changeTypeLabel(t) {
  return changeTypeMap[t] || ('#' + t)
}
function available(row) {
  return (row.totalQty || 0) - (row.lockedQty || 0) - (row.soldQty || 0)
}

async function loadOptions() {
  const data = await pageProduct({ page: 1, size: 1000 })
  productOptions.value = data.list
}

// 日历
const calendar = ref([])
const calLoading = ref(false)
async function loadCalendar() {
  if (!productId.value || !month.value) {
    calendar.value = []
    return
  }
  calLoading.value = true
  try {
    calendar.value = await calendarStock({ productId: productId.value, month: month.value })
  } finally {
    calLoading.value = false
  }
}
function onProductChange() {
  loadCalendar()
}

// 变更流水
const logs = ref([])
const logTotal = ref(0)
const logLoading = ref(false)
const logQuery = reactive({ page: 1, size: 10 })
async function loadLog() {
  logLoading.value = true
  try {
    const data = await pageStockLog({ productId: productId.value, page: logQuery.page, size: logQuery.size })
    logs.value = data.list
    logTotal.value = data.total
  } finally {
    logLoading.value = false
  }
}
function onLogPage(p) {
  logQuery.page = p
  loadLog()
}

// 快照
const snapshots = ref([])
const snapTotal = ref(0)
const snapLoading = ref(false)
const snapQuery = reactive({ page: 1, size: 10 })
async function loadSnapshot() {
  snapLoading.value = true
  try {
    const data = await pageStockSnapshot({ productId: productId.value, page: snapQuery.page, size: snapQuery.size })
    snapshots.value = data.list
    snapTotal.value = data.total
  } finally {
    snapLoading.value = false
  }
}
function onSnapPage(p) {
  snapQuery.page = p
  loadSnapshot()
}

function onTabChange(name) {
  if (name === 'log') loadLog()
  else if (name === 'snapshot') loadSnapshot()
}

// 生成计划
const planVisible = ref(false)
const submitting = ref(false)
const planForm = reactive({ startDate: '', endDate: '', dailyQty: 100 })
function openPlan() {
  const today = new Date().toISOString().slice(0, 10)
  Object.assign(planForm, { startDate: today, endDate: today, dailyQty: 100 })
  planVisible.value = true
}
async function submitPlan() {
  if (!planForm.startDate || !planForm.endDate) {
    ElMessage.warning('请选择起止日期')
    return
  }
  submitting.value = true
  try {
    await generateStockPlan({ productId: productId.value, ...planForm, dailyQty: Number(planForm.dailyQty) })
    ElMessage.success('库存计划已生成')
    planVisible.value = false
    loadCalendar()
  } finally {
    submitting.value = false
  }
}

// 调整
const adjustVisible = ref(false)
const adjustForm = reactive({ travelDate: '', totalQty: 0 })
function openAdjust() {
  const today = new Date().toISOString().slice(0, 10)
  Object.assign(adjustForm, { travelDate: today, totalQty: 0 })
  adjustVisible.value = true
}
async function submitAdjust() {
  if (!adjustForm.travelDate) {
    ElMessage.warning('请选择游玩日期')
    return
  }
  submitting.value = true
  try {
    await adjustStock({ productId: productId.value, travelDate: adjustForm.travelDate, totalQty: Number(adjustForm.totalQty) })
    ElMessage.success('已调整')
    adjustVisible.value = false
    loadCalendar()
  } finally {
    submitting.value = false
  }
}

onMounted(loadOptions)
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
</style>
