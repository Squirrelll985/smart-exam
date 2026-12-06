import request from '@/utils/request'

export function fetchPapers(params) {
  return request.get('/papers', { params })
}

export function fetchPaper(id) {
  return request.get(`/papers/${id}`)
}

export function createPaper(data) {
  return request.post('/papers', data)
}

export function autoCreatePaper(data) {
  return request.post('/papers/auto', data)
}

export function deletePaper(id) {
  return request.delete(`/papers/${id}`)
}
