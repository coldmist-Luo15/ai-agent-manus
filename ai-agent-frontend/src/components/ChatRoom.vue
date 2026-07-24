<template>
  <div class="chat-room">
    <!-- 顶部标题栏 -->
    <div class="chat-header">
      <a-button type="text" class="back-btn" @click="goBack">
        ← 返回
      </a-button>
      <div class="chat-title">
        <span class="title-icon">{{ icon }}</span>
        <span>{{ title }}</span>
      </div>
      <div class="chat-sub" v-if="chatId">会话 ID：{{ chatId }}</div>
      <div class="chat-sub" v-else></div>
    </div>

    <!-- 聊天记录区 -->
    <div ref="messageListRef" class="message-list">
      <div v-if="messages.length === 0" class="empty-tip">
        {{ welcome }}
      </div>
      <div
        v-for="(msg, index) in messages"
        :key="index"
        class="message-row"
        :class="msg.role === 'user' ? 'row-user' : 'row-ai'"
      >
        <div class="avatar" :class="msg.role === 'user' ? 'avatar-user' : 'avatar-ai'">
          {{ msg.role === 'user' ? '我' : 'AI' }}
        </div>
        <div class="bubble" :class="msg.role === 'user' ? 'bubble-user' : 'bubble-ai'">
          <span v-if="msg.content">{{ msg.content }}</span>
          <span v-else class="typing">思考中<span class="dot">...</span></span>
        </div>
      </div>

      <!-- 分条模式：等待下一条消息时的独立占位气泡 -->
      <div v-if="waiting" class="message-row row-ai">
        <div class="avatar avatar-ai">AI</div>
        <div class="bubble bubble-ai">
          <span class="typing">思考中<span class="dot">...</span></span>
        </div>
      </div>
    </div>

    <!-- 输入区 -->
    <div class="input-area">
      <a-input
        v-model:value="inputValue"
        :placeholder="loading ? 'AI 正在回复...' : '请输入消息，按回车发送'"
        :disabled="loading"
        size="large"
        @press-enter="handleSend"
      />
      <a-button
        type="primary"
        size="large"
        :loading="loading"
        @click="handleSend"
      >
        发送
      </a-button>
    </div>
  </div>
</template>

<script setup>
import { ref, nextTick, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { message as antMessage } from 'ant-design-vue'

const props = defineProps({
  title: { type: String, required: true },
  icon: { type: String, default: '🤖' },
  welcome: { type: String, default: '开始和 AI 对话吧～' },
  chatId: { type: String, default: '' },
  // 发送函数：(userMessage, handlers) => eventSource
  sendFn: { type: Function, required: true },
  // 分条模式：每次收到消息单独成一条 AI 气泡（智能体每 step 输出一条）。
  // 默认 false（逐 token 累加到同一条气泡，用于恋爱大师这类流式回复）
  separateMessages: { type: Boolean, default: false }
})

const router = useRouter()

const inputValue = ref('')
const loading = ref(false)
// 分条模式下，等待下一条消息到达时显示的占位指示
const waiting = ref(false)
const messages = ref([])
const messageListRef = ref(null)
let currentSource = null

// 滚动到底部
function scrollToBottom() {
  nextTick(() => {
    const el = messageListRef.value
    if (el) {
      el.scrollTop = el.scrollHeight
    }
  })
}

function handleSend() {
  const text = inputValue.value.trim()
  if (!text) {
    return
  }
  if (loading.value) {
    return
  }

  // 追加用户消息
  messages.value.push({ role: 'user', content: text })
  inputValue.value = ''
  loading.value = true

  // 分条模式：不预先占位，每条消息到达时再新建气泡
  // 累加模式：预先追加一条空 AI 气泡，用于逐 token 流式填充
  let aiIndex = -1
  if (!props.separateMessages) {
    messages.value.push({ role: 'ai', content: '' })
    aiIndex = messages.value.length - 1
  }
  // 是否收到过任意内容，用于结束/出错时的兜底提示
  let receivedAny = false
  // 分条模式下先显示等待占位（每条到达后仍可能有下一 step，故保持显示）
  if (props.separateMessages) {
    waiting.value = true
  }
  scrollToBottom()

  currentSource = props.sendFn(text, {
    onMessage: (chunk) => {
      receivedAny = true
      if (props.separateMessages) {
        // 每 step 一条：忽略空串，单独成一条 AI 气泡
        const content = typeof chunk === 'string' ? chunk.trim() : chunk
        if (content) {
          messages.value.push({ role: 'ai', content })
        }
      } else {
        messages.value[aiIndex].content += chunk
      }
      scrollToBottom()
    },
    onError: () => {
      if (props.separateMessages) {
        if (!receivedAny) {
          messages.value.push({ role: 'ai', content: '[对话出错，请稍后重试]' })
        }
      } else if (!messages.value[aiIndex].content) {
        messages.value[aiIndex].content = '[对话出错，请稍后重试]'
      }
      antMessage.error('连接失败，请检查后端服务是否启动')
      waiting.value = false
      loading.value = false
      currentSource = null
    },
    onDone: () => {
      if (props.separateMessages) {
        if (!receivedAny) {
          messages.value.push({ role: 'ai', content: '[未收到回复]' })
        }
      } else if (!messages.value[aiIndex].content) {
        messages.value[aiIndex].content = '[未收到回复]'
      }
      waiting.value = false
      loading.value = false
      currentSource = null
      scrollToBottom()
    }
  })
}

function goBack() {
  router.push('/')
}

// 离开页面时关闭未完成的连接
onBeforeUnmount(() => {
  if (currentSource) {
    currentSource.close()
  }
})
</script>

<style scoped>
.chat-room {
  display: flex;
  flex-direction: column;
  height: 100vh;
  max-width: 900px;
  margin: 0 auto;
  background: #fff;
  box-shadow: 0 0 20px rgba(0, 0, 0, 0.08);
}

.chat-header {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 14px 20px;
  border-bottom: 1px solid #f0f0f0;
  background: #fff;
}

.back-btn {
  font-size: 15px;
}

.chat-title {
  font-size: 18px;
  font-weight: 600;
  display: flex;
  align-items: center;
  gap: 8px;
}

.title-icon {
  font-size: 22px;
}

.chat-sub {
  margin-left: auto;
  color: #999;
  font-size: 12px;
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 24px 20px;
  background: #f7f8fa;
}

.empty-tip {
  text-align: center;
  color: #bbb;
  margin-top: 40px;
  font-size: 14px;
}

.message-row {
  display: flex;
  margin-bottom: 20px;
  gap: 10px;
}

.row-user {
  flex-direction: row-reverse;
}

.avatar {
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  font-size: 14px;
  font-weight: 600;
}

.avatar-user {
  background: #1677ff;
}

.avatar-ai {
  background: #ff6b9d;
}

.bubble {
  max-width: 70%;
  padding: 10px 14px;
  border-radius: 10px;
  font-size: 15px;
  line-height: 1.6;
  word-break: break-word;
  white-space: pre-wrap;
}

.bubble-user {
  background: #1677ff;
  color: #fff;
  border-top-right-radius: 2px;
}

.bubble-ai {
  background: #fff;
  color: #333;
  border: 1px solid #eee;
  border-top-left-radius: 2px;
}

.typing {
  color: #999;
}

.dot {
  animation: blink 1.2s infinite;
}

@keyframes blink {
  0%,
  100% {
    opacity: 0.2;
  }
  50% {
    opacity: 1;
  }
}

.input-area {
  display: flex;
  gap: 12px;
  padding: 16px 20px;
  border-top: 1px solid #f0f0f0;
  background: #fff;
}
</style>
