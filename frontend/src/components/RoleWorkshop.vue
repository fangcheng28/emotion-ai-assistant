<template>
  <div class="workshop">
    <header class="workshop-header">
      <div>
        <h2>AI 角色工坊</h2>
        <p>挑选契合当下心境的陪伴角色，或亲手打造专属灵魂伙伴</p>
      </div>
      <div class="workshop-controls">
        <el-radio-group v-model="filterType">
          <el-radio-button value="all">全部 ({{ roles.length }})</el-radio-button>
          <el-radio-button value="system">系统预设 ({{ systemCount }})</el-radio-button>
          <el-radio-button value="custom">我的自定义 ({{ customCount }})</el-radio-button>
        </el-radio-group>
        <el-button type="primary" icon="Plus" @click="openCreateDialog">
          新建角色
        </el-button>
      </div>
    </header>

    <div class="workshop-body">
      <div v-if="filteredRoles.length === 0" class="empty-panel">
        <div class="empty-emoji">✨</div>
        <h3>还没有自定义角色</h3>
        <p>你可以自由定制角色头像、语气风格与人设，打造只属于你的情绪树洞。</p>
        <el-button type="primary" round @click="openCreateDialog">立即创建一个</el-button>
      </div>

      <div v-else class="role-grid">
        <div
          v-for="role in filteredRoles"
          :key="role.id"
          class="role-card"
          :class="{ 'is-active': role.id === currentRoleId }"
          @click="handleSelect(role)"
        >
          <div class="role-card-header">
            <RoleAvatar :role="role" :size="48" radius="16px" />
            <div class="role-header-info">
              <div class="role-title-row">
                <strong>{{ role.name }}</strong>
                <el-tag size="small" :type="role.userId ? 'warning' : 'info'" effect="plain">
                  {{ role.userId ? '自定义' : '系统预设' }}
                </el-tag>
              </div>
              <div class="role-tone">{{ role.tone }}</div>
            </div>
          </div>

          <p class="role-desc">
            {{ role.description || '这个角色还没有填写简介，点击即可开始体验它的陪伴风格。' }}
          </p>

          <div class="role-card-footer">
            <div class="role-actions" @click.stop>
              <template v-if="role.userId">
                <el-button link type="primary" size="small" @click="openEditDialog(role)">
                  编辑
                </el-button>
                <el-popconfirm
                  title="确认删除这个自定义角色吗？"
                  confirm-button-text="删除"
                  cancel-button-text="取消"
                  @confirm="handleDelete(role.id)"
                >
                  <template #reference>
                    <el-button link type="danger" size="small">删除</el-button>
                  </template>
                </el-popconfirm>
              </template>
            </div>

            <el-tag v-if="role.id === currentRoleId" size="small" type="success" effect="light">
              当前使用中
            </el-tag>
            <el-button
              v-else
              size="small"
              type="primary"
              plain
              round
              @click.stop="handleSelect(role)"
            >
              选用此角色
            </el-button>
          </div>
        </div>
      </div>
    </div>

    <!-- 新建 / 编辑自定义角色弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="editingRoleId ? '编辑自定义角色' : '新建自定义角色'"
      width="560px"
      destroy-on-close
    >
      <el-form
        ref="formRef"
        :model="form"
        :rules="rules"
        label-position="top"
        class="role-form"
      >
        <el-form-item label="角色头像">
          <div class="avatar-editor">
            <div class="avatar-preview-row">
              <RoleAvatar :role="previewRole" :size="58" radius="18px" />
              <div class="avatar-upload-actions">
                <input
                  ref="fileInputRef"
                  type="file"
                  accept="image/*"
                  class="hidden-file-input"
                  @change="handleFileChange"
                />
                <el-button size="small" plain @click="triggerUpload">上传本地图片</el-button>
                <el-button
                  v-if="form.avatar"
                  size="small"
                  link
                  type="info"
                  @click="form.avatar = ''"
                >
                  恢复首字默认
                </el-button>
                <div class="avatar-tip">支持选预设图标或上传 JPG/PNG，自动居中裁剪</div>
              </div>
            </div>

            <div class="preset-grid">
              <button
                v-for="item in ROLE_PRESET_AVATARS"
                :key="item.id"
                type="button"
                class="preset-chip"
                :class="{ active: form.avatar === item.id }"
                :title="item.label"
                @click="form.avatar = item.id"
              >
                <span class="preset-badge" :style="{ background: item.bg }">{{ item.emoji }}</span>
                <span class="preset-label">{{ item.label }}</span>
              </button>
            </div>
          </div>
        </el-form-item>

        <div class="form-row">
          <el-form-item label="角色名称" prop="name">
            <el-input
              v-model="form.name"
              maxlength="50"
              placeholder="例如：温柔大姐姐 / 深夜树洞"
            />
          </el-form-item>
          <el-form-item label="语气风格关键词" prop="tone">
            <el-input
              v-model="form.tone"
              maxlength="100"
              placeholder="例如：细腻、幽默、不评判"
            />
          </el-form-item>
        </div>

        <el-form-item label="角色简介" prop="description">
          <el-input
            v-model="form.description"
            maxlength="255"
            placeholder="一句话描述这个角色的特点（可选）"
          />
        </el-form-item>

        <el-form-item label="人设设定（System Prompt）" prop="systemPrompt">
          <el-input
            v-model="form.systemPrompt"
            type="textarea"
            :rows="4"
            maxlength="2000"
            show-word-limit
            placeholder="告诉 AI 它应该扮演谁、如何回应你的情绪..."
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSubmit">
          {{ editingRoleId ? '保存修改' : '创建角色' }}
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createRoleApi, deleteRoleApi, updateRoleApi } from '@/api/role'
import { ROLE_PRESET_AVATARS, compressImageToAvatar } from '@/utils/avatar'
import RoleAvatar from '@/components/RoleAvatar.vue'

const props = defineProps({
  roles: {
    type: Array,
    default: () => []
  },
  currentRoleId: {
    type: Number,
    default: null
  }
})

const emit = defineEmits(['changed', 'select'])

const filterType = ref('all')
const dialogVisible = ref(false)
const editingRoleId = ref(null)
const saving = ref(false)
const formRef = ref(null)
const fileInputRef = ref(null)

const form = reactive({
  name: '',
  avatar: '',
  tone: '',
  description: '',
  systemPrompt: ''
})

const rules = {
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  tone: [{ required: true, message: '请输入语气关键词', trigger: 'blur' }],
  systemPrompt: [{ required: true, message: '请输入人设设定', trigger: 'blur' }]
}

const systemCount = computed(() => props.roles.filter((r) => !r.userId).length)
const customCount = computed(() => props.roles.filter((r) => Boolean(r.userId)).length)

const filteredRoles = computed(() => {
  if (filterType.value === 'system') {
    return props.roles.filter((r) => !r.userId)
  }
  if (filterType.value === 'custom') {
    return props.roles.filter((r) => Boolean(r.userId))
  }
  return props.roles
})

const previewRole = computed(() => ({
  name: form.name || '新角色',
  avatar: form.avatar
}))

function resetForm() {
  form.name = ''
  form.avatar = ''
  form.tone = ''
  form.description = ''
  form.systemPrompt = ''
}

function openCreateDialog() {
  editingRoleId.value = null
  resetForm()
  dialogVisible.value = true
}

function openEditDialog(role) {
  editingRoleId.value = role.id
  form.name = role.name || ''
  form.avatar = role.avatar || ''
  form.tone = role.tone || ''
  form.description = role.description || ''
  form.systemPrompt = role.systemPrompt || ''
  dialogVisible.value = true
}

function triggerUpload() {
  fileInputRef.value?.click()
}

async function handleFileChange(event) {
  const file = event.target.files?.[0]
  event.target.value = ''
  if (!file) return
  try {
    form.avatar = await compressImageToAvatar(file, 160)
  } catch (err) {
    ElMessage.error(err?.message || '图片处理失败')
  }
}

async function handleSubmit() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    const payload = {
      name: form.name,
      avatar: form.avatar,
      tone: form.tone,
      description: form.description,
      systemPrompt: form.systemPrompt
    }
    if (editingRoleId.value) {
      await updateRoleApi(editingRoleId.value, payload)
      ElMessage.success('角色信息已更新')
    } else {
      await createRoleApi(payload)
      ElMessage.success('自定义角色创建成功')
    }
    dialogVisible.value = false
    emit('changed')
  } finally {
    saving.value = false
  }
}

async function handleDelete(roleId) {
  await deleteRoleApi(roleId)
  ElMessage.success('角色已删除')
  emit('changed')
}

function handleSelect(role) {
  emit('select', role)
}
</script>

<style scoped>
.workshop {
  height: 100%;
  overflow-y: auto;
  padding: 24px 32px 36px;
  background: var(--bg-page);
}

.workshop-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
  margin-bottom: 24px;
}

.workshop-header h2 {
  margin: 0;
  font-size: 22px;
  color: var(--text-primary);
}

.workshop-header p {
  margin: 4px 0 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.workshop-controls {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.empty-panel {
  background: var(--bg-card);
  border: 1px solid var(--border-soft);
  border-radius: 20px;
  padding: 56px 24px;
  text-align: center;
  max-width: 520px;
  margin: 36px auto 0;
  box-shadow: 0 4px 18px rgba(92, 65, 45, 0.04);
}

.empty-emoji {
  font-size: 40px;
  margin-bottom: 10px;
}

.empty-panel h3 {
  margin: 0 0 8px;
  font-size: 18px;
  color: var(--text-primary);
}

.empty-panel p {
  margin: 0 0 20px;
  font-size: 13px;
  color: var(--text-secondary);
  line-height: 1.6;
}

.role-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
  gap: 18px;
}

.role-card {
  background: var(--bg-card);
  border: 1.5px solid var(--border-soft);
  border-radius: 18px;
  padding: 20px;
  display: flex;
  flex-direction: column;
  gap: 14px;
  cursor: pointer;
  box-shadow: 0 4px 18px rgba(92, 65, 45, 0.04);
  transition: all 0.2s ease;
}

.role-card:hover {
  border-color: var(--accent-warm);
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(232, 122, 93, 0.12);
}

.role-card.is-active {
  border-color: var(--accent-warm);
  background: #fff7f3;
}

.role-card-header {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.role-header-info {
  min-width: 0;
  flex: 1;
}

.role-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.role-title-row strong {
  font-size: 16px;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-tone {
  margin-top: 4px;
  font-size: 12px;
  color: var(--accent-warm);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.role-desc {
  margin: 0;
  font-size: 13px;
  color: var(--text-secondary);
  line-height: 1.65;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
}

.role-card-footer {
  margin-top: auto;
  padding-top: 12px;
  border-top: 1px dashed var(--border-soft);
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
}

.role-actions {
  display: flex;
  align-items: center;
  gap: 4px;
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.avatar-editor {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.avatar-preview-row {
  display: flex;
  align-items: center;
  gap: 14px;
}

.avatar-upload-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 10px;
}

.hidden-file-input {
  display: none;
}

.avatar-tip {
  width: 100%;
  font-size: 12px;
  color: var(--text-muted);
}

.preset-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 8px;
}

.preset-chip {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 8px;
  border-radius: 10px;
  border: 1.5px solid var(--border-soft);
  background: var(--bg-page);
  cursor: pointer;
  transition: all 0.15s ease;
}

.preset-chip:hover {
  border-color: var(--accent-warm);
}

.preset-chip.active {
  border-color: var(--accent-warm);
  background: #fff3ed;
}

.preset-badge {
  width: 24px;
  height: 24px;
  border-radius: 8px;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  flex-shrink: 0;
}

.preset-label {
  font-size: 12px;
  color: var(--text-primary);
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
</style>
