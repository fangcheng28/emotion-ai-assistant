<template>
  <el-dialog
    :model-value="visible"
    title="AI 角色与语气工坊"
    width="680px"
    destroy-on-close
    @update:model-value="emit('update:visible', $event)"
  >
    <div class="role-dialog-body">
      <div class="role-list-section">
        <div class="section-header">
          <span>可用角色（{{ roles.length }}）</span>
          <el-button type="primary" size="small" plain @click="showCreate = !showCreate">
            {{ showCreate ? '收起新建表单' : '+ 新建自定义角色' }}
          </el-button>
        </div>

        <el-collapse-transition>
          <el-form
            v-if="showCreate"
            ref="formRef"
            :model="form"
            :rules="rules"
            label-position="top"
            class="create-role-box"
          >
            <div class="form-row">
              <el-form-item label="角色名称" prop="name">
                <el-input v-model="form.name" placeholder="例如：温柔大姐姐 / 深夜树洞" />
              </el-form-item>
              <el-form-item label="语气风格关键词" prop="tone">
                <el-input v-model="form.tone" placeholder="例如：细腻、幽默、不评判" />
              </el-form-item>
            </div>
            <el-form-item label="角色简介" prop="description">
              <el-input v-model="form.description" placeholder="一句话描述这个角色的特点（可选）" />
            </el-form-item>
            <el-form-item label="人设设定（System Prompt）" prop="systemPrompt">
              <el-input
                v-model="form.systemPrompt"
                type="textarea"
                :rows="3"
                placeholder="告诉 AI 它应该扮演谁、如何回应你的情绪..."
              />
            </el-form-item>
            <div class="form-actions">
              <el-button @click="showCreate = false">取消</el-button>
              <el-button type="primary" :loading="creating" @click="handleCreate">保存角色</el-button>
            </div>
          </el-form>
        </el-collapse-transition>

        <div class="role-cards">
          <div
            v-for="role in roles"
            :key="role.id"
            class="role-card"
            :class="{ 'is-active': role.id === currentRoleId }"
            @click="handleSelect(role)"
          >
            <div class="role-card-top">
              <div class="role-title-row">
                <strong>{{ role.name }}</strong>
                <el-tag size="small" :type="role.userId ? 'warning' : 'info'" effect="plain">
                  {{ role.userId ? '自定义' : '系统预设' }}
                </el-tag>
              </div>
              <el-popconfirm
                v-if="role.userId"
                title="确认删除这个自定义角色吗？"
                confirm-button-text="删除"
                cancel-button-text="取消"
                @confirm="handleDelete(role.id)"
              >
                <template #reference>
                  <el-button link type="danger" size="small" @click.stop>删除</el-button>
                </template>
              </el-popconfirm>
            </div>
            <div class="role-tone">语气：{{ role.tone }}</div>
            <div v-if="role.description" class="role-desc">{{ role.description }}</div>
            <div class="role-card-footer">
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
    </div>
  </el-dialog>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createRoleApi, deleteRoleApi } from '@/api/role'

const props = defineProps({
  visible: Boolean,
  roles: {
    type: Array,
    default: () => []
  },
  currentRoleId: {
    type: Number,
    default: null
  }
})

const emit = defineEmits(['update:visible', 'changed', 'select'])

const showCreate = ref(false)
const creating = ref(false)
const formRef = ref(null)

const form = reactive({
  name: '',
  tone: '',
  description: '',
  systemPrompt: ''
})

const rules = {
  name: [{ required: true, message: '请输入角色名称', trigger: 'blur' }],
  tone: [{ required: true, message: '请输入语气关键词', trigger: 'blur' }],
  systemPrompt: [{ required: true, message: '请输入人设设定', trigger: 'blur' }]
}

async function handleCreate() {
  const valid = await formRef.value?.validate().catch(() => false)
  if (!valid) return

  creating.value = true
  try {
    await createRoleApi({ ...form })
    ElMessage.success('自定义角色创建成功')
    form.name = ''
    form.tone = ''
    form.description = ''
    form.systemPrompt = ''
    showCreate.value = false
    emit('changed')
  } finally {
    creating.value = false
  }
}

async function handleDelete(roleId) {
  await deleteRoleApi(roleId)
  ElMessage.success('角色已删除')
  emit('changed')
}

function handleSelect(role) {
  if (role.id === props.currentRoleId) {
    emit('update:visible', false)
    return
  }
  emit('select', role)
}
</script>

<style scoped>
.section-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  font-weight: 600;
  color: var(--text-primary);
}

.create-role-box {
  background: #faf5ee;
  border: 1px solid var(--border-soft);
  border-radius: 14px;
  padding: 16px;
  margin-bottom: 16px;
}

.form-row {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
}

.form-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
}

.role-cards {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  max-height: 360px;
  overflow-y: auto;
}

.role-card {
  background: var(--bg-card);
  border: 1.5px solid var(--border-soft);
  border-radius: 14px;
  padding: 14px;
  display: flex;
  flex-direction: column;
  cursor: pointer;
  transition: all 0.18s ease;
}

.role-card:hover {
  border-color: var(--accent-warm);
  transform: translateY(-1px);
  box-shadow: 0 6px 16px rgba(232, 122, 93, 0.1);
}

.role-card.is-active {
  border-color: var(--accent-warm);
  background: #fff6f2;
}

.role-card-footer {
  margin-top: auto;
  padding-top: 10px;
  display: flex;
  justify-content: flex-end;
}

.role-card-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 6px;
}

.role-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.role-tone {
  font-size: 12px;
  color: var(--accent-warm);
  margin-bottom: 6px;
}

.role-desc {
  font-size: 12px;
  color: var(--text-secondary);
  line-height: 1.5;
}
</style>
