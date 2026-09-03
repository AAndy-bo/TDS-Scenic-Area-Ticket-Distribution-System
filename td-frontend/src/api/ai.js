import request from '@/utils/request'

// =====================================================================
// AI 智能模块(M5)接口封装
// 后端基址见 request.js(baseURL='/api'), 以下路径均为相对 /api 的路径
//
// 注意: 响应拦截器在 code===200 时直接返回 Result.data(业务载荷本身),
// 因此页面调用后拿到的就是 data 本体(如 res.list / res.total / res.taskId),
// 不要再包一层 res.data.*。Blob 下载分支返回 { blob, headers }。
// =====================================================================

// --------------------------- 政策知识库(后端 /api/policy/*) ---------------------------
// 分页列表(可按 docType / status 过滤)
export function pagePolicy(params) {
  return request.get('/policy/page', { params })
}

// 上传政策文档(multipart, txt/pdf/docx, ≤10MB)
export function uploadPolicy(formData) {
  return request.post('/policy/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

// 启用(1) / 停用(2) 文档
export function setPolicyStatus(id, status) {
  return request.put('/policy/' + id + '/status', { status })
}

// 逻辑删除文档(同步移除向量库)
export function deletePolicy(id) {
  return request.delete('/policy/' + id)
}

// 重新解析并向量化
export function reindexPolicy(id) {
  return request.post('/policy/' + id + '/reindex')
}

// --------------------------- 智能客服(后端 /api/ai/chat*) ---------------------------
// 发送消息(sessionNo 为空则新建会话); 返回 { sessionId, sessionNo, answer, sources, degraded }
export function aiChat(data) {
  return request.post('/ai/chat', data)
}

// 我的会话列表
export function listChatSessions() {
  return request.get('/ai/chat/sessions')
}

// 某会话的历史消息
export function chatMessages(sessionNo) {
  return request.get('/ai/chat/' + sessionNo + '/messages')
}

// --------------------------- 智能问数 NL2SQL(后端 /api/ai/query*) ---------------------------
// 自然语言问数; 返回 { sql, valid, rowCount, answer, costMs, errorMsg, ... }
export function aiQuery(data) {
  return request.post('/ai/query', data)
}

// 问数历史(本人)
export function pageQueryLog(params) {
  return request.get('/ai/query/page', { params })
}

// --------------------------- AI 报告(后端 /api/ai/report*) ---------------------------
// 生成分析报告(异步), 返回 { taskId }
export function generateReport(data) {
  return request.post('/ai/report/generate', data)
}

// 报告详情(轮询状态, status: 0生成中 1完成 2失败)
export function getReport(id) {
  return request.get('/ai/report/' + id)
}

// 报告分页列表
export function pageReport(params) {
  return request.get('/ai/report/page', { params })
}
