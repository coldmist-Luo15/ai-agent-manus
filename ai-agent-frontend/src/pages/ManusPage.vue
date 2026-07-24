<template>
  <ChatRoom
    title="AI 超级智能体"
    icon="🤖"
    welcome="我是超级智能体，可以自主调用工具帮你完成复杂任务～"
    :send-fn="sendFn"
    :separate-messages="true"
  />
</template>

<script setup>
import ChatRoom from '../components/ChatRoom.vue'
import { chatWithManusSse } from '../api/ai'

// Manus 接口不需要 chatId
function sendFn(message, handlers) {
  return chatWithManusSse(message, handlers)
}
</script>
