import request from '@/utils/request'

export function fetchExamAnalysis(examId) {
  return request.get(`/analysis/exams/${examId}`)
}

export function fetchClassAnalysis() {
  return request.get('/analysis/classes')
}

export function fetchClassTrend(classId) {
  return request.get(`/analysis/classes/${classId}/trend`)
}
