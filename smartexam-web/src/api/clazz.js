import request from '@/utils/request'

export function fetchClasses() {
  return request.get('/classes')
}

export function createClass(data) {
  return request.post('/classes', data)
}

export function updateClass(id, data) {
  return request.put(`/classes/${id}`, data)
}

export function deleteClass(id) {
  return request.delete(`/classes/${id}`)
}

export function fetchClassStudents(id) {
  return request.get(`/classes/${id}/students`)
}

export function addClassStudents(id, studentIds) {
  return request.post(`/classes/${id}/students`, { studentIds })
}

export function removeClassStudent(id, studentId) {
  return request.delete(`/classes/${id}/students/${studentId}`)
}
