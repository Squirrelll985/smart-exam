<template>
  <div class="page my-scores-page">
    <PageHeader title="我的成绩" desc="查看历次考试成绩、知识点掌握情况与逐题解析">
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="loadRecords">刷新</el-button>
      </template>
    </PageHeader>

    <div class="card-block">
      <el-table v-loading="loading" :data="records" border>
        <el-table-column prop="examTitle" label="考试" min-width="240" show-overflow-tooltip />
        <el-table-column label="得分" width="100" align="right">
          <template #default="{ row }">
            <span class="num score-strong">{{ formatScore(row.score) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="满分" width="90" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.fullScore ?? '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="排名" width="110" align="center">
          <template #default="{ row }">
            <span v-if="row.rank" class="num rank">第 {{ row.rank }} 名</span>
            <span v-else class="muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="recordStatusTag(row.status)">
              {{ recordStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="交卷时间" width="175">
          <template #default="{ row }">{{ formatDateTime(row.submitTime) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="120" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openReport(row)">查看报告</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无成绩记录，完成考试后可在此查看" :image-size="90" />
        </template>
      </el-table>

      <div class="table-pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :page-sizes="[10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
          @size-change="handleSizeChange"
          @current-change="loadRecords"
        />
      </div>
    </div>

    <el-drawer v-model="reportVisible" title="成绩报告" size="780px" @closed="report = null">
      <div v-loading="reportLoading" class="report-wrap">
        <template v-if="report">
          <div class="report-head">
            <div class="report-head-info">
              <div class="report-exam">{{ report.exam?.title || currentRecord?.examTitle || '-' }}</div>
              <div class="muted small">
                {{ report.exam?.className || '' }}
                <span v-if="report.record?.submitTime"> · 交卷时间 {{ formatDateTime(report.record.submitTime) }}</span>
              </div>
              <div class="report-tags">
                <el-tag size="small" effect="plain" :type="recordStatusTag(report.record?.status)">
                  {{ recordStatusLabel(report.record?.status) }}
                </el-tag>
                <span class="muted small">班级平均 {{ formatScore(report.summary?.classAvg) }} 分</span>
                <span class="muted small">班级最高 {{ formatScore(report.summary?.classMax) }} 分</span>
              </div>
            </div>
            <div class="ring-wrap">
              <BaseChart :option="ringOption" height="180px" />
            </div>
          </div>

          <div class="report-stats">
            <div class="report-stat">
              <span class="label">班级排名</span>
              <b class="num">{{ report.summary?.rank ?? '-' }}<i>/ {{ report.summary?.total ?? '-' }}</i></b>
            </div>
            <div class="report-stat">
              <span class="label">正确率</span>
              <b class="num">{{ toPercent(report.summary?.correctRate) }}</b>
            </div>
            <div class="report-stat">
              <span class="label">得分率</span>
              <b class="num">{{ scoreRate }}</b>
            </div>
            <div class="report-stat">
              <span class="label">主观题待阅</span>
              <b class="num">{{ pendingCount }} 题</b>
            </div>
          </div>

          <div class="card-block report-card">
            <div class="card-head">
              <span class="card-title">知识点掌握度</span>
              <span class="card-sub">按知识点统计得分率</span>
            </div>
            <div class="card-body">
              <BaseChart v-if="kpMastery.length" :option="kpOption" :height="kpChartHeight" />
              <el-empty v-else description="暂无知识点统计数据" :image-size="70" />
            </div>
          </div>

          <div class="card-block report-card">
            <div class="card-head">
              <span class="card-title">学习建议</span>
            </div>
            <div class="card-body">
              <div class="advice-text">{{ report.summary?.advice || '暂无学习建议，继续巩固薄弱知识点。' }}</div>
            </div>
          </div>

          <div class="card-block report-card">
            <div class="card-head">
              <span class="card-title">逐题解析</span>
              <span class="card-sub">{{ report.answers?.length ?? 0 }} 题</span>
            </div>
            <div class="report-answers">
              <div v-for="(answer, index) in report.answers || []" :key="answer.questionId || index" class="report-answer">
                <div class="answer-head">
                  <span class="q-index">{{ index + 1 }}</span>
                  <el-tag size="small" effect="plain" :type="questionTypeTag(answer.type)">
                    {{ answer.typeName || questionTypeLabel(answer.type) }}
                  </el-tag>
                  <span class="answer-score num" :class="{ zero: Number(answer.score) <= 0 }">
                    {{ formatScore(answer.score) }} / {{ answer.fullScore ?? 0 }} 分
                  </span>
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
                    <div class="answer-label">我的答案</div>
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
                <div v-if="answer.comment" class="q-block">
                  <div class="answer-label">教师评语</div>
                  <div class="answer-block comment">{{ answer.comment }}</div>
                </div>
              </div>
              <el-empty v-if="!(report.answers || []).length" description="暂无答题明细" :image-size="80" />
            </div>
          </div>
        </template>
        <el-empty v-else-if="!reportLoading" description="未能加载成绩报告" :image-size="90" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import BaseChart from '@/components/BaseChart.vue'
import { fetchMyRecords, fetchRecordReport } from '@/api/exam'
import {
  formatDateTime,
  formatScore,
  recordStatusLabel,
  recordStatusTag,
  questionTypeLabel,
  questionTypeTag,
  toPercent
} from '@/utils/format'

const records = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)

const reportVisible = ref(false)
const reportLoading = ref(false)
const report = ref(null)
const currentRecord = ref(null)

const kpMastery = computed(() => {
  const list = report.value?.summary?.kpMastery
  return Array.isArray(list) ? list : []
})

const scoreRate = computed(() => {
  const score = Number(report.value?.summary?.score)
  const full = Number(report.value?.summary?.fullScore)
  if (!full) return '-'
  return `${((score / full) * 100).toFixed(1)}%`
})

const pendingCount = computed(() => {
  const answers = report.value?.answers || []
  return answers.filter((answer) => {
    const isSubjective = answer.type === 'BLANK' || answer.type === 'SHORT'
    return isSubjective && (answer.score === null || answer.score === undefined)
  }).length
})

const kpChartHeight = computed(() => `${Math.max(200, kpMastery.value.length * 38 + 60)}px`)

const ringOption = computed(() => {
  const score = Number(report.value?.summary?.score) || 0
  const full = Number(report.value?.summary?.fullScore) || 0
  const rest = Math.max(full - score, 0)
  return {
    series: [
      {
        type: 'pie',
        radius: ['72%', '88%'],
        center: ['50%', '50%'],
        silent: true,
        label: { show: false },
        data: [
          { value: score, itemStyle: { color: '#1f6feb' } },
          { value: rest || (full ? 0 : 1), itemStyle: { color: '#eef1f6' } }
        ]
      }
    ],
    graphic: [
      {
        type: 'text',
        left: 'center',
        top: '40%',
        style: {
          text: full ? `${formatScore(score)}` : '-',
          fontSize: 30,
          fontWeight: 600,
          fill: '#1f2937',
          textAlign: 'center'
        }
      },
      {
        type: 'text',
        left: 'center',
        top: '60%',
        style: {
          text: full ? `满分 ${full}` : '暂无成绩',
          fontSize: 11,
          fill: '#8a94a6',
          textAlign: 'center'
        }
      }
    ]
  }
})

const kpOption = computed(() => ({
  grid: { left: 10, right: 60, top: 10, bottom: 10, containLabel: true },
  tooltip: {
    trigger: 'axis',
    axisPointer: { type: 'shadow' },
    backgroundColor: '#fff',
    borderColor: '#e6eaf1',
    textStyle: { color: '#1f2937', fontSize: 12 },
    formatter: (params) => {
      const item = params[0]
      return `${item.name}<br/>得分率：${Number(item.value).toFixed(1)}%`
    }
  },
  xAxis: {
    type: 'value',
    max: 100,
    axisLine: { show: false },
    axisTick: { show: false },
    splitLine: { lineStyle: { color: '#eef1f6' } },
    axisLabel: { color: '#8a94a6', fontSize: 11, formatter: '{value}%' }
  },
  yAxis: {
    type: 'category',
    data: kpMastery.value.map((item) => item.kpName || '-'),
    axisLine: { lineStyle: { color: '#e6eaf1' } },
    axisTick: { show: false },
    axisLabel: { color: '#4b5563', fontSize: 11 }
  },
  series: [
    {
      type: 'bar',
      barWidth: 14,
      data: kpMastery.value.map((item) => Number(item.rate) || 0),
      itemStyle: { color: '#13a8a8', borderRadius: [0, 3, 3, 0] },
      label: {
        show: true,
        position: 'right',
        color: '#6b7280',
        fontSize: 11,
        formatter: (params) => `${Number(params.value).toFixed(1)}%`
      }
    }
  ]
}))

async function loadRecords() {
  loading.value = true
  try {
    const data = await fetchMyRecords({ page: page.value, size: size.value })
    records.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total) || 0
  } catch (e) {
    records.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSizeChange() {
  page.value = 1
  loadRecords()
}

async function openReport(row) {
  currentRecord.value = row
  reportVisible.value = true
  reportLoading.value = true
  report.value = null
  try {
    const data = await fetchRecordReport(row.recordId)
    report.value = data || null
  } catch (e) {
    report.value = null
  } finally {
    reportLoading.value = false
  }
}

onMounted(loadRecords)
</script>

<style scoped>
.score-strong {
  font-weight: 600;
  color: var(--brand);
  font-size: 14px;
}

.rank {
  color: var(--text-regular);
}

.report-wrap {
  min-height: 300px;
}

.report-head {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 4px 0 18px;
  border-bottom: 1px solid #eef1f6;
}

.report-head-info {
  flex: 1;
  min-width: 0;
}

.report-exam {
  font-size: 17px;
  font-weight: 600;
  margin-bottom: 8px;
  line-height: 1.5;
}

.report-tags {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 10px;
}

.ring-wrap {
  width: 180px;
  flex: none;
}

.report-stats {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
  margin: 16px 0;
}

.report-stat {
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 6px;
  padding: 12px 14px;
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.report-stat .label {
  font-size: 11px;
  color: var(--text-muted);
}

.report-stat b {
  font-size: 19px;
  font-weight: 600;
  color: var(--text-main);
}

.report-stat b i {
  font-size: 11px;
  font-style: normal;
  color: var(--text-muted);
  font-weight: 400;
  margin-left: 2px;
}

.report-card {
  margin-bottom: 16px;
}

.advice-text {
  font-size: 13px;
  line-height: 1.9;
  color: var(--text-regular);
  white-space: pre-wrap;
  padding: 14px 16px;
  background: #f7fbff;
  border: 1px solid #e3edfb;
  border-radius: 6px;
}

.report-answers {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 16px 18px;
}

.report-answer {
  border: 1px solid #eef1f6;
  border-radius: 6px;
  padding: 14px 16px;
}

.answer-head {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-bottom: 10px;
}

.q-index {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  background: #eaf2ff;
  color: var(--brand);
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.answer-score {
  margin-left: auto;
  font-size: 13px;
  font-weight: 600;
  color: var(--brand);
}

.answer-score.zero {
  color: #f56c6c;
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
  gap: 5px;
  margin-bottom: 10px;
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
}

.q-block {
  margin-top: 10px;
}

.comment {
  background: #fffaf0;
  border-color: #f7e6c4;
}

@media (max-width: 900px) {
  .report-stats {
    grid-template-columns: repeat(2, 1fr);
  }
  .answer-columns {
    grid-template-columns: 1fr;
  }
}
</style>
