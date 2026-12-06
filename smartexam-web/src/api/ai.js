import request from '@/utils/request'

export function fetchAiStatus() {
  return request.get('/ai/status')
}

export function chatWithAi(data) {
  return request.post('/ai/chat', data)
}

export function fetchAiHistory(sessionId) {
  return request.get('/ai/history', { params: { sessionId } })
}
