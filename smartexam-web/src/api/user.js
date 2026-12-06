import request from '@/utils/request'

export function fetchUsers(params) {
  return request.get('/users', { params })
}

export function fetchUserOptions(role) {
  return request.get('/users/options', { params: { role } })
}

export function createUser(data) {
  return request.post('/users', data)
}

export function updateUser(id, data) {
  return request.put(`/users/${id}`, data)
}

export function deleteUser(id) {
  return request.delete(`/users/${id}`)
}

export function resetPassword(id) {
  return request.post(`/users/${id}/reset-password`)
}
