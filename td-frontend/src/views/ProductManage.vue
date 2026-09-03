<template>
  <div class="product-manage">
    <el-card>
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="产品名称" clearable style="width: 180px" @keyup.enter="load" />
        <el-select v-model="query.spotId" placeholder="景区" clearable filterable style="width: 180px">
          <el-option v-for="s in spotOptions" :key="s.id" :label="s.spotName" :value="s.id" />
        </el-select>
        <el-select v-model="query.type" placeholder="票种" clearable style="width: 120px">
          <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px">
          <el-option label="上架" :value="1" />
          <el-option label="下架" :value="0" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button type="success" @click="openAdd">新增产品</el-button>
      </div>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="productName" label="产品名称" min-width="140" />
        <el-table-column label="所属景区" min-width="130">
          <template #default="{ row }">{{ spotMap[row.spotId] || ('#' + row.spotId) }}</template>
        </el-table-column>
        <el-table-column label="票种" width="100">
          <template #default="{ row }">{{ typeLabel(row.productType) }}</template>
        </el-table-column>
        <el-table-column label="票面价" width="100">
          <template #default="{ row }">¥{{ row.facePrice }}</template>
        </el-table-column>
        <el-table-column prop="validDays" label="有效天数" width="90" />
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'">
              {{ row.status === 1 ? '上架' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link :type="row.status === 1 ? 'warning' : 'success'" @click="toggleStatus(row)">
              {{ row.status === 1 ? '下架' : '上架' }}
            </el-button>
            <el-button link type="danger" @click="remove(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑产品' : '新增产品'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="所属景区" prop="spotId">
          <el-select v-model="form.spotId" placeholder="选择景区" filterable style="width: 100%">
            <el-option v-for="s in spotOptions" :key="s.id" :label="s.spotName" :value="s.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="产品名称" prop="productName">
          <el-input v-model="form.productName" />
        </el-form-item>
        <el-form-item label="票种" prop="productType">
          <el-select v-model="form.productType" placeholder="选择票种" style="width: 100%">
            <el-option v-for="t in typeOptions" :key="t.value" :label="t.label" :value="t.value" />
          </el-select>
        </el-form-item>
        <el-form-item label="票面价" prop="facePrice">
          <el-input v-model="form.facePrice" type="number" placeholder="元">
            <template #prepend>¥</template>
          </el-input>
        </el-form-item>
        <el-form-item label="有效天数">
          <el-input v-model.number="form.validDays" type="number" />
        </el-form-item>
        <el-form-item label="退改规则">
          <el-input v-model="form.refundPolicyText" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" :rows="2" />
        </el-form-item>
        <el-form-item label="状态">
          <el-switch
            v-model="form.status"
            :active-value="1"
            :inactive-value="0"
            active-text="上架"
            inactive-text="下架"
            :disabled="!form.id"
          />
          <span v-if="!form.id" class="hint">新建产品须先保存为下架, 生成库存计划后再上架</span>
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
import { ref, reactive, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pageProduct, saveProduct, updateProduct, changeProductStatus, deleteProduct } from '@/api/product'
import { pageScenic } from '@/api/scenic'

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ keyword: '', spotId: null, type: null, status: null, page: 1, size: 10 })

const typeOptions = [
  { value: 1, label: '成人票' },
  { value: 2, label: '儿童票' },
  { value: 3, label: '优惠票' },
  { value: 4, label: '联票' }
]
function typeLabel(t) {
  return (typeOptions.find((x) => x.value === t) || {}).label || ('#' + t)
}

// 景区下拉 + 名称映射
const spotOptions = ref([])
const spotMap = reactive({})
async function loadSpots() {
  const data = await pageScenic({ page: 1, size: 1000 })
  spotOptions.value = data.list
  data.list.forEach((s) => { spotMap[s.id] = s.spotName })
}

const dialogVisible = ref(false)
const formRef = ref()
const form = reactive({
  id: null, spotId: null, productName: '', productType: 1, facePrice: null,
  validDays: 1, refundPolicyText: '', description: '', status: 0
})

const rules = {
  spotId: [{ required: true, message: '请选择景区', trigger: 'change' }],
  productName: [{ required: true, message: '请输入产品名称', trigger: 'blur' }],
  productType: [{ required: true, message: '请选择票种', trigger: 'change' }],
  facePrice: [{ required: true, message: '请输入票面价', trigger: 'blur' }]
}

async function load() {
  loading.value = true
  try {
    const data = await pageProduct(query)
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

function openAdd() {
  Object.assign(form, {
    id: null, spotId: null, productName: '', productType: 1, facePrice: null,
    validDays: 1, refundPolicyText: '', description: '', status: 0
  })
  dialogVisible.value = true
}

function openEdit(row) {
  Object.assign(form, {
    id: row.id, spotId: row.spotId, productName: row.productName, productType: row.productType,
    facePrice: row.facePrice, validDays: row.validDays, refundPolicyText: row.refundPolicyText,
    description: row.description, status: row.status
  })
  dialogVisible.value = true
}

async function submit() {
  await formRef.value.validate()
  submitting.value = true
  try {
    const payload = { ...form, facePrice: Number(form.facePrice), validDays: Number(form.validDays) }
    if (form.id) {
      await updateProduct(payload)
      ElMessage.success('已更新')
    } else {
      await saveProduct(payload)
      ElMessage.success('已新增(下架)')
    }
    dialogVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

async function toggleStatus(row) {
  const next = row.status === 1 ? 0 : 1
  try {
    await changeProductStatus(row.id, next)
    ElMessage.success(next === 1 ? '已上架' : '已下架')
    load()
  } catch (e) {
    // 后端会拦截: 上架需先生成≥30天库存计划
  }
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除产品「${row.productName}」? 已产生订单的产品不可删除, 仅可下架。`, '提示', { type: 'warning' })
  await deleteProduct(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(() => {
  loadSpots()
  load()
})
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
.hint { color: #e6a23c; font-size: 12px; margin-left: 8px; }
</style>
