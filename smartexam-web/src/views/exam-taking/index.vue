<template>
  <div class="take-page">
    <header class="take-topbar">
      <div class="take-topbar-left">
        <div class="take-logo">智</div>
        <div class="take-title-wrap">
          <div class="take-title">{{ examTitle || '在线考试' }}</div>
          <div class="take-sub">
            <span>共 {{ questions.length }} 题</span>
            <span class="sep">·</span>
            <span>已答 {{ answeredCount }} 题</span>
            <span class="sep">·</span>
            <span>满分 {{ paper?.totalScore ?? '-' }} 分</span>
          </div>
        </div>
      </div>

      <div class="take-topbar-right">
        <div class="save-status" :class="{ saving: saving }">
          <el-icon><component :is="saving ? 'Loading' : 'Select'" /></el-icon>
          <span>{{ saveStatus }}</span>
        </div>
        <div class="countdown" :class="{ warning: remaining <= 300 }">
          <el-icon><Timer /></el-icon>
          <span class="num">{{ countdownText }}</span>
        </div>
        <el-button type="primary" :loading="submitting" @click="handleSubmit(false)">交卷</el-button>
      </div>
    </header>

    <div v-if="loading" class="take-loading">
      <el-icon class="is-loading loading-icon"><Loading /></el-icon>
      <span>正在准备试卷，请稍候…</span>
    </div>

    <div v-else-if="loadError" class="take-loading">
      <el-empty :description="loadError" :image-size="100">
        <el-button type="primary" @click="$router.replace('/my-exams')">返回我的考试</el-button>
      </el-empty>
    </div>

    <main v-else class="take-body">
      <section class="question-area">
        <div
          v-for="(question, index) in questions"
          :id="`question-${question.id}`"
          :key="question.id"
          :ref="(el) => setQuestionRef(el, index)"
          class="take-question"
          :class="{ 'is-current': index === currentIndex }"
        >
          <div class="question-head">
            <span class="q-index">{{ index + 1 }}</span>
            <el-tag size="small" effect="plain" :type="questionTypeTag(question.type)">
              {{ question.typeName || questionTypeLabel(question.type) }}
            </el-tag>
            <span class="q-score num">{{ question.score ?? 0 }} 分</span>
            <el-button
              link
              :type="marked[question.id] ? 'warning' : 'info'"
              class="mark-btn"
              @click="toggleMark(question.id)"
            >
              <el-icon><Flag /></el-icon>{{ marked[question.id] ? '已标记' : '标记' }}
            </el-button>
          </div>

          <div class="q-stem">{{ question.stem }}</div>

          <div class="q-body">
            <template v-if="question.type === 'SINGLE' || question.type === 'JUDGE'">
              <el-radio-group v-model="answers[question.id]" class="take-options">
                <el-radio
                  v-for="option in displayOptions(question)"
                  :key="option.key"
                  :value="option.key"
                  class="take-option"
                >
                  <span class="option-badge">{{ option.key }}</span>
                  <span class="option-text">{{ option.text }}</span>
                </el-radio>
              </el-radio-group>
            </template>

            <template v-else-if="question.type === 'MULTI'">
              <el-checkbox-group v-model="answers[question.id]" class="take-options">
                <el-checkbox
                  v-for="option in displayOptions(question)"
                  :key="option.key"
                  :value="option.key"
                  class="take-option"
                >
                  <span class="option-badge">{{ option.key }}</span>
                  <span class="option-text">{{ option.text }}</span>
                </el-checkbox>
              </el-checkbox-group>
            </template>

            <template v-else-if="question.type === 'BLANK'">
              <el-input
                v-model="answers[question.id]"
                placeholder="请输入答案，多个空可用分号分隔"
                maxlength="500"
                clearable
              />
            </template>

            <template v-else>
              <el-input
                v-model="answers[question.id]"
                type="textarea"
                :rows="5"
                maxlength="2000"
                show-word-limit
                placeholder="请输入你的作答内容"
              />
            </template>
          </div>
        </div>
      </section>

      <aside class="side-area">
        <div class="card-block answer-card">
          <div class="card-head">
            <span class="card-title">答题卡</span>
            <span class="card-sub">{{ answeredCount }} / {{ questions.length }}</span>
          </div>
          <div class="answer-card-body">
            <div class="answer-grid">
              <button
                v-for="(question, index) in questions"
                :key="question.id"
                type="button"
                class="answer-cell"
                :class="{
                  'is-answered': hasAnswer(question.id),
                  'is-marked': marked[question.id],
                  'is-current': index === currentIndex
                }"
                @click="jumpTo(index)"
              >
                {{ index + 1 }}
              </button>
            </div>

            <div class="legend">
              <span><i class="dot answered"></i>已答</span>
              <span><i class="dot"></i>未答</span>
              <span><i class="dot marked"></i>已标记</span>
            </div>

            <div class="answer-summary">
              <div><span>未答题</span><b class="num">{{ questions.length - answeredCount }}</b></div>
              <div><span>已标记</span><b class="num">{{ markedCount }}</b></div>
            </div>

            <el-button type="primary" class="side-submit" :loading="submitting" @click="handleSubmit(false)">
              交卷并结束考试
            </el-button>
            <div class="side-tip">交卷后不可修改答案，请确认全部作答完成。</div>
          </div>
        </div>

        <div class="card-block take-notice">
          <div class="card-head"><span class="card-title">考试须知</span></div>
          <div class="card-body notice-body">
            <p>1. 系统每 30 秒自动保存一次答案，切换题目时也会保存。</p>
            <p>2. 离开考试页面将被记录，切屏次数过多可能影响成绩认定。</p>
            <p>3. 倒计时结束系统将自动交卷。</p>
          </div>
        </div>
      </aside>
    </main>

    <footer v-if="!loading && !loadError" class="take-footer">
      <div class="footer-left">
        <span class="muted small">第 {{ currentIndex + 1 }} / {{ questions.length }} 题</span>
      </div>
      <div class="footer-right">
        <el-button :disabled="currentIndex === 0" @click="goTo(currentIndex - 1)">
          <el-icon><ArrowLeft /></el-icon>上一题
        </el-button>
        <el-button :disabled="currentIndex >= questions.length - 1" @click="goTo(currentIndex + 1)">
          下一题<el-icon><ArrowRight /></el-icon>
        </el-button>
        <el-button type="primary" plain :disabled="currentIndex >= questions.length - 1" @click="goTo(currentIndex + 1)">
          保存并下一题
        </el-button>
      </div>
    </footer>

    <el-dialog
      v-model="resultVisible"
      title="交卷成功"
      width="440px"
      :close-on-click-modal="false"
      :show-close="false"
    >
      <div class="result-body">
        <div class="result-score">
          <span class="result-value">{{ formatScore(result?.totalScore) }}</span>
          <span class="result-unit">分</span>
        </div>
        <div class="result-meta">
          <div><span>客观题得分</span><b>{{ formatScore(result?.objectiveScore) }}</b></div>
          <div><span>主观题得分</span><b>{{ formatScore(result?.subjectiveScore) }}</b></div>
          <div><span>待阅主观题</span><b>{{ result?.pendingReview ?? 0 }} 题</b></div>
        </div>
        <div class="result-tip">
          {{ Number(result?.pendingReview) > 0 ? '主观题需教师阅卷，最终成绩以教师评定为准。' : '试卷已完成阅卷，可查看成绩报告。' }}
        </div>
      </div>
      <template #footer>
        <el-button @click="goMyExams">返回我的考试</el-button>
        <el-button type="primary" @click="goMyScores">查看我的成绩</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter, onBeforeRouteLeave } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Timer, Flag, ArrowLeft, ArrowRight, Loading } from '@element-plus/icons-vue'
import { startExam, fetchRecord, saveRecord, reportSwitch, submitRecord } from '@/api/exam'
import {
  formatScore,
  formatSeconds,
  questionTypeLabel,
  questionTypeTag
} from '@/utils/format'

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const loadError = ref('')
const recordId = ref(null)
const examTitle = ref('')
const paper = ref(null)
const questions = ref([])
const answers = reactive({})
const marked = reactive({})
const markTick = ref(0)
const currentIndex = ref(0)
const remaining = ref(0)
const saving = ref(false)
const saveStatus = ref('答案已同步')
const submitting = ref(false)
const finished = ref(false)
const result = ref(null)
const resultVisible = ref(false)
const questionRefs = ref([])
const lastSavedAt = ref('')
const dirty = ref(false)

let timer = null
let autoSaveTimer = null
let endAt = 0

const answeredCount = computed(() => questions.value.filter((item) => hasAnswer(item.id)).length)
const countdownText = computed(() => formatSeconds(remaining.value))
const markedCount = computed(() => {
  markTick.value
  return questions.value.filter((item) => marked[item.id]).length
})

function setQuestionRef(el, index) {
  if (el) questionRefs.value[index] = el
}

function displayOptions(question) {
  if (Array.isArray(question.options) && question.options.length) return question.options
  if (question.type === 'JUDGE') {
    return [
      { key: 'A', text: '正确' },
      { key: 'B', text: '错误' }
    ]
  }
  return []
}

function hasAnswer(id) {
  const value = answers[id]
  if (Array.isArray(value)) return value.length > 0
  return value !== undefined && value !== null && String(value).trim() !== ''
}

function initAnswers(saved) {
  const source = saved || {}
  questions.value.forEach((question) => {
    const raw = source[question.id] !== undefined ? source[question.id] : source[String(question.id)]
    if (question.type === 'MULTI') {
      answers[question.id] = raw
        ? String(raw)
            .split(/[,，\s]+/)
            .filter(Boolean)
        : []
    } else {
      answers[question.id] = raw === undefined || raw === null ? '' : String(raw)
    }
  })
}

function buildAnswerList() {
  return questions.value.map((question) => {
    const value = answers[question.id]
    let content = ''
    if (Array.isArray(value)) {
      content = [...value].sort().join(',')
    } else if (value !== undefined && value !== null) {
      content = String(value)
    }
    return { questionId: question.id, content }
  })
}

function startTimer() {
  stopTimer()
  endAt = Date.now() + remaining.value * 1000
  timer = setInterval(() => {
    const next = Math.max(0, Math.round((endAt - Date.now()) / 1000))
    remaining.value = next
    if (next <= 0) {
      stopTimer()
      ElMessage.warning('考试时间已到，系统将自动交卷')
      handleSubmit(true)
    }
  }, 1000)
}

function stopTimer() {
  if (timer) {
    clearInterval(timer)
    timer = null
  }
}

function startAutoSave() {
  if (autoSaveTimer) clearInterval(autoSaveTimer)
  autoSaveTimer = setInterval(() => {
    if (!finished.value && recordId.value) saveAnswers()
  }, 30000)
}

async function loadExam() {
  loading.value = true
  loadError.value = ''
  try {
    let data
    if (route.query.recordId) {
      data = await fetchRecord(route.query.recordId)
    } else {
      data = await startExam(route.params.examId)
    }
    if (!data) {
      loadError.value = '未能获取试卷信息'
      return
    }
    recordId.value = data.recordId || route.query.recordId || null
    examTitle.value = data.title || data.paper?.title || '在线考试'
    paper.value = data.paper || null
    const list = Array.isArray(data.paper?.questions) ? [...data.paper.questions] : []
    list.sort((a, b) => Number(a.sort ?? 0) - Number(b.sort ?? 0))
    questions.value = list
    remaining.value = Number(data.remainingSeconds) || 0
    initAnswers(data.savedAnswers)
    if (!questions.value.length) {
      loadError.value = '试卷暂无题目，请联系监考教师'
      return
    }
    if (!recordId.value) {
      loadError.value = '答题记录创建失败，请返回重试'
      return
    }
    saveStatus.value = '答案已同步'
    startTimer()
    startAutoSave()
  } catch (e) {
    loadError.value = '试卷加载失败，请返回我的考试重试'
  } finally {
    loading.value = false
  }
}

async function saveAnswers(silent = true) {
  if (!recordId.value || finished.value || saving.value || submitting.value) return
  if (!dirty.value && silent) {
    // 即使没有修改也定期同步一次，保证服务端计时与答案一致
  }
  saving.value = true
  saveStatus.value = '保存中…'
  try {
    const data = await saveRecord(recordId.value, buildAnswerList(), true)
    const time = new Date()
    const pad = (v) => String(v).padStart(2, '0')
    lastSavedAt.value = `${pad(time.getHours())}:${pad(time.getMinutes())}:${pad(time.getSeconds())}`
    saveStatus.value = `已自动保存 ${lastSavedAt.value}`
    dirty.value = false
    if (data && data.remainingSeconds !== undefined) {
      const serverRemaining = Number(data.remainingSeconds)
      if (Number.isFinite(serverRemaining) && Math.abs(serverRemaining - remaining.value) > 10) {
        remaining.value = serverRemaining
        endAt = Date.now() + serverRemaining * 1000
      }
    }
  } catch (e) {
    if (!silent) ElMessage.warning('答案保存失败，请检查网络')
    saveStatus.value = '保存失败，将自动重试'
  } finally {
    saving.value = false
  }
}

function goTo(index) {
  if (index < 0 || index >= questions.value.length) return
  currentIndex.value = index
  nextTick(() => {
    const el = questionRefs.value[index]
    if (el && el.scrollIntoView) {
      el.scrollIntoView({ behavior: 'smooth', block: 'start' })
    }
    saveAnswers()
  })
}

function jumpTo(index) {
  goTo(index)
}

function toggleMark(id) {
  marked[id] = !marked[id]
  markTick.value += 1
}

async function handleVisibilityChange() {
  if (!document.hidden || !recordId.value || finished.value) return
  try {
    const data = await reportSwitch(recordId.value)
    const count = data?.switchCount ?? 0
    if (data?.warn) {
      const text = typeof data.warn === 'string' ? data.warn : `已被记录切屏 ${count} 次，请注意考试纪律`
      ElMessage.warning(text)
    } else {
      ElMessage.warning(`检测到离开考试页面（第 ${count} 次），该行为将被记录`)
    }
  } catch (e) {
    ElMessage.warning('检测到离开考试页面，请注意考试纪律')
  }
}

async function handleSubmit(auto) {
  if (finished.value || submitting.value) return
  const unanswered = questions.value.length - answeredCount.value
  if (!auto) {
    const message =
      unanswered > 0
        ? `还有 ${unanswered} 道题未作答，交卷后不可修改，确认交卷？`
        : '确认交卷？交卷后不可修改答案。'
    try {
      await ElMessageBox.confirm(message, '交卷确认', {
        type: 'warning',
        confirmButtonText: '确认交卷',
        cancelButtonText: '继续答题'
      })
    } catch (e) {
      return
    }
  }

  submitting.value = true
  try {
    await saveAnswers(false)
    const data = await submitRecord(recordId.value)
    finished.value = true
    stopTimer()
    if (autoSaveTimer) clearInterval(autoSaveTimer)
    result.value = data || {}
    resultVisible.value = true
    saveStatus.value = '已交卷'
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    submitting.value = false
  }
}

function goMyScores() {
  resultVisible.value = false
  router.replace('/my-scores')
}

function goMyExams() {
  resultVisible.value = false
  router.replace('/my-exams')
}

onMounted(() => {
  loadExam()
  document.addEventListener('visibilitychange', handleVisibilityChange)
})

onBeforeUnmount(() => {
  stopTimer()
  if (autoSaveTimer) clearInterval(autoSaveTimer)
  document.removeEventListener('visibilitychange', handleVisibilityChange)
})

onBeforeRouteLeave(async () => {
  if (finished.value || resultVisible.value || !recordId.value) return true
  try {
    await ElMessageBox.confirm('考试尚未交卷，离开页面将保留已保存的答案，确认离开？', '离开考试', {
      type: 'warning',
      confirmButtonText: '确认离开',
      cancelButtonText: '继续作答'
    })
    await saveAnswers(false)
    return true
  } catch (e) {
    return false
  }
})
</script>

<style scoped>
.take-page {
  min-height: 100vh;
  background: var(--page-bg);
  display: flex;
  flex-direction: column;
}

.take-topbar {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  height: 64px;
  padding: 0 24px;
  background: #fff;
  border-bottom: 1px solid #e6eaf1;
}

.take-topbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.take-logo {
  width: 32px;
  height: 32px;
  flex: none;
  border-radius: 7px;
  background: #1f6feb;
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.take-title-wrap {
  min-width: 0;
}

.take-title {
  font-size: 15px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.take-sub {
  margin-top: 4px;
  font-size: 11px;
  color: var(--text-muted);
}

.take-sub .sep {
  margin: 0 6px;
}

.take-topbar-right {
  display: flex;
  align-items: center;
  gap: 18px;
  flex: none;
}

.save-status {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--text-muted);
}

.save-status.saving {
  color: var(--brand);
}

.countdown {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 12px;
  border-radius: 6px;
  background: #f4f8ff;
  border: 1px solid #e0ebfc;
  color: var(--brand);
  font-size: 15px;
  font-weight: 600;
  font-variant-numeric: tabular-nums;
}

.countdown.warning {
  background: #fff7ed;
  border-color: #fbd9a5;
  color: #d97706;
}

.take-body {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 20px;
  width: 100%;
  max-width: 1360px;
  margin: 0 auto;
  padding: 20px;
  align-items: start;
  flex: 1;
}

.question-area {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.take-question {
  background: #fff;
  border: 1px solid var(--card-border);
  border-left: 3px solid transparent;
  border-radius: var(--radius);
  box-shadow: var(--shadow-card);
  padding: 20px 24px;
}

.take-question.is-current {
  border-left-color: var(--brand);
}

.question-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 12px;
}

.q-index {
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: #eaf2ff;
  color: var(--brand);
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.q-score {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-muted);
}

.mark-btn {
  font-size: 12px;
}

.q-stem {
  font-size: 14px;
  line-height: 1.85;
  color: var(--text-main);
  white-space: pre-wrap;
  word-break: break-word;
  margin-bottom: 14px;
}

.take-options {
  display: flex;
  flex-direction: column;
  gap: 10px;
  width: 100%;
}

.take-option {
  display: flex;
  align-items: flex-start;
  width: 100%;
  height: auto;
  margin: 0;
  padding: 10px 12px;
  border: 1px solid #e6eaf1;
  border-radius: 6px;
  background: #fbfcfe;
  white-space: normal;
}

.take-option:hover {
  border-color: #bcd4f9;
  background: #f6faff;
}

.take-option :deep(.el-radio__label),
.take-option :deep(.el-checkbox__label) {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  white-space: normal;
  line-height: 1.7;
  padding-left: 8px;
  flex: 1;
}

.take-option :deep(.el-radio__input),
.take-option :deep(.el-checkbox__input) {
  margin-top: 2px;
}

.option-badge {
  flex: none;
  width: 22px;
  height: 22px;
  line-height: 22px;
  text-align: center;
  border: 1px solid #d7deea;
  border-radius: 50%;
  font-size: 11px;
  color: var(--text-regular);
  background: #f8fafc;
}

.option-text {
  flex: 1;
  word-break: break-word;
}

.side-area {
  position: sticky;
  top: 84px;
  display: flex;
  flex-direction: column;
  gap: 16px;
  max-height: calc(100vh - 100px);
  overflow-y: auto;
}

.answer-card-body {
  padding: 16px;
}

.answer-grid {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 8px;
}

.answer-cell {
  height: 36px;
  border: 1px solid #dde3ec;
  border-radius: 6px;
  background: #fff;
  color: var(--text-regular);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
  cursor: pointer;
  transition: all 0.15s ease;
}

.answer-cell:hover {
  border-color: var(--brand);
  color: var(--brand);
}

.answer-cell.is-answered {
  background: #eaf2ff;
  border-color: #bcd4f9;
  color: var(--brand);
  font-weight: 600;
}

.answer-cell.is-marked {
  border-color: #f5c26b;
  box-shadow: inset 0 -3px 0 #f5c26b;
}

.answer-cell.is-current {
  outline: 2px solid #1f6feb;
  outline-offset: 1px;
}

.legend {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 14px;
  margin-top: 16px;
  font-size: 11px;
  color: var(--text-muted);
}

.legend .dot {
  display: inline-block;
  width: 10px;
  height: 10px;
  border: 1px solid #dde3ec;
  border-radius: 3px;
  background: #fff;
  margin-right: 5px;
  vertical-align: -1px;
}

.legend .dot.answered {
  background: #eaf2ff;
  border-color: #bcd4f9;
}

.legend .dot.marked {
  border-color: #f5c26b;
  box-shadow: inset 0 -2px 0 #f5c26b;
}

.answer-summary {
  display: flex;
  gap: 18px;
  margin: 14px 0;
  padding: 10px 12px;
  background: #f8fafd;
  border-radius: 6px;
  font-size: 12px;
  color: var(--text-muted);
}

.answer-summary b {
  margin-left: 6px;
  color: var(--text-main);
}

.side-submit {
  width: 100%;
}

.side-tip {
  margin-top: 8px;
  font-size: 11px;
  color: var(--text-muted);
  line-height: 1.6;
  text-align: center;
}

.notice-body p {
  margin: 0 0 8px;
  font-size: 12px;
  line-height: 1.75;
  color: var(--text-muted);
}

.notice-body p:last-child {
  margin-bottom: 0;
}

.take-footer {
  position: sticky;
  bottom: 0;
  z-index: 10;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 12px 24px;
  background: #fff;
  border-top: 1px solid #e6eaf1;
}

.footer-right {
  display: flex;
  align-items: center;
  gap: 10px;
}

.take-loading {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 14px;
  min-height: 60vh;
  color: var(--text-muted);
  font-size: 13px;
}

.loading-icon {
  font-size: 26px;
  color: var(--brand);
}

.result-body {
  text-align: center;
  padding: 6px 0 4px;
}

.result-score {
  display: flex;
  align-items: baseline;
  justify-content: center;
  gap: 4px;
  margin-bottom: 18px;
}

.result-value {
  font-size: 44px;
  font-weight: 600;
  color: var(--brand);
  line-height: 1;
  font-variant-numeric: tabular-nums;
}

.result-unit {
  font-size: 14px;
  color: var(--text-muted);
}

.result-meta {
  display: flex;
  justify-content: center;
  gap: 26px;
  padding: 14px 0;
  border-top: 1px solid #eef1f6;
  border-bottom: 1px solid #eef1f6;
  margin-bottom: 14px;
}

.result-meta div {
  display: flex;
  flex-direction: column;
  gap: 5px;
  font-size: 12px;
  color: var(--text-muted);
}

.result-meta b {
  font-size: 15px;
  color: var(--text-main);
  font-weight: 600;
}

.result-tip {
  font-size: 12px;
  color: var(--text-muted);
  line-height: 1.7;
}

@media (max-width: 1100px) {
  .take-body {
    grid-template-columns: 1fr;
  }
  .side-area {
    position: static;
    max-height: none;
    order: -1;
  }
}
</style>
