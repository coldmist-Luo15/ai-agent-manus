import { BASE_URL } from '../config'

/**
 * SSE 流式调用 AI 恋爱大师
 * 对应后端 GET /ai/love_app/chat/sse
 *
 * @param {string} message 用户消息
 * @param {string} chatId  会话 id
 * @param {object} handlers 回调 { onMessage, onError, onDone }
 * @returns {EventSource} 返回连接实例，供外部关闭
 */
export function chatWithLoveAppSse(message, chatId, { onMessage, onError, onDone }) {
  const url = `${BASE_URL}/ai/love_app/chat/sse?message=${encodeURIComponent(
    message
  )}&chatId=${encodeURIComponent(chatId)}`
  return createSse(url, { onMessage, onError, onDone })
}

/**
 * SSE 流式调用 AI 超级智能体 Manus
 * 对应后端 GET /ai/manus/chat
 *
 * @param {string} message 用户消息
 * @param {object} handlers 回调 { onMessage, onError, onDone }
 * @returns {EventSource} 返回连接实例，供外部关闭
 */
export function chatWithManusSse(message, { onMessage, onError, onDone }) {
  const url = `${BASE_URL}/ai/manus/chat?message=${encodeURIComponent(message)}`
  return createSse(url, { onMessage, onError, onDone })
}

/**
 * 创建 EventSource 连接的通用方法
 * 后端流结束时会关闭连接，此时 EventSource 会触发 error，
 * 需借助 readyState 区分「正常结束」与「真实报错」
 */
function createSse(url, { onMessage, onError, onDone }) {
  const eventSource = new EventSource(url)
  // 是否已收到过消息：用于区分「流正常结束」与「连接一开始就失败」
  let received = false

  eventSource.onmessage = (event) => {
    received = true
    // 后端每个 chunk 通过 data 字段推送
    onMessage && onMessage(event.data)
  }

  // 后端流结束会关闭连接，EventSource 随即触发 error 并尝试自动重连，
  // 这里统一主动关闭：收到过消息即视为正常结束，否则视为连接失败
  eventSource.onerror = (event) => {
    eventSource.close()
    if (received) {
      onDone && onDone()
    } else {
      onError && onError(event)
    }
  }

  return eventSource
}
