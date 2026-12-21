<template>
  <div class="auth-page">
    <div class="auth-glow glow-1"></div>
    <div class="auth-glow glow-2"></div>

    <div class="auth-card">
      <div class="brand">
        <div class="brand-badge">☀️</div>
        <h1>心晴小筑</h1>
        <p>懂你情绪、陪你慢慢聊天的 AI 情感伙伴</p>
      </div>

      <el-tabs v-model="activeTab" stretch class="auth-tabs">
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
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { loginApi, registerApi } from '@/api/auth'
import { setStoredUser, setToken } from '@/utils/auth'

const router = useRouter()
const activeTab = ref('login')
const submitting = ref(false)
const loginFormRef = ref(null)
const registerFormRef = ref(null)

const loginForm = reactive({
  username: '',
  password: ''
})

const registerForm = reactive({
  username: '',
  nickname: '',
  password: ''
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
</style>
