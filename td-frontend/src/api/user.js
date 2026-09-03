import request from '@/utils/request'

// 认证 & 用户管理(M1)
export function login(data) {
  return request.post('/auth/login', data)
}

export function me() {
  return request.get('/auth/me')
}

export function logout() {
  return request.post('/auth/logout')
}

export function changePassword(data) {
  return request.put('/auth/password', data)
}

export function pageUsers(params) {
  return request.get('/user/page', { params })
}

export function saveUser(data) {
  return request.post('/user', data)
}

export function updateUser(data) {
  return request.put('/user', data)
}

export function deleteUser(id) {
  return request.delete('/user/' + id)
}

export function changeUserStatus(id, status) {
  return request.put('/user/' + id + '/status', null, { params: { status } })
}

export function resetUserPassword(id) {
  return request.put('/user/' + id + '/reset-password')
}
