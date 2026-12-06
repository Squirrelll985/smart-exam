<template>
  <div class="page analysis-page">
    <PageHeader title="成绩分析" desc="从分数分布、题目质量与知识点掌握度多维分析考试结果">
      <template #actions>
        <el-select
          v-model="examId"
          placeholder="请选择考试"
          filterable
          style="width: 300px"
          :loading="examLoading"
          @change="loadAnalysis"
        >
          <el-option
            v-for="item in exams"
            :key="item.id"
            :label="`${item.title}（${item.className || '未分班'}）`"
            :value="item.id"
          />
        </el-select>
      </template>
    </PageHeader>

    <div v-if="!examId" class="card-block">
      <div class="card-body">
        <el-empty description="请选择需要分析的考试" :image-size="100" />
      </div>
    </div>

    <div v-else v-loading="loading" class="analysis-content">
      <template v-if="analysis">
        <div class="exam-banner">
          <div>
            <div class="exam-title">{{ analysis.exam?.title || currentExam?.title || '-' }}</div>
            <div class="exam-meta">
              <span>{{ analysis.exam?.className || currentExam?.className || '-' }}</span>
              <span>{{ formatDateTime(analysis.exam?.startTime || currentExam?.startTime) }}</span>
              <span>{{ analysis.exam?.paperTitle || currentExam?.paperTitle || '-' }}</span>
            </div>
          </div>
          <el-tag effect="plain" :type="examStatusTag(analysis.exam?.status, analysis.exam?.statusName)">
            {{ analysis.exam?.statusName || currentExam?.statusName || '已结束' }}
          </el-tag>
        </div>

        <div class="stat-grid six">
          <div class="stat-card">
            <div class="stat-label">参考人数</div>
            <div class="stat-value">{{ summary.participants ?? 0 }}<span class="stat-unit">人</span></div>
          </div>
          <div class="stat-card is-cyan">
            <div class="stat-label">平均分</div>
            <div class="stat-value">{{ formatScore(summary.avgScore) }}<span class="stat-unit">分</span></div>
          </div>
          <div class="stat-card is-orange">
            <div class="stat-label">最高分</div>
            <div class="stat-value">{{ formatScore(summary.maxScore) }}</div>
          </div>
          <div class="stat-card is-gray">
            <div class="stat-label">最低分</div>
            <div class="stat-value">{{ formatScore(summary.minScore) }}</div>
          </div>
          <div class="stat-card">
            <div class="stat-label">及格率</div>
            <div class="stat-value">{{ toPercent(summary.passRate) }}</div>
          </div>
          <div class="stat-card is-cyan">
            <div class="stat-label">优秀率</div>
            <div class="stat-value">{{ toPercent(summary.excellentRate) }}</div>
          </div>
        </div>

        <div class="chart-row">
          <div class="card-block">
            <div class="card-head">
              <span class="card-title">分数段分布</span>
              <span class="card-sub">按分数区间统计人数</span>
            </div>
            <div class="card-body">
              <BaseChart v-if="distribution.length" :option="distributionOption" height="300px" />
              <el-empty v-else description="暂无分数分布数据" :image-size="80" />
            </div>
          </div>
          <div class="card-block">
            <div class="card-head">
              <span class="card-title">知识点掌握度</span>
              <span class="card-sub">平均得分率</span>
            </div>
            <div class="card-body">
              <BaseChart v-if="kpStats.length" :option="radarOption" height="300px" />
              <el-empty v-else description="暂无知识点统计数据" :image-size="80" />
            </div>
          </div>
        </div>

        <div class="card-block">
          <div class="card-head">
            <div>
              <span class="card-title">题目质量分析</span>
              <span class="card-sub">区分度低于 20 的题目建议修订</span>
            </div>
            <el-tag type="info" effect="plain">{{ questionStats.length }} 题</el-tag>
          </div>
          <el-table :data="questionStats" border>
            <el-table-column label="题号" width="65" align="center">
              <template #default="{ $index }">{{ $index + 1 }}</template>
            </el-table-column>
            <el-table-column label="题干" min-width="300" show-overflow-tooltip>
              <template #default="{ row }">{{ row.stem }}</template>
            </el-table-column>
            <el-table-column label="题型" width="95" align="center">
              <template #default="{ row }">
                <el-tag size="small" effect="plain" :type="questionTypeTag(row.type)">
                  {{ questionTypeLabel(row.type) }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="平均得分率" width="200">
              <template #default="{ row }">
                <div class="rate-cell">
                  <el-progress
                    :percentage="Math.min(Math.max(Number(row.avgRate) || 0, 0), 100)"
                    :stroke-width="8"
                    :show-text="false"
                    :color="rateColor(row.avgRate)"
                  />
                  <span class="num small">{{ toPercent(row.avgRate) }}</span>
                </div>
              </template>
            </el-table-column>
            <el-table-column label="难度指数" width="100" align="right">
              <template #default="{ row }">
                <span class="num">{{ formatScore(row.difficultyIndex) }}</span>
              </template>
            </el-table-column>
            <el-table-column label="区分度" width="160" align="right">
              <template #default="{ row }">
                <span
                  class="num discrimination"
                  :class="{ 'is-low': Number(row.discrimination) < 20 }"
                >
                  {{ formatScore(row.discrimination, 2) }}
                </span>
                <el-tag v-if="Number(row.discrimination) < 20" size="small" type="danger" effect="plain" class="fix-tag">
                  需修订
                </el-tag>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无题目统计数据" :image-size="80" />
            </template>
          </el-table>
        </div>

        <div class="card-block">
          <div class="card-head">
            <span class="card-title">成绩排名</span>
            <span class="card-sub">共 {{ scoreList.length }} 名考生</span>
          </div>
          <el-table :data="scoreList" border max-height="420">
            <el-table-column label="排名" width="80" align="center">
              <template #default="{ row }">
                <span class="rank num" :class="{ 'rank-top': Number(row.rank) <= 3 }">{{ row.rank }}</span>
              </template>
            </el-table-column>
            <el-table-column prop="studentName" label="学生" min-width="160" show-overflow-tooltip />
            <el-table-column label="得分" width="120" align="right">
              <template #default="{ row }">
                <span class="num score-value">{{ formatScore(row.score) }}</span>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="暂无成绩数据" :image-size="80" />
            </template>
          </el-table>
        </div>
      </template>

      <div v-else-if="!loading" class="card-block">
        <div class="card-body">
          <el-empty description="暂无该考试的分析数据，请确认考试已结束并完成阅卷" :image-size="100" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import PageHeader from '@/components/PageHeader.vue'
import BaseChart from '@/components/BaseChart.vue'
import { fetchExams } from '@/api/exam'
import { fetchExamAnalysis } from '@/api/analysis'
import {
  examStatusTag,
  formatDateTime,
  formatScore,
  questionTypeLabel,
  questionTypeTag,
  toPercent,
  CHART_COLORS
} from '@/utils/format'

const exams = ref([])
const examId = ref(null)
const examLoading = ref(false)
const loading = ref(false)
const analysis = ref(null)

const currentExam = computed(() => exams.value.find((item) => item.id === examId.value) || null)
const summary = computed(() => analysis.value?.summary || {})
const distribution = computed(() => (Array.isArray(analysis.value?.distribution) ? analysis.value.distribution : []))
const kpStats = computed(() => (Array.isArray(analysis.value?.kpStats) ? analysis.value.kpStats : []))
const questionStats = computed(() =>
  Array.isArray(analysis.value?.questionStats) ? analysis.value.questionStats : []
)
const scoreList = computed(() => {
  const list = Array.isArray(analysis.value?.scoreList) ? [...analysis.value.scoreList] : []
  return list.sort((a, b) => Number(a.rank ?? 9999) - Number(b.rank ?? 9999))
})

const distributionOption = computed(() => ({
  color: ['#1f6feb'],
  grid: { left: 40, right: 20, top: 24, bottom: 30, containLabel: true },
  tooltip: {
    trigger: 'axis',
    axisPointer: { type: 'shadow' },
    backgroundColor: '#fff',
    borderColor: '#e6eaf1',
    textStyle: { color: '#1f2937', fontSize: 12 }
  },
  xAxis: {
    type: 'category',
    data: distribution.value.map((item) => item.range),
    axisTick: { show: false },
    axisLine: { lineStyle: { color: '#e6eaf1' } },
    axisLabel: { color: '#8a94a6', fontSize: 11 }
  },
  yAxis: {
    type: 'value',
    minInterval: 1,
    axisLine: { show: false },
    axisTick: { show: false },
    splitLine: { lineStyle: { color: '#eef1f6' } },
    axisLabel: { color: '#8a94a6', fontSize: 11 }
  },
  series: [
    {
      name: '人数',
      type: 'bar',
      barWidth: 28,
      data: distribution.value.map((item) => Number(item.count) || 0),
      itemStyle: { color: '#1f6feb', borderRadius: [3, 3, 0, 0] },
      label: { show: true, position: 'top', color: '#6b7280', fontSize: 11 }
    }
  ]
}))

const radarOption = computed(() => {
  const indicators = kpStats.value.map((item) => ({ name: item.kpName || '-', max: 100 }))
  return {
    color: ['#13a8a8'],
    tooltip: {
      trigger: 'item',
      backgroundColor: '#fff',
      borderColor: '#e6eaf1',
      textStyle: { color: '#1f2937', fontSize: 12 },
      formatter: (params) => {
        const values = params.value || []
        return kpStats.value
          .map((item, index) => `${item.kpName}：${formatScore(values[index])}%`)
          .join('<br/>')
      }
    },
    radar: {
      indicator: indicators,
      radius: '64%',
      splitNumber: 4,
      axisName: { color: '#6b7280', fontSize: 11 },
      splitLine: { lineStyle: { color: '#e6eaf1' } },
      splitArea: { areaStyle: { color: ['#fbfcfe', '#ffffff'] } },
      axisLine: { lineStyle: { color: '#e6eaf1' } }
    },
    series: [
      {
        type: 'radar',
        symbol: 'circle',
        symbolSize: 5,
        data: [
          {
            value: kpStats.value.map((item) => Number(item.avgRate) || 0),
            name: '平均得分率',
            lineStyle: { width: 2 },
            areaStyle: { color: 'rgba(19,168,168,0.14)' },
            itemStyle: { color: '#13a8a8' }
          }
        ]
      }
    ]
  }
})

function rateColor(value) {
  const n = Number(value) || 0
  if (n >= 80) return '#13a8a8'
  if (n >= 60) return '#1f6feb'
  if (n >= 40) return '#f59e0b'
  return '#f56c6c'
}

async function loadExams() {
  examLoading.value = true
  try {
    const data = await fetchExams({ page: 1, size: 100 })
    exams.value = Array.isArray(data?.records) ? data.records : []
    if (!examId.value && exams.value.length) {
      const graded = exams.value.filter((item) => Number(item.submitted) > 0).sort((a, b) => Number(b.avgScore || 0) - Number(a.avgScore || 0))
      const preferred = graded[0] || exams.value[0]
      examId.value = preferred.id
      loadAnalysis()
    }
  } catch (e) {
    exams.value = []
  } finally {
    examLoading.value = false
  }
}

async function loadAnalysis() {
  if (!examId.value) {
    analysis.value = null
    return
  }
  loading.value = true
  analysis.value = null
  try {
    const data = await fetchExamAnalysis(examId.value)
    analysis.value = data || null
  } catch (e) {
    analysis.value = null
  } finally {
    loading.value = false
  }
}

onMounted(loadExams)
</script>

<style scoped>
.analysis-content {
  display: flex;
  flex-direction: column;
  gap: 16px;
  min-height: 300px;
}

.exam-banner {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 20px;
  background: #fff;
  border: 1px solid var(--card-border);
  border-radius: var(--radius);
  box-shadow: var(--shadow-card);
}

.exam-title {
  font-size: 16px;
  font-weight: 600;
  margin-bottom: 8px;
}

.exam-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 20px;
  color: var(--text-muted);
  font-size: 12px;
}

.stat-grid.six {
  grid-template-columns: repeat(6, minmax(0, 1fr));
}

.chart-row {
  display: grid;
  grid-template-columns: 1.15fr 1fr;
  gap: 16px;
}

.rate-cell {
  display: flex;
  align-items: center;
  gap: 10px;
}

.rate-cell :deep(.el-progress) {
  flex: 1;
}

.discrimination.is-low {
  color: #f56c6c;
  font-weight: 600;
}

.fix-tag {
  margin-left: 8px;
}

.rank {
  font-weight: 600;
  color: var(--text-muted);
}

.rank-top {
  color: #f59e0b;
}

.score-value {
  font-weight: 600;
  color: var(--text-main);
}

@media (max-width: 1400px) {
  .stat-grid.six {
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }
}

@media (max-width: 1100px) {
  .chart-row {
    grid-template-columns: 1fr;
  }
}
</style>
