import request from './request'

export function loginApi(payload) {
  return request.post('/auth/login', payload)
}

export function registerApi(payload) {
  return request.post('/auth/register', payload)
}

export function getMeApi() {
  return request.get('/auth/me')
}

export function updateProfileApi(payload) {
  return request.put('/auth/profile', payload)
}

export function updateCredentialsApi(payload) {
  return request.put('/auth/credentials', payload)
}

export function sendResetCodeApi(payload) {
  return request.post('/auth/forgot-password/code', payload)
}

export function resetPasswordApi(payload) {
  return request.post('/auth/forgot-password/reset', payload)
}
