<template>
  <span class="role-avatar" :style="avatarStyle" :title="role?.name || 'AI 陪伴助手'">
    <img v-if="parsed.type === 'image'" :src="parsed.src" :alt="role?.name || '角色头像'" />
    <span v-else-if="parsed.type === 'preset'" class="role-avatar-emoji" :style="emojiStyle">
      {{ parsed.emoji }}
    </span>
    <span v-else class="role-avatar-initial" :style="initialStyle">
      {{ parsed.text }}
    </span>
  </span>
</template>

<script setup>
import { computed } from 'vue'
import { parseRoleAvatar } from '@/utils/avatar'

const props = defineProps({
  role: {
    type: Object,
    default: null
  },
  size: {
    type: Number,
    default: 40
  },
  radius: {
    type: String,
    default: '50%'
  }
})

const parsed = computed(() => parseRoleAvatar(props.role))

const avatarStyle = computed(() => ({
  width: `${props.size}px`,
  height: `${props.size}px`,
  borderRadius: props.radius,
  background: parsed.value.type === 'image' ? 'transparent' : parsed.value.bg
}))

const emojiStyle = computed(() => ({
  fontSize: `${Math.max(12, Math.round(props.size * 0.54))}px`
}))

const initialStyle = computed(() => ({
  fontSize: `${Math.max(12, Math.round(props.size * 0.44))}px`
}))
</script>

<style scoped>
.role-avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  overflow: hidden;
  user-select: none;
  box-shadow: 0 2px 8px rgba(92, 65, 45, 0.08);
}

.role-avatar img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.role-avatar-emoji {
  line-height: 1;
}

.role-avatar-initial {
  font-weight: 700;
  color: var(--accent-warm);
  line-height: 1;
}
</style>
