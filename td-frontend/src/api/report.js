import request from '@/utils/request'

// 统计报表(规格书 6.3.7 —— 后端路径 /api/report/*)
// 权限: dashboard 对所有登录角色开放(内容按角色过滤); 其余仅 ADMIN/OPERATOR

/** 首页看板: 今日/本月销售额、订单数、核销率、待办事项、近30日趋势 */
export function dashboard() {
  return request.get('/report/dashboard')
}

/** 销售趋势: granularity = day | week | month */
export function salesTrend(params) {
  return request.get('/report/sales-trend', { params })
}

/** 产品销量/销售额排行 */
export function productRank(params) {
  return request.get('/report/product-rank', { params })
}

/** 渠道销售占比 */
export function channelShare(params) {
  return request.get('/report/channel-share', { params })
}

/** 核销率趋势(按游玩日期归集) */
export function verifyRate(params) {
  return request.get('/report/verify-rate', { params })
}

/** 导出销售明细 CSV(后端带 BOM, Excel 直开不乱码) */
export function exportSalesCsv(params) {
  return request.get('/report/export/sales', { params, responseType: 'blob' })
}
