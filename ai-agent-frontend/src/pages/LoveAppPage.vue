<template>
  <ChatRoom
    title="AI 恋爱大师"
    icon="💖"
    welcome="我是你的恋爱顾问，有什么情感困惑都可以和我聊聊～"
    :chat-id="chatId"
    :send-fn="sendFn"
  />
</template>

<script setup>
import { ref } from 'vue'
import ChatRoom from '../components/ChatRoom.vue'
import { chatWithLoveAppSse } from '../api/ai'

// 进入页面自动生成会话 id，区分不同会话
const chatId = ref(generateChatId())

function generateChatId() {
  // 优先使用原生 randomUUID，降级用时间戳 + 随机数
  if (typeof crypto !== 'undefined' && crypto.randomUUID) {
    return crypto.randomUUID()
  }
  return `${Date.now()}-${Math.floor(Math.random() * 100000)}`
}

// 传给 ChatRoom 的发送函数，携带当前会话 id
function sendFn(message, handlers) {
  return chatWithLoveAppSse(message, chatId.value, handlers)
}
</script>
