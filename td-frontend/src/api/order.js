import request from '@/utils/request'

// 分销订单(M3) — 后端前缀 /api/order
// 下单(仅渠道商)
export function createOrder(data) {
  return request.post('/order/create', data)
}

// 订单分页(数据权限: 渠道仅见自己)
export function pageOrder(params) {
  return request.get('/order/page', { params })
}

// 订单详情: { order, items, tickets, payments }
export function getOrder(id) {
  return request.get('/order/' + id)
}

// 模拟支付(幂等) -> 返回票码数组
export function payOrder(id) {
  return request.post('/order/' + id + '/pay')
}

// 取消(仅待支付)
export function cancelOrder(id) {
  return request.put('/order/' + id + '/cancel')
}

// 申请退款(渠道)
export function applyRefund(id, reason) {
  return request.post('/order/' + id + '/refund', { reason })
}

// 退款审核(运营): data = { approved, reason }
export function auditRefund(id, data) {
  return request.put('/order/' + id + '/refund/audit', data)
}
