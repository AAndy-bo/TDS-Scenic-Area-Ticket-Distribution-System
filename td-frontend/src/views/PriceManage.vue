<template>
  <div class="price-manage">
    <el-card>
      <div class="toolbar">
        <el-select v-model="query.productId" placeholder="产品" clearable filterable style="width: 200px">
          <el-option v-for="p in productOptions" :key="p.id" :label="p.productName" :value="p.id" />
        </el-select>
        <el-select v-model="query.channelId" placeholder="渠道商" clearable filterable style="width: 180px">
          <el-option v-for="c in channelOptions" :key="c.id" :label="c.channelName" :value="c.id" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button type="success" @click="openAdd">新增分销价</el-button>
      </div>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column label="产品" min-width="140">
          <template #default="{ row }">{{ productMap[row.productId] || ('#' + row.productId) }}</template>
        </el-table-column>
        <el-table-column label="渠道商" min-width="130">
          <template #default="{ row }">{{ channelMap[row.channelId] || ('#' + row.channelId) }}</template>
        </el-table-column>
        <el-table-column label="分销价" width="100">
          <template #default="{ row }">¥{{ row.price }}</template>
        </el-table-column>
        <el-table-column label="生效起" width="120">
          <template #default="{ row }">{{ row.startDate }}</template>
        </el-table-column>
        <el-table-column label="生效止" width="120">
          <template #default="{ row }">{{ row.endDate }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? '生效' : '停用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '停用' : '生效' }}
            </el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑分销价' : '新增分销价'" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="产品" prop="productId">
          <el-select v-model="form.productId" placeholder="选择产品" filterable style="width: 100%" @change="onProductChange">
            <el-option v-for="p in productOptions" :key="p.id" :label="p.productName" :value="p.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="渠道商" prop="channelId">
          <el-select v-model="form.channelId" placeholder="选择渠道商" filterable style="width: 100%">
            <el-option v-for="c in channelOptions" :key="c.id" :label="c.channelName" :value="c.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="分销价" prop="price">
          <el-input v-model="form.price" type="number" placeholder="须 ≤ 票面价">
            <template #prepend>¥</template>
          </el-input>
          <span v-if="currentFacePrice != null" class="hint">当前票面价 ¥{{ currentFacePrice }}</span>
        </el-form-item>
        <el-form-item label="生效起" prop="startDate">
          <el-date-picker v-model="form.startDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="生效止" prop="endDate">
          <el-date-picker v-model="form.endDate" type="date" value-format="YYYY-MM-DD" style="width: 100%" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="生效" inactive-text="停用" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { pagePrice, savePrice, updatePrice, changePriceStatus } from '@/api/price'
import { pageProduct } from '@/api/product'
import { pageChannel } from '@/api/channel'

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ productId: null, channelId: null, page: 1, size: 10 })

const productOptions = ref([])
const channelOptions = ref([])
const productMap = reactive({})
const channelMap = reactive({})
const facePriceMap = reactive({})

const currentFacePrice = computed(() => (form.productId != null ? facePriceMap[form.productId] : null))

async function loadOptions() {
  const [p, c] = await Promise.all([
    pageProduct({ page: 1, size: 1000 }),
    pageChannel({ page: 1, size: 1000 })
  ])
  productOptions.value = p.list
  channelOptions.value = c.list
  p.list.forEach((x) => { productMap[x.id] = x.productName; facePriceMap[x.id] = x.facePrice })
  c.list.forEach((x) => { channelMap[x.id] = x.channelName })
}

async function load() {
  loading.value = true
  try {
    const data = await pagePrice(query)
    list.value = data.list
    total.value = data.total
  } finally {
    loading.value = false
  }
}

function onPage(p) {
  query.page = p
  load()
}

function onProductChange() {
  // 提示票面价, 便于校验分销价不超价(T07)
}

const dialogVisible = ref(false)
const formRef = ref()
const form = reactive({
  id: null, productId: null, channelId: null, price: null, startDate: '', endDate: '', status: 1
})
const rules = {
  productId: [{ required: true, message: '请选择产品', trigger: 'change' }],
  channelId: [{ required: true, message: '请选择渠道商', trigger: 'change' }],
  price: [{ required: true, message: '请输入分销价', trigger: 'blur' }],
  startDate: [{ required: true, message: '请选择生效起', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择生效止', trigger: 'change' }]
}

function openAdd() {
  Object.assign(form, { id: null, productId: null, channelId: null, price: null, startDate: '', endDate: '', status: 1 })
  dialogVisible.value = true
}
function openEdit(row) {
  Object.assign(form, {
    id: row.id, productId: row.productId, channelId: row.channelId, price: row.price,
    startDate: row.startDate, endDate: row.endDate, status: row.status
  })
  dialogVisible.value = true
}
async function submit() {
  await formRef.value.validate()
  // 前端预校验: 分销价不得高于票面价
  const face = facePriceMap[form.productId]
  if (face != null && Number(form.price) > Number(face)) {
    ElMessage.error(`分销价 ¥${form.price} 高于票面价 ¥${face}, 不可保存`)
    return
  }
  if (form.endDate < form.startDate) {
    ElMessage.error('生效止不能早于生效起')
    return
  }
  submitting.value = true
  try {
    const payload = { ...form, price: Number(form.price) }
    if (form.id) {
      await updatePrice(payload)
      ElMessage.success('已更新')
    } else {
      await savePrice(payload)
      ElMessage.success('已新增')
    }
    dialogVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

async function toggleStatus(row) {
  const next = row.status === 1 ? 0 : 1
  await changePriceStatus(row.id, next)
  ElMessage.success(next === 1 ? '已生效' : '已停用')
  load()
}

onMounted(() => {
  loadOptions()
  load()
})
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
.hint { color: #909399; font-size: 12px; margin-left: 8px; }
</style>
