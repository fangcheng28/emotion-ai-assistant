import { clearAuth, getToken } from '@/utils/auth'

/**
 * 基于原生 fetch + ReadableStream 的 POST SSE 流式对话客户端
 * 事件约定：
 * - event: emotion -> { userMessageId, sessionTitle, emotion }
 * - event: delta   -> { content }
 * - event: done    -> { aiMessageId, sessionTitle }
 * - event: error   -> { message }
 */
export async function streamChatApi({
  sessionId,
  content,
  signal,
  onEmotion,
  onDelta,
  onDone,
  onError,
  onUnauthorized
}) {
  const token = getToken()
  const response = await fetch('/api/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Accept: 'text/event-stream',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({ sessionId, content }),
    signal
  })

  if (response.status === 401) {
    clearAuth()
    onUnauthorized?.('登录已过期，请重新登录')
    return
  }

  const contentType = response.headers.get('content-type') || ''
  if (!response.ok || contentType.includes('application/json')) {
    const errBody = await response.json().catch(() => null)
    const msg = errBody?.msg || `请求失败 (${response.status})`
    onError?.(msg)
    return
  }

  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''

  while (true) {
    const { done, value } = await reader.read()
    if (done) break

    buffer += decoder.decode(value, { stream: true })
    // 兼容 \r\n\r\n 与 \n\n 事件分隔
    const blocks = buffer.split(/\r?\n\r?\n/)
    buffer = blocks.pop() || ''

    for (const block of blocks) {
      dispatchSseBlock(block, { onEmotion, onDelta, onDone, onError })
    }
  }

  if (buffer.trim()) {
    dispatchSseBlock(buffer, { onEmotion, onDelta, onDone, onError })
  }
}

function dispatchSseBlock(block, handlers) {
  let eventName = 'message'
  const dataLines = []

  for (const line of block.split(/\r?\n/)) {
    if (line.startsWith('event:')) {
      eventName = line.slice(6).trim()
    } else if (line.startsWith('data:')) {
      dataLines.push(line.slice(5).trim())
    }
  }

  if (dataLines.length === 0) return
  const rawData = dataLines.join('\n')

  let parsed = rawData
  try {
    parsed = JSON.parse(rawData)
  } catch {
    // 保留原始文本
  }

  if (eventName === 'emotion') {
    handlers.onEmotion?.(parsed)
  } else if (eventName === 'delta') {
    handlers.onDelta?.(parsed?.content ?? '')
  } else if (eventName === 'done') {
    handlers.onDone?.(parsed)
  } else if (eventName === 'error') {
    handlers.onError?.(parsed?.message || 'AI 回复生成失败')
  }
}
