<template>
  <div class="auth-page">
    <div class="auth-glow glow-1"></div>
    <div class="auth-glow glow-2"></div>

    <!-- 顶部居中验证码弹窗（约 6 秒自动消失） -->
    <transition name="code-banner">
      <div v-if="codePopupVisible" class="code-popup">
        <span class="code-popup-label">验证码</span>
        <strong class="code-popup-value">{{ latestCode }}</strong>
        <span class="code-popup-hint">10分钟内有效 · 区分大小写</span>
        <button type="button" class="code-popup-close" title="关闭" @click="closeCodePopup">×</button>
      </div>
    </transition>

    <div class="auth-card">
      <div class="brand">
        <div class="brand-badge">☀️</div>
        <h1>心晴小筑</h1>
        <p>懂你情绪、陪你慢慢聊天的 AI 情感伙伴</p>
      </div>

      <el-tabs v-if="!showForgot" v-model="activeTab" stretch class="auth-tabs">
        <el-tab-pane label="登录" name="login">
          <el-form
            ref="loginFormRef"
            :model="loginForm"
            :rules="loginRules"
            label-position="top"
            @keyup.enter="handleLogin"
          >
            <el-form-item label="用户名" prop="username">
              <el-input
                v-model="loginForm.username"
                placeholder="请输入用户名"
                size="large"
                prefix-icon="User"
              />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="loginForm.password"
                type="password"
                show-password
                placeholder="请输入密码"
                size="large"
                prefix-icon="Lock"
              />
            </el-form-item>
            <div class="login-extra-row">
              <button type="button" class="forgot-link" @click="goToForgotTab">
                忘记密码？
              </button>
            </div>
            <el-button
              type="primary"
              size="large"
              class="submit-btn"
              :loading="submitting"
              @click="handleLogin"
            >
              开启温暖对话
            </el-button>
          </el-form>
        </el-tab-pane>

        <el-tab-pane label="注册" name="register">
          <el-form
            ref="registerFormRef"
            :model="registerForm"
            :rules="registerRules"
            label-position="top"
            @keyup.enter="handleRegister"
          >
            <el-form-item label="用户名" prop="username">
              <el-input
                v-model="registerForm.username"
                placeholder="3~30 位字母、数字或下划线"
                size="large"
                prefix-icon="User"
              />
            </el-form-item>
            <el-form-item label="昵称" prop="nickname">
              <el-input
                v-model="registerForm.nickname"
                placeholder="希望 AI 怎么称呼你"
                size="large"
                prefix-icon="Sunny"
              />
            </el-form-item>
            <el-form-item label="密码" prop="password">
              <el-input
                v-model="registerForm.password"
                type="password"
                show-password
                placeholder="至少 6 位密码"
                size="large"
                prefix-icon="Lock"
              />
            </el-form-item>
            <el-button
              type="primary"
              size="large"
              class="submit-btn"
              :loading="submitting"
              @click="handleRegister"
            >
              注册并进入
            </el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>

      <div v-else class="forgot-view">
        <div class="forgot-header">
          <button type="button" class="back-login-btn" @click="backToLogin">
            ← 返回登录
          </button>
          <h2>找回密码</h2>
        </div>

        <el-form
          ref="forgotFormRef"
          :model="forgotForm"
          :rules="forgotRules"
          label-position="top"
          @keyup.enter="handleResetPassword"
        >
          <el-form-item label="用户名" prop="username">
            <el-input
              v-model="forgotForm.username"
              placeholder="请输入需要找回密码的用户名"
              size="large"
              prefix-icon="User"
            />
          </el-form-item>
          <el-form-item label="新密码" prop="newPassword">
            <el-input
              v-model="forgotForm.newPassword"
              type="password"
              show-password
              placeholder="请输入 6~30 位新密码"
              size="large"
              prefix-icon="Lock"
            />
          </el-form-item>
          <el-form-item label="再次输入新密码" prop="confirmPassword">
            <el-input
              v-model="forgotForm.confirmPassword"
              type="password"
              show-password
              placeholder="请再次输入新密码"
              size="large"
              prefix-icon="Lock"
            />
          </el-form-item>
          <el-form-item label="验证码" prop="code">
            <div class="code-input-row">
              <el-input
                v-model="forgotForm.code"
                maxlength="6"
                placeholder="请输入 6 位验证码（区分大小写）"
                size="large"
                prefix-icon="Key"
              />
              <el-button
                type="primary"
                plain
                size="large"
                class="get-code-btn"
                :loading="sendingCode"
                :disabled="cooldown > 0 || sendingCode"
                @click="handleSendCode"
              >
                {{ cooldown > 0 ? `${cooldown}s 后重试` : '获取' }}
              </el-button>
            </div>
          </el-form-item>
          <el-button
            type="primary"
            size="large"
            class="submit-btn"
            :loading="submitting"
            @click="handleResetPassword"
          >
            重置密码
          </el-button>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onBeforeUnmount, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { loginApi, registerApi, resetPasswordApi, sendResetCodeApi } from '@/api/auth'
import { getLastUsername, setLastUsername, setStoredUser, setToken } from '@/utils/auth'

const router = useRouter()
const activeTab = ref('login')
const showForgot = ref(false)
const submitting = ref(false)
const sendingCode = ref(false)
const cooldown = ref(0)
const latestCode = ref('')
const codePopupVisible = ref(false)
const loginFormRef = ref(null)
const registerFormRef = ref(null)
const forgotFormRef = ref(null)

let cooldownTimer = null
let codePopupTimer = null

const loginForm = reactive({
  username: getLastUsername(),
  password: ''
})

const registerForm = reactive({
  username: '',
  nickname: '',
  password: ''
})

const forgotForm = reactive({
  username: getLastUsername(),
  newPassword: '',
  confirmPassword: '',
  code: ''
})

const loginRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const registerRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 30, message: '用户名长度需在 3~30 个字符', trigger: 'blur' }
  ],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 30, message: '密码长度需在 6~30 个字符', trigger: 'blur' }
  ]
}

const forgotRules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 30, message: '新密码长度需在 6~30 个字符', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== forgotForm.newPassword) {
          callback(new Error('两次输入的新密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ],
  code: [
    { required: true, message: '请输入验证码', trigger: 'blur' },
    {
      pattern: /^[A-Za-z0-9]{6}$/,
      message: '验证码为 6 位大小写字母或数字',
      trigger: 'blur'
    }
  ]
}

onBeforeUnmount(() => {
  if (cooldownTimer) clearInterval(cooldownTimer)
  if (codePopupTimer) clearTimeout(codePopupTimer)
})

function goToForgotTab() {
  if (loginForm.username && !forgotForm.username) {
    forgotForm.username = loginForm.username
  }
  showForgot.value = true
}

function backToLogin() {
  showForgot.value = false
  activeTab.value = 'login'
}

function showCodePopup(code) {
  latestCode.value = code
  codePopupVisible.value = true
  if (codePopupTimer) clearTimeout(codePopupTimer)
  codePopupTimer = setTimeout(() => {
    codePopupVisible.value = false
  }, 6000)
}

function closeCodePopup() {
  codePopupVisible.value = false
  if (codePopupTimer) {
    clearTimeout(codePopupTimer)
    codePopupTimer = null
  }
}

function startCooldown(seconds = 60) {
  cooldown.value = seconds
  if (cooldownTimer) clearInterval(cooldownTimer)
  cooldownTimer = setInterval(() => {
    if (cooldown.value <= 1) {
      cooldown.value = 0
      clearInterval(cooldownTimer)
      cooldownTimer = null
    } else {
      cooldown.value -= 1
    }
  }, 1000)
}

async function handleSendCode() {
  const username = forgotForm.username.trim()
  if (!username) {
    ElMessage.warning('请先输入用户名')
    return
  }

  sendingCode.value = true
  try {
    const res = await sendResetCodeApi({ username })
    showCodePopup(res.code)
    startCooldown(Number(res.cooldownSeconds) || 60)
  } finally {
    sendingCode.value = false
  }
}

async function handleResetPassword() {
  const valid = await forgotFormRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const username = forgotForm.username.trim()
    await resetPasswordApi({
      username,
      newPassword: forgotForm.newPassword,
      confirmPassword: forgotForm.confirmPassword,
      code: forgotForm.code.trim()
    })
    ElMessage.success('密码重置成功，请使用新密码登录')
    setLastUsername(username)
    loginForm.username = username
    loginForm.password = ''
    forgotForm.newPassword = ''
    forgotForm.confirmPassword = ''
    forgotForm.code = ''
    closeCodePopup()
    showForgot.value = false
    activeTab.value = 'login'
  } finally {
    submitting.value = false
  }
}

async function handleLogin() {
  const valid = await loginFormRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const res = await loginApi(loginForm)
    setToken(res.token)
    setStoredUser(res.user)
    ElMessage.success(`欢迎回来，${res.user?.nickname || res.user?.username}`)
    router.replace('/')
  } finally {
    submitting.value = false
  }
}

async function handleRegister() {
  const valid = await registerFormRef.value?.validate().catch(() => false)
  if (!valid) return

  submitting.value = true
  try {
    const res = await registerApi(registerForm)
    setToken(res.token)
    setStoredUser(res.user)
    ElMessage.success('注册成功，欢迎来到心晴小筑！')
    router.replace('/')
  } finally {
    submitting.value = false
  }
}
</script>

<style scoped>
.auth-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
  position: relative;
  overflow: hidden;
  background: linear-gradient(145deg, #fdf7f0 0%, #f7eee5 52%, #f1ecf9 100%);
}

.auth-glow {
  position: absolute;
  border-radius: 50%;
  filter: blur(80px);
  opacity: 0.45;
  pointer-events: none;
}

.glow-1 {
  width: 360px;
  height: 360px;
  background: #f6b29a;
  top: -80px;
  left: -60px;
}

.glow-2 {
  width: 320px;
  height: 320px;
  background: #c5bdf4;
  bottom: -60px;
  right: -60px;
}

.auth-card {
  width: 100%;
  max-width: 420px;
  background: rgba(255, 253, 249, 0.94);
  backdrop-filter: blur(12px);
  border: 1px solid var(--border-soft);
  border-radius: 24px;
  padding: 36px 32px 30px;
  box-shadow: var(--shadow-soft);
  position: relative;
  z-index: 1;
}

.brand {
  text-align: center;
  margin-bottom: 24px;
}

.brand-badge {
  width: 56px;
  height: 56px;
  margin: 0 auto 12px;
  border-radius: 18px;
  background: linear-gradient(135deg, #fde4d9 0%, #ebe6fb 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 28px;
}

.brand h1 {
  margin: 0;
  font-size: 24px;
  color: var(--text-primary);
  letter-spacing: 1px;
}

.brand p {
  margin: 8px 0 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.auth-tabs :deep(.el-tabs__item) {
  font-size: 15px;
  font-weight: 600;
}

.submit-btn {
  width: 100%;
  margin-top: 8px;
  border-radius: 12px;
  height: 44px;
  font-size: 15px;
  font-weight: 600;
}

.login-extra-row {
  display: flex;
  justify-content: flex-end;
  margin: -6px 0 10px;
}

.forgot-link {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 13px;
  color: var(--accent-warm);
  cursor: pointer;
  transition: opacity 0.15s ease;
}

.forgot-link:hover {
  opacity: 0.8;
  text-decoration: underline;
}

.forgot-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--border-soft);
}

.forgot-header h2 {
  margin: 0;
  font-size: 16px;
  font-weight: 600;
  color: var(--text-primary);
}

.back-login-btn {
  border: none;
  background: transparent;
  padding: 0;
  font-size: 13px;
  color: var(--text-secondary);
  cursor: pointer;
  transition: color 0.15s ease;
}

.back-login-btn:hover {
  color: var(--accent-warm);
}

.code-input-row {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
}

.get-code-btn {
  flex-shrink: 0;
  min-width: 104px;
  border-radius: 10px;
}

.code-popup {
  position: fixed;
  top: 20px;
  left: 50%;
  transform: translateX(-50%);
  z-index: 3000;
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 12px 20px;
  border-radius: 16px;
  background: rgba(255, 253, 249, 0.98);
  border: 1.5px solid var(--accent-warm);
  box-shadow: 0 12px 32px rgba(92, 65, 45, 0.16);
  white-space: nowrap;
}

.code-popup-label {
  font-size: 13px;
  color: var(--text-secondary);
}

.code-popup-value {
  font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 4px;
  color: var(--accent-warm);
  background: #fff3ed;
  padding: 4px 12px;
  border-radius: 10px;
  user-select: all;
}

.code-popup-hint {
  font-size: 12px;
  color: var(--text-muted);
}

.code-popup-close {
  border: none;
  background: transparent;
  color: var(--text-muted);
  font-size: 18px;
  line-height: 1;
  cursor: pointer;
  padding: 2px 4px;
}

.code-popup-close:hover {
  color: var(--text-primary);
}

.code-banner-enter-active,
.code-banner-leave-active {
  transition: all 0.25s ease;
}

.code-banner-enter-from,
.code-banner-leave-to {
  opacity: 0;
  transform: translate(-50%, -14px);
}
</style>
