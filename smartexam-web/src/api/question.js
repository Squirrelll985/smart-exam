import request from '@/utils/request'

export function fetchQuestions(params) {
  return request.get('/questions', { params })
}

export function fetchQuestion(id) {
  return request.get(`/questions/${id}`)
}

export function createQuestion(data) {
  return request.post('/questions', data)
}

export function updateQuestion(id, data) {
  return request.put(`/questions/${id}`, data)
}

export function deleteQuestion(id) {
  return request.delete(`/questions/${id}`)
}

export function batchDeleteQuestions(ids) {
  return request.post('/questions/batch-delete', { ids })
}

export function importQuestions(file) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post('/questions/import', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export function exportQuestions(subjectId) {
  return request.get('/questions/export', {
    params: { subjectId },
    responseType: 'blob'
  })
}

export function aiGenerateQuestions(data) {
  return request.post('/questions/ai-generate', data)
}

export function aiSaveQuestions(data) {
  return request.post('/questions/ai-save', data)
}

export function findSimilarQuestions(data) {
  return request.post('/questions/similar', data)
}
