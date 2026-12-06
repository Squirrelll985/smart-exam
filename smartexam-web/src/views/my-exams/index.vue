<template>
  <div class="page my-exams-page">
    <PageHeader title="我的考试" desc="查看可参加的考试与历史作答记录，进入考试后开始计时">
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="loadExams">刷新</el-button>
      </template>
    </PageHeader>

    <div class="stat-grid four">
      <div class="stat-card">
        <div class="stat-label">考试总场次</div>
        <div class="stat-value">{{ stats.total }}<span class="stat-unit">场</span></div>
      </div>
      <div class="stat-card is-orange">
        <div class="stat-label">待参加</div>
        <div class="stat-value">{{ stats.available }}<span class="stat-unit">场</span></div>
      </div>
      <div class="stat-card is-cyan">
        <div class="stat-label">进行中</div>
        <div class="stat-value">{{ stats.ongoing }}<span class="stat-unit">场</span></div>
      </div>
      <div class="stat-card is-gray">
        <div class="stat-label">已完成</div>
        <div class="stat-value">{{ stats.finished }}<span class="stat-unit">场</span></div>
      </div>
    </div>

    <div v-loading="loading" class="exam-grid-wrap">
      <div v-if="exams.length" class="exam-grid">
        <div v-for="item in exams" :key="item.id" class="exam-card" :class="{ 'is-active': stateOf(item) === 'ongoing' }">
          <div class="exam-card-head">
            <div class="exam-card-title" :title="item.title">{{ item.title }}</div>
            <el-tag size="small" effect="plain" :type="examStatusTag(item.status, item.statusName)">
              {{ item.statusName || '-' }}
            </el-tag>
          </div>

          <div class="exam-card-meta">
            <div class="meta-row">
              <el-icon><School /></el-icon>
              <span>{{ item.className || '未分班' }}</span>
            </div>
            <div class="meta-row">
              <el-icon><Clock /></el-icon>
              <span>{{ formatDateTime(item.startTime) }} 至 {{ formatDateTime(item.endTime) }}</span>
            </div>
            <div class="meta-row">
              <el-icon><Timer /></el-icon>
              <span>考试时长 {{ item.duration ?? '-' }} 分钟</span>
            </div>
          </div>

          <div class="exam-card-foot">
            <div class="score-area">
              <template v-if="hasScore(item)">
                <span class="score-label">得分</span>
                <span class="score-value num">{{ formatScore(item.score) }}</span>
                <span class="score-full num">/ {{ item.fullScore ?? '-' }}</span>
              </template>
              <span v-else class="muted small">
                {{ pendingHint(item) }}
              </span>
            </div>
            <div class="action-area">
              <el-button
                v-if="stateOf(item) === 'ongoing' || stateOf(item) === 'available'"
                type="primary"
                size="small"
                :loading="startingId === item.id"
                @click="enterExam(item)"
              >
                {{ stateOf(item) === 'ongoing' ? '继续作答' : '进入考试' }}
              </el-button>
              <el-button
                v-else-if="stateOf(item) === 'graded' || stateOf(item) === 'submitted' || hasScore(item)"
                size="small"
                @click="$router.push('/my-scores')"
              >
                查看成绩
              </el-button>
              <el-button v-else size="small" disabled>未开放</el-button>
            </div>
          </div>
        </div>
      </div>

      <div v-else-if="!loading" class="card-block">
        <div class="card-body">
          <el-empty description="暂无考试安排，请关注教师发布的通知" :image-size="100" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import { fetchStudentExams, startExam } from '@/api/exam'
import { examStatusTag, formatDateTime, formatScore } from '@/utils/format'

const router = useRouter()
const exams = ref([])
const loading = ref(false)
const startingId = ref(null)

const stats = computed(() => {
  const list = exams.value
  return {
    total: list.length,
    available: list.filter((item) => stateOf(item) === 'available').length,
    ongoing: list.filter((item) => stateOf(item) === 'ongoing').length,
    finished: list.filter((item) => ['graded', 'submitted'].includes(stateOf(item))).length
  }
})

function stateOf(item) {
  const recordStatus = item.recordStatus
  if (recordStatus === 'IN_PROGRESS') return 'ongoing'
  if (recordStatus === 'GRADED' || recordStatus === 'FINISHED') return 'graded'
  if (recordStatus === 'SUBMITTED' || recordStatus === 'PENDING') return 'submitted'
  if (item.canStart) return 'available'
  return 'closed'
}

function hasScore(item) {
  return item.score !== null && item.score !== undefined && item.score !== ''
}

function pendingHint(item) {
  const state = stateOf(item)
  if (state === 'ongoing') return '考试进行中，请尽快完成作答'
  if (state === 'submitted') return '已交卷，待教师阅卷'
  if (state === 'closed') return '考试已结束，本次未参加'
  return '尚未参加本次考试'
}

async function loadExams() {
  loading.value = true
  try {
    const data = await fetchStudentExams()
    exams.value = Array.isArray(data) ? data : []
  } catch (e) {
    exams.value = []
  } finally {
    loading.value = false
  }
}

async function enterExam(item) {
  const state = stateOf(item)
  const tip =
    state === 'ongoing'
      ? '上次作答的答案已自动保存，进入后将继续计时。确认进入？'
      : `考试时长 ${item.duration ?? '-'} 分钟，进入后开始计时，倒计时结束将自动交卷。确认进入考试？`
  try {
    await ElMessageBox.confirm(tip, item.title || '进入考试', {
      type: 'info',
      confirmButtonText: '进入考试',
      cancelButtonText: '取消'
    })
  } catch (e) {
    return
  }

  startingId.value = item.id
  try {
    const data = await startExam(item.id)
    const recordId = data?.recordId || item.recordId
    if (!recordId) {
      ElMessage.error('未能创建答题记录，请稍后重试')
      return
    }
    router.push({ path: `/exam/${item.id}`, query: { recordId: String(recordId) } })
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    startingId.value = null
  }
}

onMounted(loadExams)
</script>

<style scoped>
.stat-grid.four {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.exam-grid-wrap {
  min-height: 200px;
}

.exam-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(340px, 1fr));
  gap: 16px;
}

.exam-card {
  display: flex;
  flex-direction: column;
  background: #fff;
  border: 1px solid var(--card-border);
  border-radius: var(--radius);
  box-shadow: var(--shadow-card);
  padding: 18px;
  transition: box-shadow 0.2s ease, border-color 0.2s ease;
}

.exam-card:hover {
  border-color: #c9dcf9;
  box-shadow: 0 4px 14px rgba(16, 24, 40, 0.07);
}

.exam-card.is-active {
  border-color: #bcd4f9;
}

.exam-card-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}

.exam-card-title {
  font-size: 15px;
  font-weight: 600;
  color: var(--text-main);
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.exam-card-meta {
  display: flex;
  flex-direction: column;
  gap: 8px;
  padding-bottom: 14px;
  border-bottom: 1px solid #f2f4f8;
}

.meta-row {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12px;
  color: var(--text-muted);
}

.meta-row .el-icon {
  color: #a3acba;
  font-size: 14px;
}

.exam-card-foot {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding-top: 14px;
  margin-top: auto;
}

.score-area {
  display: flex;
  align-items: baseline;
  gap: 5px;
}

.score-label {
  font-size: 12px;
  color: var(--text-muted);
}

.score-value {
  font-size: 22px;
  font-weight: 600;
  color: var(--brand);
  line-height: 1;
}

.score-full {
  font-size: 12px;
  color: var(--text-muted);
}

@media (max-width: 1100px) {
  .stat-grid.four {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}
</style>
