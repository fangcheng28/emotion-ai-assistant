<template>
  <div class="chat-panel">
    <!-- 顶部栏 -->
    <header class="chat-header">
      <div class="header-left">
        <h2>{{ session?.title || '开启一段新对话' }}</h2>
        <span v-if="currentRole" class="role-subtitle">语气风格：{{ currentRole.tone }}</span>
      </div>

      <div class="header-right">
        <span class="role-label">陪伴角色</span>
        <el-select
          :model-value="session?.roleId"
          placeholder="选择 AI 角色"
          style="width: 196px"
          :disabled="!session || streaming"
          @change="handleRoleChange"
        >
          <template #prefix>
            <RoleAvatar v-if="currentRole" :role="currentRole" :size="20" radius="6px" />
          </template>
          <el-option
            v-for="role in roles"
            :key="role.id"
            :label="role.name"
            :value="role.id"
          >
            <div class="role-option-row">
              <RoleAvatar :role="role" :size="22" radius="7px" />
              <span class="role-option-name">{{ role.name }}</span>
            </div>
          </el-option>
        </el-select>
      </div>
    </header>

    <!-- 消息流区域 -->
    <main ref="scrollContainerRef" class="messages-area">
      <div v-if="loadingMessages" class="empty-state">
        <el-skeleton :rows="4" animated style="max-width: 560px" />
      </div>

      <div v-else-if="messages.length === 0" class="welcome-box">
        <div class="welcome-avatar-wrap">
          <RoleAvatar :role="currentRole" :size="68" radius="22px" />
        </div>
        <h3>你好呀，今天心情怎么样？</h3>
        <p>
          无论开心、委屈还是有点小焦虑，都可以放心告诉我。我会先感知你的情绪，再以
          <strong>{{ currentRole?.name || '温柔治愈师' }}</strong> 的方式陪你聊聊。
        </p>
        <div class="quick-prompts">
          <button
            v-for="prompt in quickPrompts"
            :key="prompt"
            class="quick-chip"
            @click="inputText = prompt"
          >
            {{ prompt }}
          </button>
        </div>
      </div>

      <div v-else class="message-list">
        <div
          v-for="(msg, index) in messages"
          :key="msg.id || msg._localId || index"
          class="message-row"
          :class="msg.sender === 'USER' ? 'is-user' : 'is-ai'"
        >
          <div
            v-if="msg.sender === 'USER'"
            class="avatar"
            :style="userAvatarStyle"
          >
            <img v-if="parsedUserAvatar.type === 'image'" :src="parsedUserAvatar.src" alt="我" />
            <span v-else-if="parsedUserAvatar.type === 'preset'" class="avatar-emoji">
              {{ parsedUserAvatar.emoji }}
            </span>
            <span v-else>我</span>
          </div>
          <RoleAvatar v-else :role="currentRole" :size="36" radius="12px" />

          <div class="bubble-col">
            <div class="bubble">
              <div class="bubble-text">{{ msg.content }}<span v-if="msg._streaming" class="cursor">|</span></div>
            </div>

            <!-- 用户消息下方附带实时情绪诊断小卡片 -->
            <div v-if="msg.sender === 'USER' && msg.emotion" class="emotion-card">
              <div class="emotion-card-row">
                <span class="emotion-badge" :style="emotionBadgeStyle(msg.emotion.emotionScore)">
                  情绪：{{ msg.emotion.primaryEmotion }}
                </span>
                <span class="emotion-score">积极度 {{ msg.emotion.emotionScore }}/10</span>
                <span
                  v-for="tag in msg.emotion.emotionTags"
                  :key="tag"
                  class="mini-tag"
                >
                  #{{ tag }}
                </span>
              </div>
              <div v-if="msg.emotion.triggers?.length" class="emotion-meta">
                触发点：{{ msg.emotion.triggers.join(' · ') }}
              </div>
              <div v-if="msg.emotion.suggestedTopic" class="emotion-meta topic">
                延展思路：{{ msg.emotion.suggestedTopic }}
              </div>
            </div>
          </div>
        </div>
      </div>
    </main>

    <!-- 底部输入栏 -->
    <footer class="composer">
      <div class="composer-box">
        <el-input
          v-model="inputText"
          type="textarea"
          :autosize="{ minRows: 2, maxRows: 5 }"
          resize="none"
          placeholder="把今天想说的话写在这里吧（Enter 发送，Shift + Enter 换行）"
          :disabled="streaming"
          @keydown.enter.exact.prevent="handleSend"
        />
        <div class="composer-actions">
          <span class="composer-tip">
            {{ streaming ? 'AI 正在感知情绪并生成回复...' : '支持实时情绪识别与流式陪伴回复' }}
          </span>
          <el-button v-if="streaming" type="danger" plain round @click="handleStop">
            停止生成
          </el-button>
          <el-button
            v-else
            type="primary"
            round
            :disabled="!inputText.trim()"
            @click="handleSend"
          >
            发送
          </el-button>
        </div>
      </div>
    </footer>
  </div>
</template>

<script setup>
import { computed, nextTick, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { listSessionMessagesApi, switchSessionRoleApi } from '@/api/session'
import { streamChatApi } from '@/api/chat'
import { parseAvatar } from '@/utils/avatar'
import RoleAvatar from '@/components/RoleAvatar.vue'

const props = defineProps({
  session: {
    type: Object,
    default: null
  },
  roles: {
    type: Array,
    default: () => []
  },
  user: {
    type: Object,
    default: null
  }
})

const parsedUserAvatar = computed(() => parseAvatar(props.user?.avatar))

const userAvatarStyle = computed(() => {
  if (parsedUserAvatar.value.type === 'preset') {
    return { background: parsedUserAvatar.value.bg }
  }
  return {}
})

const emit = defineEmits(['session-updated', 'need-create-session'])

const router = useRouter()
const scrollContainerRef = ref(null)
const messages = ref([])
const loadingMessages = ref(false)
const inputText = ref('')
const drafts = new Map()
const streaming = ref(false)
let abortController = null

function getDraftKey(sessionId) {
  return sessionId ?? '__new__'
}

watch(inputText, (val) => {
  drafts.set(getDraftKey(props.session?.id), val)
})

const quickPrompts = [
  '今天外面好冷跑不了步，喜欢的博主也没更新，感觉一整天都没劲。',
  '下周就要面试了，感觉还有很多知识点没复习完，心里有点慌。',
  '刚刚完成了一个小目标，超级开心，想和你分享一下！'
]

const currentRole = computed(() =>
  props.roles.find((r) => r.id === props.session?.roleId) || props.roles[0] || null
)

watch(
  () => props.session?.id,
  async (newId, oldId) => {
    if (newId === oldId) return
    // 切换会话前保存旧会话草稿，切换后恢复新会话草稿
    if (oldId !== undefined) {
      drafts.set(getDraftKey(oldId), inputText.value)
    }
    inputText.value = drafts.get(getDraftKey(newId)) || ''

    stopCurrentStream()
    if (!newId) {
      messages.value = []
      return
    }
    await loadMessages(newId)
  },
  { immediate: true }
)

async function loadMessages(sessionId) {
  loadingMessages.value = true
  try {
    const list = await listSessionMessagesApi(sessionId)
    messages.value = (list || []).map(normalizeMessage)
    scrollToBottom()
  } finally {
    loadingMessages.value = false
  }
}

function normalizeMessage(raw) {
  let emotion = null
  if (raw.sender === 'USER' && (raw.primaryEmotion || raw.emotionScore != null)) {
    emotion = {
      primaryEmotion: raw.primaryEmotion || '平静',
      emotionScore: raw.emotionScore ?? 5,
      emotionTags: parseListField(raw.emotionTags),
      triggers: parseListField(raw.triggers),
      suggestedTopic: raw.suggestedTopic || ''
    }
  }
  return {
    id: raw.id,
    sender: raw.sender,
    content: raw.content,
    emotion,
    _streaming: false
  }
}

function parseListField(val) {
  if (!val) return []
  if (Array.isArray(val)) return val
  const str = String(val).trim()
  if (str.startsWith('[')) {
    try {
      const arr = JSON.parse(str)
      return Array.isArray(arr) ? arr : []
    } catch {
      return []
    }
  }
  return str.split(/[,，、]/).map((s) => s.trim()).filter(Boolean)
}

async function handleRoleChange(roleId) {
  if (!props.session) return
  const updated = await switchSessionRoleApi(props.session.id, roleId)
  ElMessage.success(`已切换为「${updated.roleName}」`)
  emit('session-updated', updated)
}

async function handleSend() {
  const text = inputText.value.trim()
  if (!text || streaming.value) return

  let targetSession = props.session
  if (!targetSession) {
    targetSession = await new Promise((resolve) => {
      emit('need-create-session', resolve)
    })
    if (!targetSession) return
  }

  inputText.value = ''
  drafts.delete(getDraftKey(targetSession.id))
  const userMsg = {
    _localId: `u_${Date.now()}`,
    sender: 'USER',
    content: text,
    emotion: null,
    _streaming: false
  }
  const aiMsg = {
    _localId: `a_${Date.now()}`,
    sender: 'AI',
    content: '',
    emotion: null,
    _streaming: true
  }

  messages.value.push(userMsg, aiMsg)
  scrollToBottom()

  streaming.value = true
  abortController = new AbortController()

  try {
    await streamChatApi({
      sessionId: targetSession.id,
      content: text,
      signal: abortController.signal,
      onEmotion: (payload) => {
        if (payload?.userMessageId) userMsg.id = payload.userMessageId
        if (payload?.emotion) userMsg.emotion = payload.emotion
        if (payload?.sessionTitle && props.session && payload.sessionTitle !== props.session.title) {
          emit('session-updated', { ...props.session, title: payload.sessionTitle })
        }
        scrollToBottom()
      },
      onDelta: (delta) => {
        aiMsg.content += delta
        scrollToBottom()
      },
      onDone: (payload) => {
        aiMsg._streaming = false
        if (payload?.aiMessageId) aiMsg.id = payload.aiMessageId
        if (payload?.sessionTitle && props.session) {
          emit('session-updated', { ...props.session, title: payload.sessionTitle })
        }
      },
      onError: (msg) => {
        aiMsg._streaming = false
        if (!aiMsg.content) {
          aiMsg.content = `（${msg}）`
        }
        ElMessage.error(msg)
      },
      onUnauthorized: (msg) => {
        ElMessage.warning(msg)
        router.replace('/login')
      }
    })
  } catch (err) {
    if (err?.name !== 'AbortError') {
      ElMessage.error(err?.message || '连接中断，请重试')
    }
  } finally {
    aiMsg._streaming = false
    streaming.value = false
    abortController = null
    scrollToBottom()
  }
}

function handleStop() {
  stopCurrentStream()
  ElMessage.info('已停止生成')
}

function stopCurrentStream() {
  if (abortController) {
    abortController.abort()
    abortController = null
  }
  streaming.value = false
}

function emotionBadgeStyle(score) {
  if (score >= 7) {
    return { background: '#e7f6ec', color: '#2b7a4b' }
  }
  if (score <= 4) {
    return { background: '#efeafd', color: '#6554c0' }
  }
  return { background: '#fdf0e6', color: '#b85d38' }
}

function scrollToBottom() {
  nextTick(() => {
    const el = scrollContainerRef.value
    if (el) {
      el.scrollTop = el.scrollHeight
    }
  })
}
</script>

<style scoped>
.chat-panel {
  height: 100%;
  display: flex;
  flex-direction: column;
  background: var(--bg-page);
}

.chat-header {
  height: 68px;
  padding: 0 28px;
  border-bottom: 1px solid var(--border-soft);
  background: rgba(255, 253, 249, 0.85);
  backdrop-filter: blur(8px);
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-shrink: 0;
}

.header-left h2 {
  margin: 0;
  font-size: 17px;
  font-weight: 600;
  color: var(--text-primary);
}

.role-subtitle {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  color: var(--text-secondary);
}

.header-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.role-label {
  font-size: 13px;
  color: var(--text-secondary);
}

.role-option-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.role-option-name {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.messages-area {
  flex: 1;
  overflow-y: auto;
  padding: 24px 28px;
}

.empty-state,
.welcome-box {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  text-align: center;
  max-width: 600px;
  margin: 0 auto;
}

.welcome-avatar-wrap {
  margin-bottom: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.welcome-box h3 {
  margin: 0 0 10px;
  font-size: 22px;
  color: var(--text-primary);
}

.welcome-box p {
  margin: 0 0 24px;
  font-size: 14px;
  line-height: 1.7;
  color: var(--text-secondary);
}

.quick-prompts {
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 100%;
}

.quick-chip {
  text-align: left;
  padding: 12px 16px;
  border-radius: 14px;
  border: 1px solid var(--border-soft);
  background: var(--bg-card);
  color: var(--text-primary);
  font-size: 13px;
  cursor: pointer;
  transition: all 0.2s ease;
}

.quick-chip:hover {
  border-color: var(--accent-warm);
  background: var(--accent-soft);
  transform: translateY(-1px);
}

.message-list {
  max-width: 820px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.message-row {
  display: flex;
  gap: 12px;
  align-items: flex-start;
}

.message-row.is-user {
  flex-direction: row-reverse;
}

.avatar {
  width: 36px;
  height: 36px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  font-weight: 600;
  flex-shrink: 0;
  overflow: hidden;
}

.avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.avatar-emoji {
  font-size: 18px;
  line-height: 1;
}

.is-user .avatar {
  background: var(--accent-soft);
  color: var(--accent-warm);
}

.is-ai .avatar {
  background: linear-gradient(135deg, #fde3d8, #eae4fb);
  color: var(--accent-warm);
  font-size: 18px;
}

.bubble-col {
  max-width: 78%;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.is-user .bubble-col {
  align-items: flex-end;
}

.bubble {
  padding: 13px 17px;
  border-radius: 18px;
  line-height: 1.7;
  font-size: 14px;
  white-space: pre-wrap;
  word-break: break-word;
}

.is-user .bubble {
  background: var(--bg-bubble-user);
  color: #ffffff;
  border-top-right-radius: 6px;
}

.is-ai .bubble {
  background: var(--bg-bubble-ai);
  color: var(--text-primary);
  border: 1px solid var(--border-soft);
  border-top-left-radius: 6px;
  box-shadow: 0 4px 16px rgba(92, 65, 45, 0.04);
}

.cursor {
  display: inline-block;
  margin-left: 2px;
  color: var(--accent-warm);
  animation: blink 0.9s infinite;
}

@keyframes blink {
  0%, 50% { opacity: 1; }
  51%, 100% { opacity: 0; }
}

.emotion-card {
  background: rgba(255, 253, 249, 0.95);
  border: 1px solid var(--border-soft);
  border-radius: 12px;
  padding: 10px 13px;
  font-size: 12px;
  color: var(--text-secondary);
  max-width: 100%;
}

.emotion-card-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
}

.emotion-badge {
  padding: 2px 8px;
  border-radius: 999px;
  font-weight: 600;
}

.emotion-score {
  font-weight: 600;
  color: var(--text-primary);
}

.mini-tag {
  color: var(--accent-lavender);
}

.emotion-meta {
  margin-top: 5px;
  line-height: 1.5;
}

.emotion-meta.topic {
  color: var(--text-primary);
}

.composer {
  padding: 14px 28px 22px;
  flex-shrink: 0;
}

.composer-box {
  max-width: 820px;
  margin: 0 auto;
  background: var(--bg-card);
  border: 1px solid var(--border-soft);
  border-radius: 18px;
  padding: 12px 14px 10px;
  box-shadow: var(--shadow-soft);
}

.composer-box :deep(.el-textarea__inner) {
  border: none;
  box-shadow: none;
  background: transparent;
  padding: 2px 4px;
  font-size: 14px;
  color: var(--text-primary);
}

.composer-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
  padding-top: 8px;
  border-top: 1px dashed var(--border-soft);
}

.composer-tip {
  font-size: 12px;
  color: var(--text-muted);
}
</style>
