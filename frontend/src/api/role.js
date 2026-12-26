import request from './request'

export function listRolesApi() {
  return request.get('/roles')
}

export function createRoleApi(payload) {
  return request.post('/roles', payload)
}

export function updateRoleApi(id, payload) {
  return request.put(`/roles/${id}`, payload)
}

export function deleteRoleApi(id) {
  return request.delete(`/roles/${id}`)
}
