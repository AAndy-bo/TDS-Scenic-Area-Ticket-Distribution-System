import request from '@/utils/request'

// 门票产品(M2) — 后端前缀 /api/product
export function pageProduct(params) {
  return request.get('/product/page', { params })
}

export function listProduct(params) {
  return request.get('/product/list', { params })
}

export function getProduct(id) {
  return request.get('/product/' + id)
}

export function saveProduct(data) {
  return request.post('/product', data)
}

export function updateProduct(data) {
  return request.put('/product', data)
}

export function changeProductStatus(id, status) {
  return request.put('/product/' + id + '/status', null, { params: { status } })
}

export function deleteProduct(id) {
  return request.delete('/product/' + id)
}
