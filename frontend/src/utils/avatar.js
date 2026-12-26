export const PRESET_AVATARS = [
  { id: 'preset:sun', emoji: '☀️', label: '暖阳', bg: 'linear-gradient(135deg, #fde3d8, #f9c89b)' },
  { id: 'preset:cat', emoji: '🐱', label: '橘猫', bg: 'linear-gradient(135deg, #ffe5cc, #f6b98e)' },
  { id: 'preset:bear', emoji: '🐻', label: '小熊', bg: 'linear-gradient(135deg, #f3e1d0, #d8b59a)' },
  { id: 'preset:flower', emoji: '🌸', label: '樱花', bg: 'linear-gradient(135deg, #fde2eb, #f3bfd4)' },
  { id: 'preset:star', emoji: '✨', label: '星光', bg: 'linear-gradient(135deg, #ebe6fb, #d1c4f6)' },
  { id: 'preset:tea', emoji: '🍵', label: '清茶', bg: 'linear-gradient(135deg, #e1f2e6, #b7dfc5)' }
]

export const ROLE_PRESET_AVATARS = [
  { id: 'role:healer', emoji: '🌸', label: '温柔治愈', bg: 'linear-gradient(135deg, #fde2eb, #f6c2d7)' },
  { id: 'role:pal', emoji: '😜', label: '幽默损友', bg: 'linear-gradient(135deg, #ffebc7, #f8c67c)' },
  { id: 'role:mentor', emoji: '🦉', label: '理性导师', bg: 'linear-gradient(135deg, #e4e8fb, #becaf6)' },
  { id: 'role:sunny', emoji: '☀️', label: '元气太阳', bg: 'linear-gradient(135deg, #fde3d8, #f7b993)' },
  { id: 'role:moon', emoji: '🌙', label: '深夜树洞', bg: 'linear-gradient(135deg, #e8e2fa, #c6b8f2)' },
  { id: 'role:cat', emoji: '🐱', label: '软萌猫咪', bg: 'linear-gradient(135deg, #ffe5cc, #f6b98e)' },
  { id: 'role:tea', emoji: '🍵', label: '静心茶友', bg: 'linear-gradient(135deg, #e1f2e6, #b7dfc5)' },
  { id: 'role:star', emoji: '✨', label: '灵感星光', bg: 'linear-gradient(135deg, #fff1cc, #f5d38c)' }
]

const SYSTEM_ROLE_FALLBACK_AVATAR = {
  温柔治愈师: 'role:healer',
  幽默损友: 'role:pal',
  理性导师: 'role:mentor',
  元气加油站: 'role:sunny'
}

export function parseAvatar(avatar) {
  if (!avatar) return { type: 'initial' }
  if (avatar.startsWith('preset:')) {
    const found = PRESET_AVATARS.find((item) => item.id === avatar)
    if (found) {
      return { type: 'preset', ...found }
    }
    return { type: 'initial' }
  }
  if (avatar.startsWith('data:image/') || avatar.startsWith('http://') || avatar.startsWith('https://')) {
    return { type: 'image', src: avatar }
  }
  return { type: 'initial' }
}

export function parseRoleAvatar(role) {
  const rawAvatar = role?.avatar || (role?.name ? SYSTEM_ROLE_FALLBACK_AVATAR[role.name] : '')
  if (rawAvatar) {
    if (rawAvatar.startsWith('role:') || rawAvatar.startsWith('preset:')) {
      const found =
        ROLE_PRESET_AVATARS.find((item) => item.id === rawAvatar) ||
        PRESET_AVATARS.find((item) => item.id === rawAvatar)
      if (found) {
        return { type: 'preset', ...found }
      }
    }
    if (
      rawAvatar.startsWith('data:image/') ||
      rawAvatar.startsWith('http://') ||
      rawAvatar.startsWith('https://')
    ) {
      return { type: 'image', src: rawAvatar }
    }
  }
  return {
    type: 'initial',
    text: (role?.name || 'AI').trim().slice(0, 1).toUpperCase(),
    bg: 'linear-gradient(135deg, #fde3d8, #eae4fb)'
  }
}

/**
 * 将本地上传的图片居中裁剪为正方形并压缩为轻量 JPEG DataURL
 */
export function compressImageToAvatar(file, size = 160) {
  return new Promise((resolve, reject) => {
    if (!file || !file.type.startsWith('image/')) {
      reject(new Error('请选择图片文件'))
      return
    }
    if (file.size > 5 * 1024 * 1024) {
      reject(new Error('图片大小不能超过 5MB'))
      return
    }

    const reader = new FileReader()
    reader.onerror = () => reject(new Error('图片读取失败'))
    reader.onload = () => {
      const img = new Image()
      img.onerror = () => reject(new Error('图片解析失败'))
      img.onload = () => {
        const canvas = document.createElement('canvas')
        canvas.width = size
        canvas.height = size
        const ctx = canvas.getContext('2d')

        const minSide = Math.min(img.width, img.height)
        const sx = (img.width - minSide) / 2
        const sy = (img.height - minSide) / 2

        ctx.drawImage(img, sx, sy, minSide, minSide, 0, 0, size, size)
        const dataUrl = canvas.toDataURL('image/jpeg', 0.85)
        resolve(dataUrl)
      }
      img.src = reader.result
    }
    reader.readAsDataURL(file)
  })
}
