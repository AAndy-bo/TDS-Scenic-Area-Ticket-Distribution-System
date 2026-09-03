<template>
  <div class="channel-manage">
    <el-card>
      <div class="toolbar">
        <el-input v-model="query.keyword" placeholder="渠道商名称/联系人" clearable style="width: 200px" @keyup.enter="load" />
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 120px">
          <el-option label="待审核" :value="0" />
          <el-option label="正常" :value="1" />
          <el-option label="驳回" :value="2" />
          <el-option label="冻结" :value="3" />
        </el-select>
        <el-button type="primary" @click="load">查询</el-button>
        <el-button type="success" @click="openAdd">新增渠道商</el-button>
      </div>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="channelName" label="渠道商" min-width="140" />
        <el-table-column prop="contactName" label="联系人" width="100" />
        <el-table-column prop="contactPhone" label="联系电话" width="130" />
        <el-table-column prop="licenseNo" label="执照号" width="140" show-overflow-tooltip />
        <el-table-column label="结算" width="80">
          <template #default="{ row }">{{ row.settleType === 1 ? '预付' : '月结' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="90">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)">{{ statusLabel(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="rejectReason" label="驳回理由" min-width="120" show-overflow-tooltip />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button v-if="row.status === 0 && isAdmin" link type="primary" @click="openAudit(row)">审核</el-button>
            <el-button v-if="row.status === 1 && isAdmin" link type="warning" @click="setStatus(row, 3)">冻结</el-button>
            <el-button v-if="row.status === 3 && isAdmin" link type="success" @click="setStatus(row, 1)">启用</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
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

    <!-- 新增/编辑 -->
    <el-dialog v-model="dialogVisible" :title="form.id ? '编辑渠道商' : '新增渠道商'" width="480px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="渠道商名称" prop="channelName">
          <el-input v-model="form.channelName" />
        </el-form-item>
        <el-form-item label="联系人" prop="contactName">
          <el-input v-model="form.contactName" />
        </el-form-item>
        <el-form-item label="联系电话" prop="contactPhone">
          <el-input v-model="form.contactPhone" />
        </el-form-item>
        <el-form-item label="营业执照号">
          <el-input v-model="form.licenseNo" />
        </el-form-item>
        <el-form-item label="结算方式">
          <el-select v-model="form.settleType" style="width: 100%">
            <el-option label="预付" :value="1" />
            <el-option label="月结" :value="2" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 审核 -->
    <el-dialog v-model="auditVisible" :title="'审核渠道商 #' + auditForm.id" width="440px">
      <el-form :model="auditForm" label-width="90px">
        <el-form-item label="审核结果">
          <el-radio-group v-model="auditForm.approved">
            <el-radio :value="true">通过</el-radio>
            <el-radio :value="false">驳回</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="驳回理由" v-if="!auditForm.approved">
          <el-input v-model="auditForm.rejectReason" type="textarea" :rows="3" placeholder="驳回时必填" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="auditVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitAudit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pageChannel, saveChannel, updateChannel, auditChannel, changeChannelStatus } from '@/api/channel'
import { useAuthStore } from '@/store/auth'

const auth = useAuthStore()
const isAdmin = computed(() => (auth.roles || []).includes('ADMIN'))

const loading = ref(false)
const submitting = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ keyword: '', status: null, page: 1, size: 10 })

function statusLabel(s) {
  return ['待审核', '正常', '驳回', '冻结'][s] || ('#' + s)
}
function statusTag(s) {
  return ['warning', 'success', 'danger', 'info'][s] || 'info'
}

async function load() {
  loading.value = true
  try {
    const data = await pageChannel(query)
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

// 新增/编辑
const dialogVisible = ref(false)
const formRef = ref()
const form = reactive({
  id: null, channelName: '', contactName: '', contactPhone: '', licenseNo: '', settleType: 1
})
const rules = {
  channelName: [{ required: true, message: '请输入渠道商名称', trigger: 'blur' }],
  contactName: [{ required: true, message: '请输入联系人', trigger: 'blur' }],
  contactPhone: [{ required: true, message: '请输入联系电话', trigger: 'blur' }]
}

function openAdd() {
  Object.assign(form, { id: null, channelName: '', contactName: '', contactPhone: '', licenseNo: '', settleType: 1 })
  dialogVisible.value = true
}
function openEdit(row) {
  Object.assign(form, {
    id: row.id, channelName: row.channelName, contactName: row.contactName,
    contactPhone: row.contactPhone, licenseNo: row.licenseNo, settleType: row.settleType
  })
  dialogVisible.value = true
}
async function submit() {
  await formRef.value.validate()
  submitting.value = true
  try {
    if (form.id) {
      await updateChannel(form.id, form)
      ElMessage.success('已更新')
    } else {
      await saveChannel(form)
      ElMessage.success('已新增(待审核)')
    }
    dialogVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

// 审核
const auditVisible = ref(false)
const auditForm = reactive({ id: null, approved: true, rejectReason: '' })
function openAudit(row) {
  Object.assign(auditForm, { id: row.id, approved: true, rejectReason: '' })
  auditVisible.value = true
}
async function submitAudit() {
  if (!auditForm.approved && !auditForm.rejectReason) {
    ElMessage.warning('驳回时请填写理由')
    return
  }
  submitting.value = true
  try {
    await auditChannel(auditForm.id, { approved: auditForm.approved, rejectReason: auditForm.rejectReason })
    if (auditForm.approved) {
      ElMessage.success(`审核通过, 已自动创建渠道商账号(用户名 ch${auditForm.id}, 初始密码=手机号后6位)`)
    } else {
      ElMessage.success('已驳回')
    }
    auditVisible.value = false
    load()
  } finally {
    submitting.value = false
  }
}

async function setStatus(row, next) {
  const tip = next === 3 ? '确认冻结该渠道商?' : '确认启用该渠道商?'
  await ElMessageBox.confirm(tip, '提示', { type: 'warning' })
  await changeChannelStatus(row.id, next)
  ElMessage.success('已更新')
  load()
}

onMounted(load)
</script>

<style scoped>
.toolbar { display: flex; gap: 10px; margin-bottom: 14px; flex-wrap: wrap; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
</style>
