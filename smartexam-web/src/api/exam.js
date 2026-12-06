import request from '@/utils/request'

export function fetchExams(params) {
  return request.get('/exams', { params })
}

export function fetchExam(id) {
  return request.get(`/exams/${id}`)
}

export function createExam(data) {
  return request.post('/exams', data)
}

export function updateExam(id, data) {
  return request.put(`/exams/${id}`, data)
}

export function deleteExam(id) {
  return request.delete(`/exams/${id}`)
}

export function publishExam(id) {
  return request.post(`/exams/${id}/publish`)
}

export function finishExam(id) {
  return request.post(`/exams/${id}/finish`)
}

export function fetchExamRecords(id) {
  return request.get(`/exams/${id}/records`)
}

export function fetchStudentExams() {
  return request.get('/exams/student/list')
}

export function startExam(id) {
  return request.post(`/exams/${id}/start`)
}

export function fetchRecord(recordId) {
  return request.get(`/records/${recordId}`)
}

export function saveRecord(recordId, answers, silent = false) {
  return request.put(`/records/${recordId}/save`, { answers }, { silent })
}

export function reportSwitch(recordId) {
  return request.post(`/records/${recordId}/switch`, null, { silent: true })
}

export function submitRecord(recordId) {
  return request.post(`/records/${recordId}/submit`)
}

export function fetchMyRecords(params) {
  return request.get('/records/my', { params })
}

export function fetchRecordReport(recordId) {
  return request.get(`/records/${recordId}/report`)
}
