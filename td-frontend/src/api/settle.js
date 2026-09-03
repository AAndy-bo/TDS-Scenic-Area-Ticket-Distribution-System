import request from '@/utils/request'

// 结算对账(M3) — 后端前缀 /api/settle

// 结算单分页(数据权限: 渠道仅见自己)
export function pageSettleBill(params) {
  return request.get('/settle/bill/page', { params })
}

// 结算单详情: { bill, details }
export function getSettleBill(id) {
  return request.get('/settle/bill/' + id)
}

// 渠道确认结算单
export function confirmSettleBill(id) {
  return request.put('/settle/bill/' + id + '/confirm')
}

// 运营调整金额: data = { amount, remark }
export function adjustSettleBill(id, data) {
  return request.post('/settle/bill/' + id + '/adjust', data)
}

// 登记回款: data = { billId, amount, payWay, payNo }
export function addSettlePayment(data) {
  return request.post('/settle/payment', data)
}

// 回款流水(运营)
export function pageSettlePayment(params) {
  return request.get('/settle/payment/page', { params })
}
