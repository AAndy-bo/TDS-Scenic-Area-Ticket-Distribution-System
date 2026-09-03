import request from '@/utils/request'

// 渠道分销价(M2) — 后端前缀 /api/price
export function pagePrice(params) {
  return request.get('/price/page', { params })
}

export function savePrice(data) {
  return request.post('/price', data)
}

export function changePriceStatus(id, status) {
  return request.put('/price/' + id + '/status', null, { params: { status } })
}

export function updatePrice(data) {
  return request.put('/price/' + data.id, data)
}
