<template>
  <el-dialog
    :model-value="visible"
    title="个人设置"
    width="500px"
    destroy-on-close
    class="settings-dialog"
    @close="emit('update:visible', false)"
  >
    <el-form
      ref="profileFormRef"
      :model="profileForm"
      :rules="profileRules"
      label-position="top"
    >
      <!-- 头像设置 -->
      <el-form-item label="头像">
        <div class="avatar-editor">
          <div class="avatar-preview-wrap">
            <div class="avatar-preview" :style="previewAvatarStyle">
              <img v-if="parsedAvatar.type === 'image'" :src="parsedAvatar.src" alt="用户头像" />
              <span v-else-if="parsedAvatar.type === 'preset'" class="preset-emoji">
                {{ parsedAvatar.emoji }}
              </span>
              <span v-else>{{ previewInitial }}</span>
            </div>

            <div class="avatar-actions">
              <input
                ref="fileInputRef"
                type="file"
                accept="image/*"
                class="hidden-file-input"
                @change="handleFileChange"
              />
              <el-button size="small" @click="triggerFileSelect">上传本地图片</el-button>
              <el-button v-if="profileForm.avatar" size="small" text @click="profileForm.avatar = ''">
                恢复默认
              </el-button>
            </div>
          </div>

          <div class="preset-list">
            <button
              v-for="item in PRESET_AVATARS"
              :key="item.id"
              type="button"
              class="preset-item"
              :class="{ active: profileForm.avatar === item.id }"
              :title="item.label"
              :style="{ background: item.bg }"
              @click="profileForm.avatar = item.id"
            >
              {{ item.emoji }}
            </button>
          </div>
        </div>
      </el-form-item>

      <!-- 昵称 -->
      <el-form-item label="昵称" prop="nickname">
        <el-input
          v-model="profileForm.nickname"
          maxlength="50"
          placeholder="请输入昵称"
        />
      </el-form-item>

      <!-- 个性签名 -->
      <el-form-item label="个性签名（15 字以内）" prop="signature">
        <el-input
          v-model="profileForm.signature"
          maxlength="15"
          show-word-limit
          placeholder="写一句简短的个性签名吧"
        />
      </el-form-item>

      <!-- 展示个性签名开关 -->
      <el-form-item>
        <div class="switch-row">
          <div class="switch-meta">
            <strong>展示个性签名</strong>
            <small>开启后将在点击左下角头像弹出的菜单底部展示</small>
          </div>
          <el-switch v-model="profileForm.showSignature" />
        </div>
      </el-form-item>

      <!-- 修改登录信息入口 -->
      <div class="security-box">
        <div class="security-meta">
          <strong>登录信息</strong>
          <small>当前用户名：{{ user?.username || '-' }}</small>
        </div>
        <el-button plain @click="openCredentialsDialog">修改登录信息</el-button>
      </div>
    </el-form>

    <template #footer>
      <el-button @click="emit('update:visible', false)">取消</el-button>
      <el-button type="primary" :loading="savingProfile" @click="handleSaveProfile">
        保存修改
      </el-button>
    </template>
  </el-dialog>

  <!-- 修改登录信息二级小窗口 -->
  <el-dialog
    v-model="credentialsDialogVisible"
    title="修改登录信息"
    width="400px"
    append-to-body
    :close-on-click-modal="false"
  >
    <p class="cred-tip">点击下方任意一行即可进入编辑，保存变更后需重新登录。</p>

    <div class="cred-list">
      <!-- 第一行：用户名 -->
      <div
        class="cred-row"
        :class="{ editing: editingUsername }"
        @click="startEditUsername"
      >
        <div class="cred-label">用户名</div>
        <div class="cred-value">
          <el-input
            v-if="editingUsername"
            ref="usernameInputRef"
            v-model="credForm.username"
            maxlength="30"
            placeholder="3~30 位字符"
            @click.stop
          />
          <div v-else class="cred-display">
            <span>{{ credForm.username }}</span>
            <span class="edit-hint">点击修改</span>
          </div>
        </div>
      </div>

      <!-- 第二行：密码 -->
      <div
        class="cred-row"
        :class="{ editing: editingPassword }"
        @click="startEditPassword"
      >
        <div class="cred-label">密码</div>
        <div class="cred-value">
          <el-input
            v-if="editingPassword"
            ref="passwordInputRef"
            v-model="credForm.password"
            type="password"
            show-password
            maxlength="30"
            placeholder="输入 6~30 位新密码（留空则不修改）"
            @click.stop
          />
          <div v-else class="cred-display">
            <span class="password-mask">••••••••</span>
            <span class="edit-hint">点击修改</span>
          </div>
        </div>
      </div>
    </div>

    <template #footer>
      <el-button @click="credentialsDialogVisible = false">取消</el-button>
      <el-button type="primary" :loading="savingCredentials" @click="handleSaveCredentials">
        确定
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, nextTick, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { updateCredentialsApi, updateProfileApi } from '@/api/auth'
import { compressImageToAvatar, parseAvatar, PRESET_AVATARS } from '@/utils/avatar'

const props = defineProps({
  visible: { type: Boolean, default: false },
  user: { type: Object, default: null }
})

const emit = defineEmits(['update:visible', 'profile-updated', 'credentials-updated'])

const profileFormRef = ref(null)
const fileInputRef = ref(null)
const savingProfile = ref(false)

const profileForm = reactive({
  nickname: '',
  avatar: '',
  signature: '',
  showSignature: false
})

const profileRules = {
  nickname: [
    { required: true, message: '请输入昵称', trigger: 'blur' },
    { min: 1, max: 50, message: '昵称长度需在 1~50 个字符', trigger: 'blur' }
  ],
  signature: [
    { max: 15, message: '个性签名不能超过 15 个字', trigger: 'blur' }
  ]
}

const parsedAvatar = computed(() => parseAvatar(profileForm.avatar))

const previewInitial = computed(() => {
  const name = profileForm.nickname || props.user?.username || 'U'
  return name.slice(0, 1).toUpperCase()
})

const previewAvatarStyle = computed(() => {
  if (parsedAvatar.value.type === 'preset') {
    return { background: parsedAvatar.value.bg }
  }
  return {}
})

// 修改登录信息小窗状态
const credentialsDialogVisible = ref(false)
const savingCredentials = ref(false)
const editingUsername = ref(false)
const editingPassword = ref(false)
const usernameInputRef = ref(null)
const passwordInputRef = ref(null)

const credForm = reactive({
  username: '',
  password: ''
})

watch(
  () => props.visible,
  (val) => {
    if (val) {
      profileForm.nickname = props.user?.nickname || ''
      profileForm.avatar = props.user?.avatar || ''
      profileForm.signature = props.user?.signature || ''
      profileForm.showSignature = Boolean(props.user?.showSignature)
    }
  }
)

function triggerFileSelect() {
  fileInputRef.value?.click()
}

async function handleFileChange(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return

  try {
    profileForm.avatar = await compressImageToAvatar(file, 160)
  } catch (err) {
    ElMessage.error(err.message || '图片处理失败')
  }
}

async function handleSaveProfile() {
  const valid = await profileFormRef.value?.validate().catch(() => false)
  if (!valid) return

  savingProfile.value = true
  try {
    const updated = await updateProfileApi({
      nickname: profileForm.nickname.trim(),
      avatar: profileForm.avatar || '',
      signature: (profileForm.signature || '').trim(),
      showSignature: profileForm.showSignature
    })
    ElMessage.success('个人信息已更新')
    emit('profile-updated', updated)
    emit('update:visible', false)
  } finally {
    savingProfile.value = false
  }
}

function openCredentialsDialog() {
  credForm.username = props.user?.username || ''
  credForm.password = ''
  editingUsername.value = false
  editingPassword.value = false
  credentialsDialogVisible.value = true
}

function startEditUsername() {
  if (editingUsername.value) return
  editingUsername.value = true
  nextTick(() => {
    usernameInputRef.value?.focus()
  })
}

function startEditPassword() {
  if (editingPassword.value) return
  editingPassword.value = true
  nextTick(() => {
    passwordInputRef.value?.focus()
  })
}

async function handleSaveCredentials() {
  const originalUsername = props.user?.username || ''
  const nextUsername = credForm.username.trim()
  const nextPassword = credForm.password

  const usernameChanged = editingUsername.value && nextUsername !== originalUsername
  const passwordChanged = editingPassword.value && nextPassword.length > 0

  // 未做任何修改时，点击确定视为取消，不强制退出登录
  if (!usernameChanged && !passwordChanged) {
    credentialsDialogVisible.value = false
    return
  }

  if (usernameChanged && (nextUsername.length < 3 || nextUsername.length > 30)) {
    ElMessage.warning('用户名长度需在 3~30 个字符之间')
    return
  }

  if (passwordChanged && (nextPassword.length < 6 || nextPassword.length > 30)) {
    ElMessage.warning('密码长度需在 6~30 个字符之间')
    return
  }

  savingCredentials.value = true
  try {
    const payload = {}
    if (usernameChanged) payload.username = nextUsername
    if (passwordChanged) payload.password = nextPassword

    const res = await updateCredentialsApi(payload)
    credentialsDialogVisible.value = false
    if (res?.changed) {
      emit('update:visible', false)
      emit('credentials-updated', res.username || nextUsername || originalUsername)
    }
  } finally {
    savingCredentials.value = false
  }
}
</script>

<style scoped>
.avatar-editor {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.avatar-preview-wrap {
  display: flex;
  align-items: center;
  gap: 14px;
}

.avatar-preview {
  width: 56px;
  height: 56px;
  border-radius: 50%;
  background: var(--accent-warm);
  color: #ffffff;
  font-size: 22px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  overflow: hidden;
  flex-shrink: 0;
  border: 2px solid var(--border-soft);
}

.avatar-preview img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.preset-emoji {
  font-size: 26px;
  line-height: 1;
}

.avatar-actions {
  display: flex;
  align-items: center;
  gap: 8px;
}

.hidden-file-input {
  display: none;
}

.preset-list {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}

.preset-item {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 2px solid transparent;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
  cursor: pointer;
  transition: transform 0.15s ease, border-color 0.15s ease;
}

.preset-item:hover {
  transform: scale(1.08);
}

.preset-item.active {
  border-color: var(--accent-warm);
  box-shadow: 0 0 0 2px rgba(232, 132, 102, 0.22);
}

.switch-row {
  width: 100%;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 12px;
  background: var(--bg-page);
  border: 1px solid var(--border-soft);
}

.switch-meta strong {
  display: block;
  font-size: 13px;
  color: var(--text-primary);
  line-height: 1.4;
}

.switch-meta small {
  display: block;
  font-size: 12px;
  color: var(--text-muted);
  line-height: 1.4;
}

.security-box {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-radius: 12px;
  background: #fdf8f3;
  border: 1px solid var(--border-soft);
}

.security-meta strong {
  display: block;
  font-size: 13px;
  color: var(--text-primary);
}

.security-meta small {
  display: block;
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 2px;
}

.cred-tip {
  margin: 0 0 14px;
  font-size: 12px;
  color: var(--text-secondary);
}

.cred-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.cred-row {
  padding: 12px 14px;
  border-radius: 12px;
  border: 1px solid var(--border-soft);
  background: var(--bg-page);
  cursor: pointer;
  transition: border-color 0.15s ease, background 0.15s ease;
}

.cred-row:hover {
  border-color: var(--accent-warm);
  background: #fffdf9;
}

.cred-row.editing {
  border-color: var(--accent-warm);
  background: #ffffff;
  cursor: default;
}

.cred-label {
  font-size: 12px;
  color: var(--text-muted);
  margin-bottom: 6px;
}

.cred-display {
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 14px;
  color: var(--text-primary);
  min-height: 32px;
}

.password-mask {
  letter-spacing: 2px;
}

.edit-hint {
  font-size: 12px;
  color: var(--accent-warm);
}
</style>
