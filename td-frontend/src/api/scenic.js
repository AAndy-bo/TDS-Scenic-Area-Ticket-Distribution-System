import request from '@/utils/request'

// 景区管理(M2) — 后端前缀 /api/spot
export function pageScenic(params) {
  return request.get('/spot/page', { params })
}

export function getScenic(id) {
  return request.get('/spot/' + id)
}

export function saveScenic(data) {
  return request.post('/spot', data)
}

export function updateScenic(data) {
  return request.put('/spot', data)
}

export function deleteScenic(id) {
  return request.delete('/spot/' + id)
}
