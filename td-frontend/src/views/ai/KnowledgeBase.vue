<template>
  <div class="kb">
    <el-card>
      <div class="toolbar">
        <el-upload
          class="upload"
          accept=".txt,.pdf,.docx"
          :show-file-list="false"
          :http-request="handleUpload"
          :before-upload="beforeUpload"
        >
          <el-button type="primary" :loading="uploading">
            <el-icon><Upload /></el-icon> 上传政策文档
          </el-button>
        </el-upload>
        <span class="tip">支持 txt / pdf / docx，单文件 ≤ 10MB，上传后自动向量化入库</span>

        <el-select v-model="query.docType" placeholder="文档类型" clearable style="width: 140px" @change="load">
          <el-option label="全部类型" :value="null" />
          <el-option label="票务政策" :value="1" />
          <el-option label="退改规则" :value="2" />
          <el-option label="常见问题" :value="3" />
        </el-select>
        <el-select v-model="query.status" placeholder="状态" clearable style="width: 130px" @change="load">
          <el-option label="全部状态" :value="null" />
          <el-option label="解析中" :value="0" />
          <el-option label="已启用" :value="1" />
          <el-option label="已停用" :value="2" />
          <el-option label="解析失败" :value="3" />
        </el-select>
        <el-button @click="load">刷新</el-button>
      </div>

      <el-table :data="list" v-loading="loading" border stripe>
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="docTitle" label="标题" min-width="180" show-overflow-tooltip />
        <el-table-column label="类型" width="110">
          <template #default="{ row }">
            <el-tag size="small">{{ docTypeText(row.docType) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="fileName" label="文件名" min-width="160" show-overflow-tooltip />
        <el-table-column label="大小" width="100">
          <template #default="{ row }">{{ formatSize(row.fileSize) }}</template>
        </el-table-column>
        <el-table-column prop="chunkCount" label="知识块" width="90" align="center" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType(row.status)" size="small">{{ statusText(row.status) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="创建时间" width="170" />
        <el-table-column label="操作" width="240" fixed="right">
          <template #default="{ row }">
            <el-button
              v-if="row.status === 1"
              link type="warning" @click="toggle(row, 2)"
            >停用</el-button>
            <el-button
              v-else-if="row.status === 2"
              link type="success" @click="toggle(row, 1)"
            >启用</el-button>
            <el-button v-else link type="info" disabled>处理中</el-button>
            <el-button link type="primary" @click="reindex(row)" :loading="row._reindexing">重建索引</el-button>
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
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pagePolicy, uploadPolicy, setPolicyStatus, deletePolicy, reindexPolicy } from '@/api/ai'

const loading = ref(false)
const uploading = ref(false)
const list = ref([])
const total = ref(0)
const query = reactive({ docType: null, status: null, page: 1, size: 10 })

const docTypeText = (t) => ({ 1: '票务政策', 2: '退改规则', 3: '常见问题' }[t] || '其他')
const statusText = (s) => ({ 0: '解析中', 1: '已启用', 2: '已停用', 3: '解析失败' }[s] || '未知')
const statusType = (s) => ({ 0: 'warning', 1: 'success', 2: 'info', 3: 'danger' }[s] || 'info')
const formatSize = (b) => {
  if (!b && b !== 0) return '-'
  return b < 1024 ? b + ' B' : (b / 1024).toFixed(1) + ' KB'
}

async function load() {
  loading.value = true
  try {
    const res = await pagePolicy({
      docType: query.docType,
      status: query.status,
      page: query.page,
      size: query.size
    })
    list.value = res.list || []
    total.value = res.total || 0
  } catch (e) {
    // 拦截器已 toast
  } finally {
    loading.value = false
  }
}

function onPage(p) {
  query.page = p
  load()
}

function beforeUpload(file) {
  const okExt = /\.(txt|pdf|docx)$/i.test(file.name)
  if (!okExt) {
    ElMessage.error('仅支持 txt / pdf / docx 格式')
    return false
  }
  if (file.size > 10 * 1024 * 1024) {
    ElMessage.error('文件大小不能超过 10MB')
    return false
  }
  return true
}

async function handleUpload(options) {
  uploading.value = true
  try {
    const form = new FormData()
    form.append('file', options.file)
    const res = await uploadPolicy(form)
    ElMessage.success('上传成功，已开始向量化（解析中状态可稍后刷新查看）')
    options.onSuccess(res)
    query.page = 1
    await load()
  } catch (e) {
    options.onError(e)
  } finally {
    uploading.value = false
  }
}

async function toggle(row, status) {
  try {
    await setPolicyStatus(row.id, status)
    ElMessage.success(status === 1 ? '已启用' : '已停用')
    load()
  } catch (e) { /* toast by interceptor */ }
}

async function reindex(row) {
  row._reindexing = true
  try {
    await reindexPolicy(row.id)
    ElMessage.success('已提交重建索引')
    load()
  } catch (e) { /* toast */ }
  finally {
    row._reindexing = false
  }
}

async function remove(row) {
  await ElMessageBox.confirm(`确认删除文档「${row.docTitle}」？将从知识库中移除。`, '提示', { type: 'warning' })
  await deletePolicy(row.id)
  ElMessage.success('已删除')
  load()
}

onMounted(load)
</script>

<style scoped>
.kb { padding: 8px; }
.toolbar { display: flex; align-items: center; flex-wrap: wrap; gap: 12px; margin-bottom: 14px; }
.tip { color: #909399; font-size: 12px; }
.pager { margin-top: 14px; justify-content: flex-end; display: flex; }
</style>
