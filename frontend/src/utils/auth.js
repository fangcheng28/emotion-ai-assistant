const TOKEN_KEY = 'emotion_ai_token'
const USER_KEY = 'emotion_ai_user'
const LAST_USERNAME_KEY = 'emotion_ai_last_username'

export function getToken() {
  return localStorage.getItem(TOKEN_KEY) || ''
}

export function setToken(token) {
  localStorage.setItem(TOKEN_KEY, token)
}

export function getStoredUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return null
  }
}

export function setStoredUser(user) {
  localStorage.setItem(USER_KEY, JSON.stringify(user))
  if (user?.username) {
    setLastUsername(user.username)
  }
}

export function getLastUsername() {
  return localStorage.getItem(LAST_USERNAME_KEY) || ''
}

export function setLastUsername(username) {
  if (username) {
    localStorage.setItem(LAST_USERNAME_KEY, username)
  }
}

export function clearAuth() {
  localStorage.removeItem(TOKEN_KEY)
  localStorage.removeItem(USER_KEY)
}
