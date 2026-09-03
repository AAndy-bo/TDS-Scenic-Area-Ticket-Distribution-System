import request from '@/utils/request'

// 库存中心(M2) — 后端前缀 /api/stock
// 生成库存计划
export function generateStockPlan(data) {
  return request.post('/stock/plan', data)
}

// 手动调整某日总库存
export function adjustStock(data) {
  return request.put('/stock/adjust', data)
}

// 锁定(下单占用)
export function reserveStock(data) {
  return request.post('/stock/reserve', data)
}

// 释放锁定(取消/退款)
export function releaseStock(data) {
  return request.post('/stock/release', data)
}

// 日历库存(某月每日 total/locked/sold)
export function calendarStock(params) {
  return request.get('/stock/calendar', { params })
}

// 变更流水
export function pageStockLog(params) {
  return request.get('/stock/log/page', { params })
}

// 每日快照
export function pageStockSnapshot(params) {
  return request.get('/stock/snapshot/page', { params })
}
