<template>
  <div class="page dashboard" v-loading="loading">
    <div class="welcome">
      <div>
        <h2>{{ greeting }}，{{ userStore.realName || '同学' }}</h2>
        <p>
          {{ todayText }}
          <span class="welcome-divider">·</span>
          {{ roleTip }}
        </p>
      </div>
      <div class="welcome-actions">
        <el-button v-if="!userStore.isStudent" @click="$router.push('/questions')">
          <el-icon><Plus /></el-icon>新增题目
        </el-button>
        <el-button v-if="!userStore.isStudent" type="primary" @click="$router.push('/papers')">
          <el-icon><Files /></el-icon>组卷
        </el-button>
        <el-button v-if="userStore.isStudent" type="primary" @click="$router.push('/my-exams')">
          进入我的考试
        </el-button>
      </div>
    </div>

    <el-alert
      v-if="loadError"
      class="alert-inline"
      type="error"
      :closable="false"
      title="工作台数据加载失败"
      :description="loadError"
      show-icon
    >
      <template #default>
        <div class="flex-between">
          <span>{{ loadError }}</span>
          <el-button size="small" @click="loadData">重新加载</el-button>
        </div>
      </template>
    </el-alert>

    <div v-if="cards.length" class="stat-grid">
      <div
        v-for="(card, index) in cards"
        :key="card.key || index"
        class="stat-card"
        :class="statClass(index)"
      >
        <div class="stat-label">{{ card.label || '统计项' }}</div>
        <div class="stat-value">
          {{ formatCardValue(card.value) }}<span v-if="card.unit" class="stat-unit">{{ card.unit }}</span>
        </div>
      </div>
    </div>
    <div v-else-if="!loading" class="card-block">
      <div class="card-body">
        <el-empty description="暂无统计数据" :image-size="90" />
      </div>
    </div>

    <div class="dashboard-grid">
      <div class="dashboard-main">
        <div class="card-block">
          <div class="card-head">
            <div>
              <span class="card-title">成绩趋势</span>
              <span class="card-sub">最近考试的班级平均分</span>
            </div>
            <el-button link type="primary" @click="$router.push('/analysis')">成绩分析</el-button>
          </div>
          <div class="card-body">
            <BaseChart v-if="trend.length" :option="trendOption" height="280px" />
            <el-empty v-else description="暂无趋势数据" :image-size="90" />
          </div>
        </div>

        <div class="card-block">
          <div class="card-head">
            <div>
              <span class="card-title">最近考试</span>
              <span class="card-sub">按创建时间排序</span>
            </div>
            <el-button v-if="!userStore.isStudent" link type="primary" @click="$router.push('/exams')">查看全部</el-button>
            <el-button v-else link type="primary" @click="$router.push('/my-exams')">查看全部</el-button>
          </div>
          <el-table :data="recentExams" :show-header="true" empty-text="暂无考试数据">
            <el-table-column prop="title" label="考试名称" min-width="220" show-overflow-tooltip />
            <el-table-column prop="className" label="班级" width="150" show-overflow-tooltip />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag size="small" :type="examStatusTag(row.status, row.statusName)" effect="plain">
                  {{ row.statusName || row.status || '-' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="平均分" width="90" align="right">
              <template #default="{ row }">
                <span class="num">{{ formatScore(row.avgScore) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="参考/已交" width="110" align="right">
              <template #default="{ row }">
                <span class="num">{{ row.participants ?? 0 }} / {{ row.submitted ?? 0 }}</span>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无考试数据" :image-size="80" />
            </template>
          </el-table>
        </div>
      </div>

      <div class="dashboard-side">
        <div class="card-block">
          <div class="card-head">
            <span class="card-title">待办事项</span>
            <span class="card-sub">{{ todos.length }} 项</span>
          </div>
          <div class="todo-list">
            <button
              v-for="(todo, index) in todos"
              :key="index"
              type="button"
              class="todo-item"
              @click="goTodo(todo)"
            >
              <span class="todo-dot" :class="`dot-${index % 4}`"></span>
              <span class="todo-text">{{ todo.text }}</span>
              <el-icon class="todo-arrow"><ArrowRight /></el-icon>
            </button>
            <el-empty v-if="!todos.length" description="暂无待办事项" :image-size="80" />
          </div>
        </div>

        <div class="card-block">
          <div class="card-head">
            <span class="card-title">快捷入口</span>
          </div>
          <div class="quick-grid">
            <button v-for="link in quickLinks" :key="link.path" type="button" class="quick-item" @click="$router.push(link.path)">
              <el-icon class="quick-icon"><component :is="link.icon" /></el-icon>
              <span>{{ link.label }}</span>
            </button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { fetchDashboardStats } from '@/api/common'
import { examStatusTag, formatScore, CHART_COLORS } from '@/utils/format'
import BaseChart from '@/components/BaseChart.vue'

const router = useRouter()
const userStore = useUserStore()

const loading = ref(false)
const loadError = ref('')
const cards = ref([])
const recentExams = ref([])
const trend = ref([])
const todos = ref([])

const todayText = computed(() => {
  const now = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  return `${now.getFullYear()} 年 ${now.getMonth() + 1} 月 ${now.getDate()} 日 星期${week}`
})

const greeting = computed(() => {
  const hour = new Date().getHours()
  if (hour < 6) return '凌晨好'
  if (hour < 12) return '上午好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
})

const roleTip = computed(() => {
  if (userStore.isAdmin) return '今日可关注题库建设、考试发布与异常记录'
  if (userStore.isTeacher) return '今日可关注待阅试卷与成绩分析'
  if (userStore.isStudent) return '请留意考试时间，提前进入考场'
  return '欢迎使用智考云'
})

const quickLinks = computed(() => {
  if (userStore.isStudent) {
    return [
      { label: '我的考试', path: '/my-exams', icon: 'Notebook' },
      { label: '我的成绩', path: '/my-scores', icon: 'Trophy' },
      { label: '智能助手', path: '/ai-assistant', icon: 'ChatDotRound' },
      { label: '账号设置', path: '/dashboard', icon: 'Setting' }
    ]
  }
  return [
    { label: '题库管理', path: '/questions', icon: 'Document' },
    { label: '试卷管理', path: '/papers', icon: 'Files' },
    { label: '阅卷中心', path: '/grading', icon: 'EditPen' },
    { label: '智能助手', path: '/ai-assistant', icon: 'ChatDotRound' }
  ]
})

const trendOption = computed(() => ({
  color: CHART_COLORS,
  grid: { left: 44, right: 20, top: 26, bottom: 26, containLabel: true },
  tooltip: {
    trigger: 'axis',
    axisPointer: { type: 'line', lineStyle: { color: '#c9d4e5' } },
    backgroundColor: '#fff',
    borderColor: '#e6eaf1',
    textStyle: { color: '#1f2937', fontSize: 12 }
  },
  xAxis: {
    type: 'category',
    boundaryGap: false,
    data: trend.value.map((item) => item.examTitle || '-'),
    axisLine: { lineStyle: { color: '#e6eaf1' } },
    axisTick: { show: false },
    axisLabel: { color: '#8a94a6', fontSize: 11, formatter: (value) => (value.length > 8 ? `${value.slice(0, 8)}…` : value) }
  },
  yAxis: {
    type: 'value',
    min: 0,
    axisLine: { show: false },
    axisTick: { show: false },
    splitLine: { lineStyle: { color: '#eef1f6' } },
    axisLabel: { color: '#8a94a6', fontSize: 11 }
  },
  series: [
    {
      name: '平均分',
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 6,
      data: trend.value.map((item) => Number(item.avgScore ?? 0)),
      lineStyle: { width: 2 },
      itemStyle: { color: '#1f6feb' },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(31,111,235,0.16)' },
            { offset: 1, color: 'rgba(31,111,235,0.01)' }
          ]
        }
      }
    }
  ]
}))

function statClass(index) {
  return ['', 'is-cyan', 'is-orange', 'is-gray', '', 'is-cyan'][index % 6]
}

function formatCardValue(value) {
  if (value === null || value === undefined || value === '') return '-'
  return value
}

function goTodo(todo) {
  if (!todo || !todo.route) {
    ElMessage.info('该待办暂无跳转目标')
    return
  }
  const target = typeof todo.route === 'string' ? todo.route : todo.route.path
  if (!target) return
  try {
    router.push(target)
  } catch (e) {
    ElMessage.warning('页面地址无效')
  }
}

async function loadData() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await fetchDashboardStats()
    cards.value = Array.isArray(data?.cards) ? data.cards : []
    recentExams.value = Array.isArray(data?.recentExams) ? data.recentExams : []
    trend.value = Array.isArray(data?.scoreTrend) ? data.scoreTrend : []
    todos.value = Array.isArray(data?.todos) ? data.todos : []
  } catch (e) {
    loadError.value = e?.message || '请检查后端服务是否已启动'
    cards.value = []
    recentExams.value = []
    trend.value = []
    todos.value = []
  } finally {
    loading.value = false
  }
}

onMounted(loadData)
</script>

<style scoped>
.welcome {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: 16px;
}

.welcome h2 {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.welcome p {
  margin: 8px 0 0;
  color: var(--text-muted);
  font-size: 12px;
}

.welcome-divider {
  margin: 0 6px;
}

.welcome-actions {
  display: flex;
  gap: 10px;
}

.dashboard-grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 320px;
  gap: 16px;
  align-items: start;
}

.dashboard-main {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-width: 0;
}

.dashboard-side {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.todo-list {
  padding: 6px 0;
}

.todo-item {
  display: flex;
  align-items: center;
  gap: 10px;
  width: 100%;
  padding: 11px 18px;
  border: none;
  border-bottom: 1px solid #f2f4f8;
  background: transparent;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
  font-size: 13px;
  color: var(--text-regular);
}

.todo-item:last-child {
  border-bottom: none;
}

.todo-item:hover {
  background: #f8fafd;
}

.todo-dot {
  flex: none;
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: #1f6feb;
}

.todo-dot.dot-1 {
  background: #13a8a8;
}

.todo-dot.dot-2 {
  background: #f59e0b;
}

.todo-dot.dot-3 {
  background: #94a3b8;
}

.todo-text {
  flex: 1;
  line-height: 1.5;
  overflow: hidden;
  text-overflow: ellipsis;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.todo-arrow {
  color: #c2cad6;
  font-size: 12px;
  flex: none;
}

.quick-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  padding: 14px;
}

.quick-item {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 11px 12px;
  border: 1px solid #eef1f6;
  border-radius: 6px;
  background: #fbfcfe;
  cursor: pointer;
  font-family: inherit;
  font-size: 12px;
  color: var(--text-regular);
  text-align: left;
}

.quick-item:hover {
  border-color: #c9dcf9;
  color: var(--brand);
  background: #f4f8ff;
}

.quick-icon {
  font-size: 15px;
  color: var(--brand);
}

.dashboard :deep(.el-table td.el-table__cell) {
  border-bottom: 1px solid #f2f4f8;
}

@media (max-width: 1200px) {
  .dashboard-grid {
    grid-template-columns: 1fr;
  }
  .dashboard-side {
    flex-direction: row;
  }
  .dashboard-side > .card-block {
    flex: 1;
  }
}
</style>
