import request from '@/utils/request'

// 票码与核销(M3) — 后端前缀 /api/ticket
// 票码分页(数据权限: 渠道仅见自己售出的票)
export function pageTicket(params) {
  return request.get('/ticket/page', { params })
}

// 核销(仅运营): 返回票码对象; 已核销/作废/未到游玩日会被后端拒绝
export function verifyTicket(ticketCode) {
  return request.post('/ticket/verify', { ticketCode })
}
