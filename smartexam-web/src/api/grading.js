import request from '@/utils/request'

export function fetchPendingRecords(params) {
  return request.get('/grading/pending', { params })
}

export function fetchGradingRecord(recordId) {
  return request.get(`/grading/records/${recordId}`)
}

export function gradeAnswer(answerId, data) {
  return request.post(`/grading/answers/${answerId}`, data)
}

export function aiSuggestScore(answerId) {
  return request.post(`/grading/ai-suggest/${answerId}`)
}

export function finishGradingRecord(recordId) {
  return request.post(`/grading/records/${recordId}/finish`)
}

export function autoGradeExam(examId) {
  return request.post(`/grading/exams/${examId}/auto-grade`)
}
