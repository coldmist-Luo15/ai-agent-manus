<template>
  <div class="home-page">
    <div class="header">
      <h1>鱼皮 AI 应用平台</h1>
      <p>选择一个应用开始体验</p>
    </div>
    <div class="app-list">
      <a-card
        v-for="app in apps"
        :key="app.route"
        hoverable
        class="app-card"
        @click="goTo(app.route)"
      >
        <div class="app-icon">{{ app.icon }}</div>
        <a-card-meta :title="app.title" :description="app.desc" />
      </a-card>
    </div>
  </div>
</template>

<script setup>
import { useRouter } from 'vue-router'

const router = useRouter()

const apps = [
  {
    title: 'AI 恋爱大师',
    desc: '情感倾诉与恋爱建议，专属你的恋爱顾问',
    icon: '💖',
    route: '/love'
  },
  {
    title: 'AI 超级智能体',
    desc: '自主调用工具，帮你完成复杂任务',
    icon: '🤖',
    route: '/manus'
  }
]

function goTo(route) {
  router.push(route)
}
</script>

<style scoped>
.home-page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 20px;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
}

.header {
  text-align: center;
  color: #fff;
  margin-bottom: 48px;
}

.header h1 {
  font-size: 40px;
  margin-bottom: 12px;
}

.header p {
  font-size: 16px;
  opacity: 0.9;
}

.app-list {
  display: flex;
  flex-wrap: wrap;
  gap: 24px;
  justify-content: center;
}

.app-card {
  width: 280px;
  text-align: center;
  border-radius: 12px;
}

.app-icon {
  font-size: 56px;
  margin-bottom: 16px;
}
</style>
