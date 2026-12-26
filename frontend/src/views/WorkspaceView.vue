<template>
  <div class="workspace">
    <!-- 左侧边栏 -->
    <aside class="sidebar">
      <div class="sidebar-brand">
        <span class="logo">☀️</span>
        <div>
          <strong>心晴小筑</strong>
          <small>AI 情感陪伴助手</small>
        </div>
      </div>

      <el-button type="primary" class="new-chat-btn" icon="Plus" @click="handleCreateSession">
        新建对话
      </el-button>

      <div class="nav-switch">
        <button
          class="nav-item"
          :class="{ active: activeView === 'chat' }"
          @click="activeView = 'chat'"
        >
          <el-icon><ChatDotRound /></el-icon>
          <span>陪伴对话</span>
        </button>
        <button
          class="nav-item"
          :class="{ active: activeView === 'stats' }"
          @click="activeView = 'stats'"
        >
          <el-icon><DataLine /></el-icon>
          <span>情绪看板</span>
        </button>
        <button
          class="nav-item"
          :class="{ active: activeView === 'roles' }"
          @click="activeView = 'roles'"
        >
          <el-icon><MagicStick /></el-icon>
          <span>角色工坊</span>
        </button>
      </div>

      <div class="session-section-title">历史对话</div>
      <div class="session-list">
        <div v-if="sessions.length === 0" class="session-empty">
          还没有对话记录，点上方「新建对话」开始吧
        </div>
        <div
          v-for="item in sessions"
          :key="item.id"
          class="session-item"
          :class="{ active: activeView === 'chat' && currentSessionId === item.id }"
          @click="selectSession(item.id)"
        >
          <div class="session-info">
            <div class="session-title">{{ item.title || '新对话' }}</div>
            <div class="session-role">{{ item.roleName || '温柔治愈师' }}</div>
          </div>
          <el-popconfirm
            title="确定删除这个会话吗？"
            confirm-button-text="删除"
            cancel-button-text="取消"
            @confirm="handleDeleteSession(item.id)"
          >
            <template #reference>
              <button class="delete-btn" title="删除会话" @click.stop>
                <el-icon><Delete /></el-icon>
              </button>
            </template>
          </el-popconfirm>
        </div>
      </div>

      <div class="sidebar-footer">
        <el-popover
          v-model:visible="userMenuVisible"
          placement="top-start"
          trigger="click"
          :width="236"
          :offset="10"
        >
          <template #reference>
            <button type="button" class="user-card-trigger">
              <div class="user-info">
                <div class="user-avatar" :style="userAvatarStyle">
                  <img v-if="parsedUserAvatar.type === 'image'" :src="parsedUserAvatar.src" alt="用户头像" />
                  <span v-else-if="parsedUserAvatar.type === 'preset'" class="avatar-emoji">
                    {{ parsedUserAvatar.emoji }}
                  </span>
                  <span v-else>{{ userInitial }}</span>
                </div>
                <div class="user-meta">
                  <strong>{{ user?.nickname || user?.username || '用户' }}</strong>
                  <small>@{{ user?.username }}</small>
                </div>
              </div>
            </button>
          </template>

          <div class="user-menu">
            <button type="button" class="user-menu-item" @click="openSettingsDialog">
              <el-icon><Setting /></el-icon>
              <span>设置</span>
            </button>
            <button type="button" class="user-menu-item danger" @click="handleLogout">
              <el-icon><SwitchButton /></el-icon>
              <span>退出登录</span>
            </button>
            <div v-if="user?.showSignature && user?.signature" class="user-menu-signature">
              {{ user.signature }}
            </div>
          </div>
        </el-popover>
      </div>
    </aside>

    <!-- 右侧主内容区 -->
    <section class="main-stage">
      <ChatPanel
        v-show="activeView === 'chat'"
        :session="currentSession"
        :roles="roles"
        :user="user"
        @session-updated="handleSessionUpdated"
        @need-create-session="handleAutoCreateSession"
      />
      <EmotionDashboard v-if="activeView === 'stats'" />
      <RoleWorkshop
        v-if="activeView === 'roles'"
        :roles="roles"
        :current-role-id="currentSession?.roleId ?? null"
        @changed="loadRoles"
        @select="handleSelectRoleFromWorkshop"
      />
    </section>

    <!-- 个人设置弹窗 -->
    <UserSettingsDialog
      v-model:visible="settingsDialogVisible"
      :user="user"
      @profile-updated="handleProfileUpdated"
      @credentials-updated="handleCredentialsUpdated"
    />
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getMeApi } from '@/api/auth'
import { listRolesApi } from '@/api/role'
import {
  createSessionApi,
  deleteSessionApi,
  listSessionsApi,
  switchSessionRoleApi
} from '@/api/session'
import { clearAuth, getStoredUser, setLastUsername, setStoredUser } from '@/utils/auth'
import { parseAvatar } from '@/utils/avatar'
import ChatPanel from '@/components/ChatPanel.vue'
import EmotionDashboard from '@/components/EmotionDashboard.vue'
import RoleWorkshop from '@/components/RoleWorkshop.vue'
import UserSettingsDialog from '@/components/UserSettingsDialog.vue'

const router = useRouter()
const user = ref(getStoredUser())
const roles = ref([])
const sessions = ref([])
const currentSessionId = ref(null)
const activeView = ref('chat')
const userMenuVisible = ref(false)
const settingsDialogVisible = ref(false)

const currentSession = computed(() =>
  sessions.value.find((s) => s.id === currentSessionId.value) || null
)

const userInitial = computed(() => {
  const name = user.value?.nickname || user.value?.username || 'U'
  return name.slice(0, 1).toUpperCase()
})

const parsedUserAvatar = computed(() => parseAvatar(user.value?.avatar))

const userAvatarStyle = computed(() => {
  if (parsedUserAvatar.value.type === 'preset') {
    return { background: parsedUserAvatar.value.bg }
  }
  return {}
})

onMounted(async () => {
  await Promise.all([loadUser(), loadRoles(), loadSessions()])
})

async function loadUser() {
  const me = await getMeApi()
  user.value = me
  setStoredUser(me)
}

async function loadRoles() {
  const list = (await listRolesApi()) || []
  roles.value = list
  const roleMap = new Map(list.map((r) => [r.id, r.name]))
  sessions.value = sessions.value.map((s) => {
    const latestName = roleMap.get(s.roleId)
    return latestName && latestName !== s.roleName ? { ...s, roleName: latestName } : s
  })
}

async function loadSessions() {
  const list = (await listSessionsApi()) || []
  sessions.value = list
  if (!currentSessionId.value && list.length > 0) {
    currentSessionId.value = list[0].id
  }
}

function selectSession(id) {
  currentSessionId.value = id
  activeView.value = 'chat'
}

async function handleCreateSession() {
  const created = await createSessionApi({})
  sessions.value.unshift(created)
  currentSessionId.value = created.id
  activeView.value = 'chat'
}

async function handleAutoCreateSession(resolve) {
  try {
    const created = await createSessionApi({})
    sessions.value.unshift(created)
    currentSessionId.value = created.id
    resolve(created)
  } catch {
    resolve(null)
  }
}

function handleSessionUpdated(updated) {
  const idx = sessions.value.findIndex((s) => s.id === updated.id)
  if (idx !== -1) {
    sessions.value[idx] = { ...sessions.value[idx], ...updated }
  }
}

async function handleDeleteSession(id) {
  await deleteSessionApi(id)
  sessions.value = sessions.value.filter((s) => s.id !== id)
  if (currentSessionId.value === id) {
    currentSessionId.value = sessions.value[0]?.id || null
  }
  ElMessage.success('会话已删除')
}

async function handleSelectRoleFromWorkshop(role) {
  if (currentSession.value) {
    if (currentSession.value.roleId !== role.id) {
      const updated = await switchSessionRoleApi(currentSession.value.id, role.id)
      handleSessionUpdated(updated)
      ElMessage.success(`已切换为「${role.name}」`)
    }
  } else {
    const created = await createSessionApi({ roleId: role.id })
    sessions.value.unshift(created)
    currentSessionId.value = created.id
    ElMessage.success(`已使用「${role.name}」开启新对话`)
  }
  activeView.value = 'chat'
}

function openSettingsDialog() {
  userMenuVisible.value = false
  settingsDialogVisible.value = true
}

function handleProfileUpdated(updatedUser) {
  user.value = updatedUser
  setStoredUser(updatedUser)
}

function handleCredentialsUpdated(latestUsername) {
  userMenuVisible.value = false
  setLastUsername(latestUsername || user.value?.username || '')
  clearAuth()
  ElMessage.success('登录信息已更新，请重新登录')
  router.replace('/login')
}

function handleLogout() {
  userMenuVisible.value = false
  setLastUsername(user.value?.username || '')
  clearAuth()
  ElMessage.success('已退出登录')
  router.replace('/login')
}
</script>

<style scoped>
.workspace {
  height: 100vh;
  display: flex;
  overflow: hidden;
  background: var(--bg-page);
}

.sidebar {
  width: 268px;
  background: var(--bg-sidebar);
  border-right: 1px solid var(--border-soft);
  display: flex;
  flex-direction: column;
  padding: 18px 14px 14px;
  flex-shrink: 0;
}

.sidebar-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 4px 6px 16px;
}

.logo {
  width: 38px;
  height: 38px;
  border-radius: 12px;
  background: linear-gradient(135deg, #fde3d8, #e9e4fa);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
}

.sidebar-brand strong {
  display: block;
  font-size: 16px;
  color: var(--text-primary);
}

.sidebar-brand small {
  font-size: 11px;
  color: var(--text-secondary);
}

.new-chat-btn {
  width: 100%;
  height: 40px;
  border-radius: 12px;
  font-weight: 600;
  margin-bottom: 14px;
}

.nav-switch {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin-bottom: 16px;
}

.nav-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border: none;
  border-radius: 12px;
  background: transparent;
  color: var(--text-secondary);
  font-size: 14px;
  cursor: pointer;
  transition: all 0.18s ease;
}

.nav-item:hover {
  background: rgba(255, 253, 249, 0.7);
  color: var(--text-primary);
}

.nav-item.active {
  background: var(--bg-card);
  color: var(--accent-warm);
  font-weight: 600;
  box-shadow: 0 2px 10px rgba(92, 65, 45, 0.05);
}

.session-section-title {
  font-size: 12px;
  color: var(--text-muted);
  padding: 4px 8px 8px;
}

.session-list {
  flex: 1;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.session-empty {
  font-size: 12px;
  color: var(--text-muted);
  padding: 12px 8px;
  line-height: 1.6;
}

.session-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 12px;
  border-radius: 12px;
  cursor: pointer;
  transition: all 0.15s ease;
}

.session-item:hover {
  background: rgba(255, 253, 249, 0.7);
}

.session-item.active {
  background: var(--bg-card);
  box-shadow: 0 2px 10px rgba(92, 65, 45, 0.05);
}

.session-info {
  min-width: 0;
  flex: 1;
}

.session-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-role {
  font-size: 11px;
  color: var(--text-muted);
  margin-top: 2px;
}

.delete-btn {
  border: none;
  background: transparent;
  color: var(--text-muted);
  cursor: pointer;
  padding: 4px;
  border-radius: 6px;
  opacity: 0;
  transition: opacity 0.15s ease, color 0.15s ease;
}

.session-item:hover .delete-btn {
  opacity: 1;
}

.delete-btn:hover {
  color: #e5534b;
}

.sidebar-footer {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px solid var(--border-soft);
}

.user-card-trigger {
  width: 100%;
  border: none;
  background: transparent;
  padding: 6px 8px;
  border-radius: 12px;
  cursor: pointer;
  text-align: left;
  transition: background 0.18s ease;
}

.user-card-trigger:hover {
  background: rgba(255, 253, 249, 0.78);
}

.user-info {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.user-avatar {
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: var(--accent-warm);
  color: #ffffff;
  font-weight: 700;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
}

.user-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-emoji {
  font-size: 18px;
  line-height: 1;
}

.user-menu {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.user-menu-item {
  width: 100%;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 9px 10px;
  border: none;
  border-radius: 8px;
  background: transparent;
  color: var(--text-primary);
  font-size: 14px;
  cursor: pointer;
  transition: background 0.15s ease, color 0.15s ease;
}

.user-menu-item:hover {
  background: var(--bg-page);
}

.user-menu-item.danger:hover {
  background: #fff2f0;
  color: #e5534b;
}

.user-menu-signature {
  margin-top: 4px;
  padding: 8px 10px 4px;
  border-top: 1px solid var(--border-soft);
  font-size: 12px;
  line-height: 1.55;
  color: var(--text-secondary);
  white-space: pre-wrap;
  word-break: break-word;
  overflow-wrap: anywhere;
}

.user-meta {
  min-width: 0;
}

.user-meta strong {
  display: block;
  font-size: 13px;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.user-meta small {
  font-size: 11px;
  color: var(--text-muted);
}

.main-stage {
  flex: 1;
  min-width: 0;
  height: 100%;
}
</style>
