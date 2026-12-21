import request from './request'

export function listSessionsApi() {
  return request.get('/sessions')
}

export function createSessionApi(payload = {}) {
  return request.post('/sessions', payload)
}

export function switchSessionRoleApi(sessionId, roleId) {
  return request.put(`/sessions/${sessionId}/role`, { roleId })
}

export function deleteSessionApi(sessionId) {
  return request.delete(`/sessions/${sessionId}`)
}

export function listSessionMessagesApi(sessionId) {
  return request.get(`/sessions/${sessionId}/messages`)
}
