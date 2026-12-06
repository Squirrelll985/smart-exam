import request from '@/utils/request'

export function fetchDashboardStats() {
  return request.get('/dashboard/stats')
}

export function fetchNotices() {
  return request.get('/notices')
}

export function createNotice(data) {
  return request.post('/notices', data)
}

export function deleteNotice(id) {
  return request.delete(`/notices/${id}`)
}

export function fetchLogs(params) {
  return request.get('/logs', { params })
}
