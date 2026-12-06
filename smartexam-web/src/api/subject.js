import request from '@/utils/request'

export function fetchSubjects() {
  return request.get('/subjects')
}

export function fetchKnowledgePoints(subjectId) {
  return request.get(`/subjects/${subjectId}/knowledge-points`)
}

/* 接口文档未定义知识点写操作，以下为约定式补充接口 */
export function createKnowledgePoint(subjectId, data) {
  return request.post(`/subjects/${subjectId}/knowledge-points`, data)
}

export function updateKnowledgePoint(id, data) {
  return request.put(`/knowledge-points/${id}`, data)
}

export function deleteKnowledgePoint(id) {
  return request.delete(`/knowledge-points/${id}`)
}
