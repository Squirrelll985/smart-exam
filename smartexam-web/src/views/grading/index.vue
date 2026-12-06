<template>
  <div class="page grading-page">
    <PageHeader title="阅卷中心" desc="逐题批阅主观题，可参考 AI 评分建议，完成后汇总本份成绩">
      <template #actions>
        <el-select
          v-model="examId"
          placeholder="请选择考试"
          filterable
          style="width: 280px"
          :loading="examLoading"
          @change="handleExamChange"
        >
          <el-option
            v-for="item in exams"
            :key="item.id"
            :label="`${item.title}（${item.className || '未分班'}）`"
            :value="item.id"
          />
        </el-select>
        <el-button :disabled="!examId" :loading="autoGrading" @click="handleAutoGrade">
          <el-icon><MagicStick /></el-icon>AI 批量评分
        </el-button>
      </template>
    </PageHeader>

    <div v-if="!examId" class="card-block">
      <div class="card-body">
        <el-empty description="请先选择需要阅卷的考试" :image-size="100" />
      </div>
    </div>

    <template v-else>
      <div class="stat-grid grading-stats">
        <div class="stat-card is-gray">
          <div class="stat-label">参考人数</div>
          <div class="stat-value">{{ participants }}<span class="stat-unit">人</span></div>
        </div>
        <div class="stat-card is-cyan">
          <div class="stat-label">已交卷</div>
          <div class="stat-value">{{ submitted }}<span class="stat-unit">份</span></div>
        </div>
        <div class="stat-card is-orange">
          <div class="stat-label">待阅份数</div>
          <div class="stat-value">{{ pendingTotal }}<span class="stat-unit">份</span></div>
        </div>
        <div class="stat-card">
          <div class="stat-label">已阅份数</div>
          <div class="stat-value">{{ gradedCount }}<span class="stat-unit">份</span></div>
        </div>
      </div>

      <div class="grading-layout">
        <div class="card-block pending-panel">
          <div class="card-head">
            <span class="card-title">待阅列表</span>
            <span class="card-sub">{{ pendingTotal }} 份</span>
          </div>
          <div v-loading="pendingLoading" class="pending-list">
            <button
              v-for="item in pendingList"
              :key="item.recordId"
              type="button"
              class="pending-item"
              :class="{ active: item.recordId === currentRecordId }"
              @click="selectRecord(item.recordId)"
            >
              <div class="pending-name">
                <span>{{ item.studentName || '未知学生' }}</span>
                <span class="muted small">{{ item.studentNo }}</span>
              </div>
              <div class="pending-meta">
                <span>交卷：{{ formatDateTime(item.submitTime) }}</span>
                <span>客观分：<b class="num">{{ formatScore(item.objectiveScore) }}</b></span>
              </div>
              <div class="pending-foot">
                <el-tag size="small" type="warning" effect="plain">待阅 {{ item.pendingCount ?? 0 }} 题</el-tag>
                <span class="muted small">总分 {{ formatScore(item.totalScore) }}</span>
              </div>
            </button>
            <el-empty v-if="!pendingList.length && !pendingLoading" description="暂无待阅答卷" :image-size="80" />
          </div>
          <div v-if="pendingTotal > pendingSize" class="pending-pager">
            <el-pagination
              v-model:current-page="pendingPage"
              :page-size="pendingSize"
              :total="pendingTotal"
              layout="prev, pager, next"
              small
              background
              @current-change="loadPending"
            />
          </div>
        </div>

        <div class="card-block grading-panel">
          <div v-loading="recordLoading" class="grading-body">
            <template v-if="record">
              <div class="grading-head">
                <div>
                  <div class="student-name">{{ record.student?.realName || record.record?.studentName || '学生' }}</div>
                  <div class="muted small">
                    学号：{{ record.student?.username || record.record?.studentNo || '-' }}
                    <span class="sep">·</span>
                    交卷时间：{{ formatDateTime(record.record?.submitTime) }}
                  </div>
                </div>
                <div class="grading-head-right">
                  <el-tag type="info" effect="plain">客观分 {{ formatScore(record.record?.objectiveScore) }}</el-tag>
                  <el-tag type="warning" effect="plain">待阅 {{ subjectiveAnswers.length }} 题</el-tag>
                </div>
              </div>

              <div class="answer-list">
                <div
                  v-for="(answer, index) in record.answers || []"
                  :key="answer.answerId || index"
                  class="answer-card"
                  :class="{ 'is-low-confidence': isLowConfidence(answer) }"
                >
                  <div class="answer-head">
                    <span class="q-index">{{ index + 1 }}</span>
                    <el-tag size="small" effect="plain" :type="questionTypeTag(answer.type)">
                      {{ answer.typeName || questionTypeLabel(answer.type) }}
                    </el-tag>
                    <span class="muted small">满分 {{ answer.fullScore ?? 0 }} 分</span>
                    <div class="answer-head-right">
                      <el-tag v-if="!isSubjective(answer)" size="small" type="success" effect="plain">客观题自动判分</el-tag>
                      <el-tag v-else-if="answer.graded" size="small" type="success" effect="plain">已评分</el-tag>
                      <el-tag v-else size="small" type="warning" effect="plain">待评分</el-tag>
                    </div>
                  </div>

                  <div class="q-stem">{{ answer.stem }}</div>

                  <div v-if="answer.options && answer.options.length" class="q-options">
                    <div v-for="option in answer.options" :key="option.key" class="q-option">
                      <span class="option-badge">{{ option.key }}</span>
                      <span>{{ option.text }}</span>
                    </div>
                  </div>

                  <div class="answer-columns">
                    <div>
                      <div class="answer-label">学生作答</div>
                      <div class="answer-block is-mine">{{ answer.content || '未作答' }}</div>
                    </div>
                    <div>
                      <div class="answer-label">标准答案</div>
                      <div class="answer-block">{{ answer.standardAnswer || '-' }}</div>
                    </div>
                  </div>

                  <div v-if="answer.analysis" class="q-block">
                    <div class="answer-label">解析</div>
                    <div class="answer-block">{{ answer.analysis }}</div>
                  </div>

                  <div v-if="isSubjective(answer)" class="grade-area">
                    <div class="grade-row">
                      <div class="grade-field">
                        <span class="grade-label">得分</span>
                        <el-input-number
                          v-model="scores[answer.answerId]"
                          :min="0"
                          :max="Number(answer.fullScore) || 0"
                          :step="0.5"
                          controls-position="right"
                          style="width: 130px"
                        />
                        <span class="muted small">/ {{ answer.fullScore ?? 0 }} 分</span>
                      </div>
                      <div class="grade-field grade-comment">
                        <span class="grade-label">评语</span>
                        <el-input
                          v-model="comments[answer.answerId]"
                          placeholder="选填，可填写得分依据或改进建议"
                          maxlength="200"
                          clearable
                        />
                      </div>
                      <el-button :loading="aiLoadingId === answer.answerId" @click="handleAiSuggest(answer)">
                        <el-icon><MagicStick /></el-icon>AI 建议
                      </el-button>
                    </div>
                    <div v-if="confidence[answer.answerId] !== undefined" class="ai-confidence">
                      <span class="muted small">AI 置信度</span>
                      <el-tag
                        size="small"
                        effect="plain"
                        :type="confidenceNumber(answer.answerId) < 0.7 ? 'warning' : 'success'"
                      >
                        {{ Math.round(confidenceNumber(answer.answerId) * 100) }}%
                      </el-tag>
                      <span v-if="confidenceNumber(answer.answerId) < 0.7" class="low-tip">
                        置信度偏低，建议重点复核
                      </span>
                      <span v-if="fallbackMap[answer.answerId]" class="muted small">（本地规则引擎评分）</span>
                      <span v-if="reasonMap[answer.answerId]" class="ai-reason">{{ reasonMap[answer.answerId] }}</span>
                    </div>
                  </div>
                  <div v-else class="objective-score">
                    本题得分：<b class="num">{{ formatScore(answer.score) }}</b> / {{ answer.fullScore ?? 0 }} 分
                  </div>
                </div>
              </div>

              <div class="grading-footer">
                <span class="muted small">保存后本份答卷将标记为「已阅卷」，学生可查看成绩报告</span>
                <el-button type="primary" :loading="finishing" @click="finishRecord">
                  提交并完成本份
                </el-button>
              </div>
            </template>
            <el-empty v-else-if="!recordLoading" description="请从左侧待阅列表选择一份答卷" :image-size="100" />
          </div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { MagicStick } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import { fetchExams } from '@/api/exam'
import {
  fetchPendingRecords,
  fetchGradingRecord,
  gradeAnswer,
  aiSuggestScore,
  finishGradingRecord,
  autoGradeExam
} from '@/api/grading'
import {
  formatDateTime,
  formatScore,
  questionTypeLabel,
  questionTypeTag
} from '@/utils/format'

const exams = ref([])
const examId = ref(null)
const examLoading = ref(false)
const autoGrading = ref(false)

const pendingList = ref([])
const pendingTotal = ref(0)
const pendingPage = ref(1)
const pendingSize = ref(10)
const pendingLoading = ref(false)

const currentRecordId = ref(null)
const record = ref(null)
const recordLoading = ref(false)
const finishing = ref(false)
const aiLoadingId = ref(null)

const scores = reactive({})
const comments = reactive({})
const confidence = reactive({})
const reasonMap = reactive({})
const fallbackMap = reactive({})

const currentExam = computed(() => exams.value.find((item) => item.id === examId.value) || null)
const participants = computed(() => Number(currentExam.value?.participants) || 0)
const submitted = computed(() => Number(currentExam.value?.submitted) || 0)
const gradedCount = computed(() => Math.max(submitted.value - pendingTotal.value, 0))

const subjectiveAnswers = computed(() => {
  return (record.value?.answers || []).filter((answer) => isSubjective(answer))
})

function isSubjective(answer) {
  return answer.type === 'BLANK' || answer.type === 'SHORT'
}

function confidenceNumber(answerId) {
  const raw = Number(confidence[answerId])
  if (Number.isNaN(raw)) return 0
  return raw > 1 ? raw / 100 : raw
}

function isLowConfidence(answer) {
  return confidence[answer.answerId] !== undefined && confidenceNumber(answer.answerId) < 0.7
}

async function loadExams() {
  examLoading.value = true
  try {
    const data = await fetchExams({ page: 1, size: 100 })
    exams.value = Array.isArray(data?.records) ? data.records : []
    if (!examId.value && exams.value.length) {
      const preferred = exams.value.find((item) => Number(item.submitted) > 0) || exams.value[0]
      examId.value = preferred.id
      loadPending()
    }
  } catch (e) {
    exams.value = []
  } finally {
    examLoading.value = false
  }
}

function handleExamChange() {
  pendingPage.value = 1
  currentRecordId.value = null
  record.value = null
  loadPending()
}

async function loadPending() {
  if (!examId.value) return
  pendingLoading.value = true
  try {
    const data = await fetchPendingRecords({
      examId: examId.value,
      page: pendingPage.value,
      size: pendingSize.value
    })
    pendingList.value = Array.isArray(data?.records) ? data.records : []
    pendingTotal.value = Number(data?.total) || 0
    if (!pendingList.value.length && pendingPage.value > 1) {
      pendingPage.value -= 1
      loadPending()
      return
    }
    if (pendingList.value.length && !currentRecordId.value) {
      selectRecord(pendingList.value[0].recordId)
    }
  } catch (e) {
    pendingList.value = []
    pendingTotal.value = 0
  } finally {
    pendingLoading.value = false
  }
}

function resetGradeState() {
  Object.keys(scores).forEach((key) => delete scores[key])
  Object.keys(comments).forEach((key) => delete comments[key])
  Object.keys(confidence).forEach((key) => delete confidence[key])
  Object.keys(reasonMap).forEach((key) => delete reasonMap[key])
  Object.keys(fallbackMap).forEach((key) => delete fallbackMap[key])
}

async function selectRecord(recordId) {
  if (currentRecordId.value === recordId) return
  currentRecordId.value = recordId
  recordLoading.value = true
  record.value = null
  resetGradeState()
  try {
    const data = await fetchGradingRecord(recordId)
    record.value = data || null
    ;(data?.answers || []).forEach((answer) => {
      if (isSubjective(answer)) {
        scores[answer.answerId] = Number(answer.score) || 0
        comments[answer.answerId] = answer.comment || ''
        if (answer.aiConfidence !== undefined && answer.aiConfidence !== null) {
          confidence[answer.answerId] = answer.aiConfidence
        }
      }
    })
  } catch (e) {
    record.value = null
  } finally {
    recordLoading.value = false
  }
}

async function handleAiSuggest(answer) {
  if (!answer.answerId) return
  aiLoadingId.value = answer.answerId
  try {
    const data = await aiSuggestScore(answer.answerId)
    const suggested = Number(data?.score)
    if (Number.isFinite(suggested)) {
      scores[answer.answerId] = Math.min(
        Math.max(suggested, 0),
        Number(answer.fullScore ?? suggested)
      )
    }
    confidence[answer.answerId] = data?.confidence ?? 0
    reasonMap[answer.answerId] = data?.reason || ''
    fallbackMap[answer.answerId] = Boolean(data?.fallback)
    ElMessage.success(
      `AI 建议得分 ${formatScore(data?.score)} 分，置信度 ${Math.round(confidenceNumber(answer.answerId) * 100)}%`
    )
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    aiLoadingId.value = null
  }
}

async function finishRecord() {
  if (!record.value) return
  const subjective = subjectiveAnswers.value
  const unscored = subjective.filter((answer) => {
    const value = Number(scores[answer.answerId])
    return !Number.isFinite(value) || value <= 0
  })
  if (unscored.length) {
    try {
      await ElMessageBox.confirm(
        `还有 ${unscored.length} 道主观题得分为 0，确认按当前分数完成阅卷？`,
        '完成阅卷',
        { type: 'warning', confirmButtonText: '继续提交', cancelButtonText: '返回检查' }
      )
    } catch (e) {
      return
    }
  }

  finishing.value = true
  try {
    for (const answer of subjective) {
      if (!answer.answerId) continue
      await gradeAnswer(answer.answerId, {
        score: Number(scores[answer.answerId]) || 0,
        comment: comments[answer.answerId] || ''
      })
    }
    const data = await finishGradingRecord(currentRecordId.value)
    ElMessage.success(`本份阅卷完成，总分 ${formatScore(data?.totalScore)} 分`)
    record.value = null
    currentRecordId.value = null
    resetGradeState()
    loadPending()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    finishing.value = false
  }
}

function handleAutoGrade() {
  if (!examId.value) return
  ElMessageBox.confirm(
    '系统将调用模型对全部主观题进行评分并汇总，结果仍需教师确认，是否继续？',
    'AI 批量评分',
    { type: 'info', confirmButtonText: '开始评分', cancelButtonText: '取消' }
  )
    .then(async () => {
      autoGrading.value = true
      try {
        const data = await autoGradeExam(examId.value)
        ElMessage.success(`已完成 ${data?.answers ?? 0} 道主观题评分，涉及 ${data?.records ?? 0} 份答卷`)
        loadPending()
        if (currentRecordId.value) selectRecord(currentRecordId.value)
      } finally {
        autoGrading.value = false
      }
    })
    .catch(() => {})
}

onMounted(loadExams)
</script>

<style scoped>
.grading-stats {
  grid-template-columns: repeat(4, 1fr);
}

.grading-layout {
  display: grid;
  grid-template-columns: 330px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.pending-panel {
  display: flex;
  flex-direction: column;
  max-height: calc(100vh - 280px);
}

.pending-list {
  flex: 1;
  overflow-y: auto;
  min-height: 200px;
}

.pending-item {
  display: block;
  width: 100%;
  padding: 12px 16px;
  border: none;
  border-bottom: 1px solid #f2f4f8;
  border-left: 3px solid transparent;
  background: transparent;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
}

.pending-item:hover {
  background: #f8fafd;
}

.pending-item.active {
  background: #f4f8ff;
  border-left-color: var(--brand);
}

.pending-name {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--text-main);
  margin-bottom: 6px;
}

.pending-meta {
  display: flex;
  flex-direction: column;
  gap: 3px;
  font-size: 11px;
  color: var(--text-muted);
}

.pending-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-top: 8px;
}

.pending-pager {
  display: flex;
  justify-content: center;
  padding: 10px;
  border-top: 1px solid #eef1f6;
}

.grading-panel {
  min-height: 420px;
}

.grading-body {
  padding: 0;
}

.grading-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 20px;
  border-bottom: 1px solid #eef1f6;
}

.student-name {
  font-size: 15px;
  font-weight: 600;
  margin-bottom: 6px;
}

.grading-head .sep {
  margin: 0 6px;
}

.grading-head-right {
  display: flex;
  gap: 8px;
}

.answer-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px 20px;
}

.answer-card {
  border: 1px solid #eef1f6;
  border-radius: 6px;
  padding: 14px 16px;
}

.answer-card.is-low-confidence {
  border-color: #f6d9a8;
  background: #fffdf8;
}

.answer-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.answer-head-right {
  margin-left: auto;
}

.q-stem {
  font-size: 13px;
  line-height: 1.75;
  color: var(--text-main);
  white-space: pre-wrap;
  margin-bottom: 10px;
}

.q-options {
  display: flex;
  flex-direction: column;
  gap: 6px;
  margin-bottom: 12px;
}

.q-option {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: 12px;
  color: var(--text-regular);
  line-height: 1.7;
}

.q-option .option-badge {
  width: 20px;
  height: 20px;
  line-height: 20px;
  font-size: 11px;
}

.answer-columns {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 12px;
  margin-bottom: 10px;
}

.q-block {
  margin-bottom: 10px;
}

.grade-area {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed #e6eaf1;
}

.grade-row {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
}

.grade-field {
  display: flex;
  align-items: center;
  gap: 8px;
}

.grade-label {
  font-size: 12px;
  color: var(--text-muted);
  flex: none;
}

.grade-comment {
  flex: 1;
  min-width: 240px;
}

.ai-confidence {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-top: 10px;
  padding: 8px 10px;
  background: #f8fafd;
  border-radius: 5px;
}

.low-tip {
  color: #b26a00;
  font-size: 12px;
}

.ai-reason {
  width: 100%;
  font-size: 12px;
  color: var(--text-regular);
  line-height: 1.7;
}

.objective-score {
  margin-top: 8px;
  font-size: 12px;
  color: var(--text-regular);
}

.grading-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 14px 20px;
  border-top: 1px solid #eef1f6;
  background: #fafcff;
}

@media (max-width: 1200px) {
  .grading-layout {
    grid-template-columns: 1fr;
  }
  .pending-panel {
    max-height: 360px;
  }
  .answer-columns {
    grid-template-columns: 1fr;
  }
}
</style>
