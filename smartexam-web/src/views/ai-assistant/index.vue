<template>
  <div class="page ai-page">
    <PageHeader title="智能助手" desc="基于大语言模型的课程问答助手，可辅助理解概念与组织答题思路">
      <template #actions>
        <el-tag v-if="status" size="small" effect="plain" :type="status.available ? 'success' : 'info'">
          {{ status.available ? '模型服务在线' : '模型服务离线' }}
        </el-tag>
        <span v-if="status?.model" class="muted small">{{ status.model }}</span>
        <el-button :icon="Delete" :disabled="messages.length <= 1" @click="clearSession">清空会话</el-button>
      </template>
    </PageHeader>

    <div class="card-block chat-card">
      <div ref="scrollRef" class="chat-body">
        <div class="chat-date">智考云 · 智能学习助手</div>

        <div
          v-for="(message, index) in messages"
          :key="message.id"
          class="message-row"
          :class="message.role === 'user' ? 'is-user' : 'is-assistant'"
        >
          <div v-if="message.role === 'assistant'" class="avatar assistant-avatar">AI</div>
          <div class="message-main">
            <div class="bubble" :class="{ 'is-error': message.error }">
              <div class="bubble-text">{{ message.content }}</div>
            </div>
            <div v-if="message.fallback" class="fallback-note">本地规则引擎回答</div>
            <div v-if="message.suggestions && message.suggestions.length" class="suggestion-row">
              <button
                v-for="(suggestion, sIndex) in message.suggestions"
                :key="sIndex"
                type="button"
                class="suggestion-chip"
                :disabled="sending"
                @click="send(suggestion)"
              >
                {{ suggestion }}
              </button>
            </div>
          </div>
          <div v-if="message.role === 'user'" class="avatar user-avatar">{{ userStore.avatarText }}</div>
        </div>

        <div v-if="sending" class="message-row is-assistant">
          <div class="avatar assistant-avatar">AI</div>
          <div class="message-main">
            <div class="bubble typing">
              <span class="typing-dot"></span>
              <span class="typing-dot"></span>
              <span class="typing-dot"></span>
            </div>
          </div>
        </div>

        <div v-if="messages.length <= 1" class="recommend-block">
          <div class="recommend-title">你可以这样问</div>
          <button
            v-for="question in recommendedQuestions"
            :key="question"
            type="button"
            class="recommend-item"
            @click="send(question)"
          >
            <el-icon><ChatLineSquare /></el-icon>
            <span>{{ question }}</span>
            <el-icon class="recommend-arrow"><ArrowRight /></el-icon>
          </button>
        </div>
      </div>

      <div class="chat-input-area">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          resize="none"
          maxlength="1000"
          placeholder="输入你的问题，Enter 发送，Shift + Enter 换行"
          @keydown.enter.exact.prevent="send()"
        />
        <div class="input-actions">
          <span class="muted small">回答由大模型生成，请注意甄别与复核</span>
          <el-button type="primary" :loading="sending" :disabled="!input.trim()" @click="send()">
            <el-icon><Promotion /></el-icon>发送
          </el-button>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Delete, Promotion, ChatLineSquare, ArrowRight } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import { useUserStore } from '@/stores/user'
import { fetchAiStatus, chatWithAi } from '@/api/ai'
import { shortId } from '@/utils/format'

const userStore = useUserStore()

const scrollRef = ref(null)
const input = ref('')
const sending = ref(false)
const status = ref(null)
const sessionId = ref(shortId())
const messages = ref([])

const recommendedQuestions = [
  '什么事例驱动过程模型',
  '数据库第三范式怎么判断',
  '怎么组织简答题答案'
]

const welcomeMessage = {
  id: shortId(),
  role: 'assistant',
  content:
    '你好，我是智考云智能助手。我可以帮你梳理课程概念、分析题目考点，也能给出简答题的作答框架。请选择下面的示例问题，或直接输入你想问的内容。',
  fallback: false,
  suggestions: []
}

messages.value = [welcomeMessage]

function scrollToBottom() {
  nextTick(() => {
    const el = scrollRef.value
    if (el) el.scrollTop = el.scrollHeight
  })
}

async function loadStatus() {
  try {
    const data = await fetchAiStatus()
    status.value = data || null
  } catch (e) {
    status.value = { available: false, model: '' }
  }
}

async function send(text) {
  const content = String(text !== undefined ? text : input.value).trim()
  if (!content || sending.value) return

  messages.value.push({ id: shortId(), role: 'user', content })
  input.value = ''
  sending.value = true
  scrollToBottom()

  try {
    const data = await chatWithAi({ sessionId: sessionId.value, message: content })
    if (data?.sessionId) sessionId.value = data.sessionId
    messages.value.push({
      id: shortId(),
      role: 'assistant',
      content: data?.reply || '抱歉，本次未能生成回答，请稍后重试。',
      fallback: Boolean(data?.fallback),
      suggestions: Array.isArray(data?.suggestions) ? data.suggestions : []
    })
  } catch (e) {
    messages.value.push({
      id: shortId(),
      role: 'assistant',
      content: '回答生成失败，请检查网络连接或稍后重试。',
      fallback: false,
      error: true,
      suggestions: []
    })
  } finally {
    sending.value = false
    scrollToBottom()
  }
}

function clearSession() {
  ElMessageBox.confirm('清空后将开始新的对话，历史消息不再显示，确认清空？', '清空会话', {
    type: 'warning',
    confirmButtonText: '清空',
    cancelButtonText: '取消'
  })
    .then(() => {
      messages.value = [
        {
          ...welcomeMessage,
          id: shortId()
        }
      ]
      sessionId.value = shortId()
      input.value = ''
      ElMessage.success('已开始新的会话')
    })
    .catch(() => {})
}

onMounted(() => {
  loadStatus()
  scrollToBottom()
})
</script>

<style scoped>
.chat-card {
  display: flex;
  flex-direction: column;
  height: calc(100vh - 210px);
  min-height: 520px;
  overflow: hidden;
}

.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 22px 26px 10px;
  background: #fbfcfe;
}

.chat-date {
  text-align: center;
  font-size: 11px;
  color: #a3acba;
  margin-bottom: 22px;
}

.message-row {
  display: flex;
  gap: 10px;
  margin-bottom: 20px;
  align-items: flex-start;
}

.message-row.is-user {
  justify-content: flex-end;
}

.avatar {
  width: 30px;
  height: 30px;
  flex: none;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 12px;
  font-weight: 600;
}

.assistant-avatar {
  background: #1f6feb;
  color: #fff;
  letter-spacing: 0.5px;
}

.user-avatar {
  background: #e8f0fe;
  color: var(--brand);
  border-radius: 50%;
}

.message-main {
  max-width: min(680px, 76%);
  min-width: 0;
}

.bubble {
  padding: 11px 16px;
  border-radius: 8px;
  background: #fff;
  border: 1px solid #e6eaf1;
  font-size: 13px;
  line-height: 1.85;
  color: var(--text-main);
  box-shadow: 0 1px 2px rgba(16, 24, 40, 0.03);
}

.message-row.is-user .bubble {
  background: #1f6feb;
  border-color: #1f6feb;
  color: #fff;
}

.bubble.is-error {
  background: #fff7f7;
  border-color: #fbd3d3;
  color: #b42318;
}

.bubble-text {
  white-space: pre-wrap;
  word-break: break-word;
}

.fallback-note {
  margin-top: 6px;
  font-size: 11px;
  color: #9aa4b2;
}

.suggestion-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 10px;
}

.suggestion-chip {
  padding: 5px 11px;
  border: 1px solid #d9e6fb;
  border-radius: 14px;
  background: #f7faff;
  color: var(--brand);
  font-size: 12px;
  cursor: pointer;
  font-family: inherit;
}

.suggestion-chip:hover {
  background: #eef5ff;
}

.typing {
  display: flex;
  align-items: center;
  gap: 4px;
  padding: 14px 16px;
}

.typing-dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #b6c0d0;
  animation: typing 1.2s infinite ease-in-out;
}

.typing-dot:nth-child(2) {
  animation-delay: 0.15s;
}

.typing-dot:nth-child(3) {
  animation-delay: 0.3s;
}

@keyframes typing {
  0%,
  60%,
  100% {
    opacity: 0.35;
    transform: translateY(0);
  }
  30% {
    opacity: 1;
    transform: translateY(-3px);
  }
}

.recommend-block {
  margin: 4px 0 18px 40px;
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-width: 560px;
}

.recommend-title {
  font-size: 11px;
  color: #a3acba;
  margin-bottom: 2px;
}

.recommend-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 14px;
  border: 1px solid #e6eaf1;
  border-radius: 6px;
  background: #fff;
  cursor: pointer;
  font-family: inherit;
  font-size: 12px;
  color: var(--text-regular);
  text-align: left;
}

.recommend-item:hover {
  border-color: #c9dcf9;
  color: var(--brand);
  background: #fbfdff;
}

.recommend-item span {
  flex: 1;
}

.recommend-arrow {
  color: #c2cad6;
  font-size: 12px;
}

.chat-input-area {
  flex: none;
  border-top: 1px solid #eef1f6;
  padding: 14px 20px 12px;
  background: #fff;
}

.chat-input-area :deep(.el-textarea__inner) {
  font-family: inherit;
  font-size: 13px;
  line-height: 1.7;
  box-shadow: none;
  border: 1px solid #e2e8f0;
  border-radius: 6px;
  padding: 9px 12px;
}

.chat-input-area :deep(.el-textarea__inner:focus) {
  border-color: #bcd4f9;
}

.input-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-top: 10px;
}
</style>
