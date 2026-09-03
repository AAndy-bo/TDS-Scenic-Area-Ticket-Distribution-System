import request from '@/utils/request'

// 渠道商管理(M2) — 后端前缀 /api/channel
export function pageChannel(params) {
  return request.get('/channel/page', { params })
}

export function getChannel(id) {
  return request.get('/channel/' + id)
}

export function saveChannel(data) {
  return request.post('/channel', data)
}

export function updateChannel(id, data) {
  return request.put('/channel/' + id, data)
}

// 入驻审核(ADMIN): 通过自动建渠道账号; 驳回需理由
export function auditChannel(id, data) {
  return request.put('/channel/' + id + '/audit', data)
}

export function changeChannelStatus(id, status) {
  return request.put('/channel/' + id + '/status', null, { params: { status } })
}
