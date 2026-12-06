<template>
  <div class="page papers-page">
    <PageHeader title="试卷管理" desc="手动选题组卷或按规则智能组卷，查看试卷结构与参考答案">
      <template #actions>
        <el-button @click="openAuto">
          <el-icon><MagicStick /></el-icon>智能组卷
        </el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新建试卷
        </el-button>
      </template>
    </PageHeader>

    <div class="card-block">
      <div class="filter-bar">
        <el-form :inline="true" @submit.prevent>
          <el-form-item label="科目">
            <el-select v-model="filters.subjectId" placeholder="全部科目" clearable style="width: 180px" @change="handleSearch">
              <el-option v-for="item in subjects" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" placeholder="试卷名称" clearable style="width: 200px" @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSearch">
              <el-icon><Search /></el-icon>查询
            </el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="papers" border>
        <el-table-column prop="title" label="试卷名称" min-width="240" show-overflow-tooltip>
          <template #default="{ row }">
            <el-button link type="primary" class="paper-link" @click="openDetail(row)">{{ row.title }}</el-button>
          </template>
        </el-table-column>
        <el-table-column prop="subjectName" label="科目" width="130" show-overflow-tooltip />
        <el-table-column label="总分" width="80" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.totalScore ?? '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="130">
          <template #default="{ row }">
            <span class="text-nowrap">{{ formatDuration(row.duration) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="题量" width="80" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.questionCount ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="creatorName" label="创建人" width="110" show-overflow-tooltip />
        <el-table-column label="创建时间" width="170">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openDetail(row)">详情</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无试卷，可手动选题或使用智能组卷" :image-size="90" />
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
          @current-change="loadPapers"
        />
      </div>
    </div>

    <!-- 手动组卷 -->
    <el-dialog
      v-model="createVisible"
      title="新建试卷"
      width="900px"
      top="5vh"
      class="paper-dialog"
      :close-on-click-modal="false"
      @closed="resetCreate"
    >
      <el-form ref="createFormRef" :model="createForm" :rules="createRules" label-width="76px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="试卷名称" prop="title">
              <el-input v-model="createForm.title" maxlength="80" placeholder="例如：数据结构期中测试卷" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="科目" prop="subjectId">
              <el-select v-model="createForm.subjectId" placeholder="请选择" style="width: 100%" @change="handleCandidateSubjectChange">
                <el-option v-for="item in subjects" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="时长" prop="duration">
              <el-input-number v-model="createForm.duration" :min="10" :max="300" :step="10" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>

      <div class="candidate-head">
        <div class="candidate-title">从题库选择题目</div>
        <div class="candidate-filters">
          <el-select v-model="candidateQuery.type" placeholder="全部题型" clearable size="small" style="width: 110px" @change="loadCandidates">
            <el-option v-for="item in QUESTION_TYPES" :key="item.value" :label="item.label" :value="item.value" />
          </el-select>
          <el-input
            v-model="candidateQuery.keyword"
            placeholder="搜索题干"
            size="small"
            clearable
            style="width: 160px"
            @keyup.enter="loadCandidates"
          />
          <el-button size="small" @click="loadCandidates">搜索</el-button>
        </div>
      </div>

      <el-table
        ref="candidateTableRef"
        v-loading="candidateLoading"
        :data="candidates"
        border
        height="330"
        row-key="id"
        @selection-change="onCandidateSelect"
      >
        <el-table-column type="selection" width="44" align="center" reserve-selection :selectable="() => true" />
        <el-table-column label="题干" min-width="280" show-overflow-tooltip>
          <template #default="{ row }">{{ row.stem }}</template>
        </el-table-column>
        <el-table-column label="题型" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="questionTypeTag(row.type)">
              {{ row.typeName || questionTypeLabel(row.type) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="80" align="center">
          <template #default="{ row }">{{ difficultyLabel(row.difficulty) }}</template>
        </el-table-column>
        <el-table-column label="本题分值" width="120" align="center">
          <template #default="{ row }">
            <el-input-number
              v-model="scoreMap[row.id]"
              :min="0.5"
              :max="100"
              :step="0.5"
              size="small"
              controls-position="right"
              :disabled="!isCandidateSelected(row.id)"
              style="width: 96px"
            />
          </template>
        </el-table-column>
        <template #empty>
          <el-empty :description="createForm.subjectId ? '该科目暂无题目' : '请先选择科目'" :image-size="70" />
        </template>
      </el-table>

      <div class="candidate-pager">
        <el-pagination
          v-model:current-page="candidateQuery.page"
          :page-size="candidateQuery.size"
          :total="candidateTotal"
          layout="total, prev, pager, next"
          small
          background
          @current-change="loadCandidates"
        />
      </div>

      <div class="paper-summary">
        <span>已选 <strong class="num">{{ selectedCandidates.length }}</strong> 题</span>
        <span>合计 <strong class="num">{{ totalScore }}</strong> 分</span>
        <span class="muted small">总分与题量随选择实时计算</span>
      </div>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="createSubmitting" @click="submitCreate">创建试卷</el-button>
      </template>
    </el-dialog>

    <!-- 智能组卷 -->
    <el-dialog v-model="autoVisible" title="智能组卷" width="720px" :close-on-click-modal="false" @closed="resetAuto">
      <el-form ref="autoFormRef" :model="autoForm" :rules="autoRules" label-width="82px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="试卷名称" prop="title">
              <el-input v-model="autoForm.title" maxlength="80" placeholder="例如：操作系统单元测验" />
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="科目" prop="subjectId">
              <el-select v-model="autoForm.subjectId" placeholder="请选择" style="width: 100%" @change="handleAutoSubjectChange">
                <el-option v-for="item in subjects" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="时长" prop="duration">
              <el-input-number v-model="autoForm.duration" :min="10" :max="300" :step="10" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="限定知识点">
          <el-select
            v-model="autoForm.kpIds"
            multiple
            collapse-tags
            collapse-tags-tooltip
            filterable
            clearable
            placeholder="不选则在全科目范围内抽题"
            :disabled="!autoForm.subjectId"
            style="width: 100%"
          >
            <el-option v-for="item in autoKps" :key="item.id" :label="item.name" :value="item.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="组卷规则">
          <div class="rule-list">
            <div class="rule-head">
              <span>题型</span>
              <span>数量</span>
              <span>每题分值</span>
              <span>小计</span>
              <span></span>
            </div>
            <div v-for="(rule, index) in autoForm.rules" :key="index" class="rule-row">
              <el-select v-model="rule.type" style="width: 140px">
                <el-option v-for="item in QUESTION_TYPES" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
              <el-input-number v-model="rule.count" :min="1" :max="100" controls-position="right" style="width: 110px" />
              <el-input-number v-model="rule.score" :min="0.5" :max="100" :step="0.5" controls-position="right" style="width: 110px" />
              <span class="num rule-subtotal">{{ ((Number(rule.count) || 0) * (Number(rule.score) || 0)).toFixed(1) }} 分</span>
              <el-button
                link
                type="danger"
                :icon="Delete"
                :disabled="autoForm.rules.length <= 1"
                @click="removeRule(index)"
              />
            </div>
            <el-button link type="primary" :icon="Plus" @click="addRule">添加规则行</el-button>
          </div>
        </el-form-item>
      </el-form>

      <div class="auto-summary">
        <span>预计总分：<strong class="num">{{ autoTotalScore }}</strong> 分</span>
        <span>预计题量：<strong class="num">{{ autoTotalCount }}</strong> 题</span>
        <span class="muted small">系统将按规则从题库随机抽题，若题量不足会提示调整</span>
      </div>

      <template #footer>
        <el-button @click="autoVisible = false">取消</el-button>
        <el-button type="primary" :loading="autoSubmitting" @click="submitAuto">开始组卷</el-button>
      </template>
    </el-dialog>

    <!-- 试卷详情 -->
    <el-drawer v-model="detailVisible" title="试卷详情" size="760px">
      <div v-loading="detailLoading">
        <template v-if="detail">
          <div class="detail-head">
            <div class="detail-title">{{ detail.title }}</div>
            <div class="detail-meta">
              <span>科目：{{ detail.subjectName || '-' }}</span>
              <span>总分：{{ detail.totalScore ?? '-' }} 分</span>
              <span>时长：{{ formatDuration(detail.duration) }}</span>
              <span>题量：{{ detail.questions?.length ?? 0 }} 题</span>
              <span>创建人：{{ detail.creatorName || '-' }}</span>
              <span>创建时间：{{ formatDateTime(detail.createdAt) }}</span>
            </div>
          </div>

          <div class="detail-questions">
            <div v-for="(question, index) in detail.questions || []" :key="question.questionId || index" class="detail-question">
              <div class="detail-question-head">
                <span class="q-index">{{ index + 1 }}</span>
                <el-tag size="small" effect="plain" :type="questionTypeTag(question.type)">
                  {{ question.typeName || questionTypeLabel(question.type) }}
                </el-tag>
                <el-tag size="small" type="info" effect="plain">{{ difficultyLabel(question.difficulty) }}</el-tag>
                <span class="q-score num">{{ question.scoreAssigned ?? question.score ?? 0 }} 分</span>
              </div>
              <div class="q-stem">{{ question.stem }}</div>
              <div v-if="question.options && question.options.length" class="q-options">
                <div v-for="option in question.options" :key="option.key" class="q-option">
                  <span class="option-badge">{{ option.key }}</span>
                  <span>{{ option.text }}</span>
                </div>
              </div>
              <div class="q-block">
                <div class="answer-label">参考答案</div>
                <div class="answer-block">{{ question.answer || '-' }}</div>
              </div>
              <div v-if="question.analysis" class="q-block">
                <div class="answer-label">解析</div>
                <div class="answer-block">{{ question.analysis }}</div>
              </div>
            </div>
            <el-empty v-if="!(detail.questions || []).length" description="试卷暂无题目" :image-size="90" />
          </div>
        </template>
        <el-empty v-else-if="!detailLoading" description="未能加载试卷详情" :image-size="90" />
      </div>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Delete, Search, MagicStick } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import { fetchPapers, fetchPaper, createPaper, autoCreatePaper, deletePaper } from '@/api/paper'
import { fetchQuestions } from '@/api/question'
import { fetchSubjects, fetchKnowledgePoints } from '@/api/subject'
import {
  QUESTION_TYPES,
  difficultyLabel,
  questionTypeLabel,
  questionTypeTag,
  formatDateTime,
  formatDuration
} from '@/utils/format'

const subjects = ref([])
const papers = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const filters = reactive({ subjectId: null, keyword: '' })

/* 手动组卷 */
const createVisible = ref(false)
const createSubmitting = ref(false)
const createFormRef = ref(null)
const createForm = reactive({ title: '', subjectId: null, duration: 90 })
const candidates = ref([])
const candidateTotal = ref(0)
const candidateLoading = ref(false)
const candidateQuery = reactive({ page: 1, size: 10, type: '', keyword: '' })
const selectedCandidates = ref([])
const scoreMap = reactive({})
const candidateTableRef = ref(null)

const createRules = {
  title: [{ required: true, message: '请输入试卷名称', trigger: 'blur' }],
  subjectId: [{ required: true, message: '请选择科目', trigger: 'change' }],
  duration: [{ required: true, message: '请设置考试时长', trigger: 'change' }]
}

const totalScore = computed(() => {
  return selectedCandidates.value.reduce((sum, row) => {
    const value = Number(scoreMap[row.id])
    return sum + (Number.isFinite(value) ? value : 0)
  }, 0)
})

/* 智能组卷 */
const autoVisible = ref(false)
const autoSubmitting = ref(false)
const autoFormRef = ref(null)
const autoKps = ref([])
const autoForm = reactive({
  title: '',
  subjectId: null,
  duration: 90,
  kpIds: [],
  rules: [{ type: 'SINGLE', count: 10, score: 2 }]
})

const autoRules = {
  title: [{ required: true, message: '请输入试卷名称', trigger: 'blur' }],
  subjectId: [{ required: true, message: '请选择科目', trigger: 'change' }],
  duration: [{ required: true, message: '请设置考试时长', trigger: 'change' }]
}

const autoTotalScore = computed(() => {
  return autoForm.rules.reduce((sum, rule) => {
    return sum + (Number(rule.count) || 0) * (Number(rule.score) || 0)
  }, 0)
})

const autoTotalCount = computed(() => {
  return autoForm.rules.reduce((sum, rule) => sum + (Number(rule.count) || 0), 0)
})

/* 详情 */
const detailVisible = ref(false)
const detailLoading = ref(false)
const detail = ref(null)

function isCandidateSelected(id) {
  return selectedCandidates.value.some((row) => row.id === id)
}

function onCandidateSelect(rows) {
  selectedCandidates.value = rows
  rows.forEach((row) => {
    if (scoreMap[row.id] === undefined) {
      scoreMap[row.id] = Number(row.score) || 5
    }
  })
}

async function loadSubjects() {
  try {
    const data = await fetchSubjects()
    subjects.value = Array.isArray(data) ? data : []
  } catch (e) {
    subjects.value = []
  }
}

async function loadPapers() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (filters.subjectId) params.subjectId = filters.subjectId
    if (filters.keyword) params.keyword = filters.keyword.trim()
    const data = await fetchPapers(params)
    papers.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total) || 0
  } catch (e) {
    papers.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadPapers()
}

function handleReset() {
  filters.subjectId = null
  filters.keyword = ''
  page.value = 1
  loadPapers()
}

function handleSizeChange() {
  page.value = 1
  loadPapers()
}

function openCreate() {
  createVisible.value = true
  if (filters.subjectId) {
    createForm.subjectId = filters.subjectId
  }
}

function resetCreate() {
  createForm.title = ''
  createForm.subjectId = null
  createForm.duration = 90
  candidates.value = []
  candidateTotal.value = 0
  candidateQuery.page = 1
  candidateQuery.type = ''
  candidateQuery.keyword = ''
  selectedCandidates.value = []
  if (candidateTableRef.value) candidateTableRef.value.clearSelection()
  Object.keys(scoreMap).forEach((key) => delete scoreMap[key])
  if (createFormRef.value) createFormRef.value.clearValidate()
}

function handleCandidateSubjectChange() {
  candidateQuery.page = 1
  selectedCandidates.value = []
  if (candidateTableRef.value) candidateTableRef.value.clearSelection()
  Object.keys(scoreMap).forEach((key) => delete scoreMap[key])
  loadCandidates()
}

async function loadCandidates() {
  if (!createForm.subjectId) {
    candidates.value = []
    candidateTotal.value = 0
    return
  }
  candidateLoading.value = true
  try {
    const params = {
      subjectId: createForm.subjectId,
      page: candidateQuery.page,
      size: candidateQuery.size
    }
    if (candidateQuery.type) params.type = candidateQuery.type
    if (candidateQuery.keyword) params.keyword = candidateQuery.keyword.trim()
    const data = await fetchQuestions(params)
    candidates.value = Array.isArray(data?.records) ? data.records : []
    candidateTotal.value = Number(data?.total) || 0
    candidates.value.forEach((row) => {
      if (scoreMap[row.id] === undefined) scoreMap[row.id] = Number(row.score) || 5
    })
  } catch (e) {
    candidates.value = []
    candidateTotal.value = 0
  } finally {
    candidateLoading.value = false
  }
}

async function submitCreate() {
  if (!createFormRef.value) return
  try {
    await createFormRef.value.validate()
  } catch (e) {
    return
  }
  if (!selectedCandidates.value.length) {
    ElMessage.warning('请至少选择一道题目')
    return
  }
  const questions = selectedCandidates.value.map((row) => ({
    questionId: row.id,
    score: Number(scoreMap[row.id]) || 0
  }))
  if (questions.some((item) => !item.score || item.score <= 0)) {
    ElMessage.warning('每道题的分值必须大于 0')
    return
  }
  createSubmitting.value = true
  try {
    await createPaper({
      title: createForm.title.trim(),
      subjectId: createForm.subjectId,
      duration: createForm.duration,
      totalScore: totalScore.value,
      questions
    })
    ElMessage.success('试卷创建成功')
    createVisible.value = false
    loadPapers()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    createSubmitting.value = false
  }
}

function openAuto() {
  autoVisible.value = true
  if (filters.subjectId) {
    autoForm.subjectId = filters.subjectId
    loadAutoKps()
  }
}

function resetAuto() {
  autoForm.title = ''
  autoForm.subjectId = null
  autoForm.duration = 90
  autoForm.kpIds = []
  autoForm.rules = [{ type: 'SINGLE', count: 10, score: 2 }]
  autoKps.value = []
  if (autoFormRef.value) autoFormRef.value.clearValidate()
}

function addRule() {
  autoForm.rules.push({ type: 'MULTI', count: 5, score: 3 })
}

function removeRule(index) {
  if (autoForm.rules.length <= 1) return
  autoForm.rules.splice(index, 1)
}

async function loadAutoKps() {
  if (!autoForm.subjectId) {
    autoKps.value = []
    return
  }
  try {
    const data = await fetchKnowledgePoints(autoForm.subjectId)
    autoKps.value = Array.isArray(data) ? data : []
  } catch (e) {
    autoKps.value = []
  }
}

function handleAutoSubjectChange() {
  autoForm.kpIds = []
  loadAutoKps()
}

async function submitAuto() {
  if (!autoFormRef.value) return
  try {
    await autoFormRef.value.validate()
  } catch (e) {
    return
  }
  const rules = autoForm.rules
    .map((rule) => ({ type: rule.type, count: Number(rule.count) || 0, score: Number(rule.score) || 0 }))
    .filter((rule) => rule.count > 0)
  if (!rules.length) {
    ElMessage.warning('请至少配置一条有效的组卷规则')
    return
  }
  if (rules.some((rule) => rule.score <= 0)) {
    ElMessage.warning('每题分值必须大于 0')
    return
  }
  autoSubmitting.value = true
  try {
    const data = await autoCreatePaper({
      title: autoForm.title.trim(),
      subjectId: autoForm.subjectId,
      duration: autoForm.duration,
      totalScore: autoTotalScore.value,
      kpIds: autoForm.kpIds,
      rules
    })
    ElMessage.success(`组卷成功，共 ${data?.questionCount ?? autoTotalCount.value} 题，总分 ${data?.totalScore ?? autoTotalScore.value} 分`)
    autoVisible.value = false
    loadPapers()
    if (data && data.id) {
      detail.value = data
      detailVisible.value = true
    }
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    autoSubmitting.value = false
  }
}

async function openDetail(row) {
  detailVisible.value = true
  detailLoading.value = true
  detail.value = null
  try {
    const data = await fetchPaper(row.id)
    detail.value = data || null
  } catch (e) {
    detail.value = null
  } finally {
    detailLoading.value = false
  }
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除试卷「${row.title}」？删除后不可恢复。`, '删除试卷', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await deletePaper(row.id)
      ElMessage.success('试卷已删除')
      if (papers.value.length === 1 && page.value > 1) page.value -= 1
      loadPapers()
    })
    .catch(() => {})
}

watch(
  () => createVisible.value,
  (visible) => {
    if (visible && createForm.subjectId) loadCandidates()
  }
)

onMounted(async () => {
  await loadSubjects()
  loadPapers()
})
</script>

<style scoped>
.paper-link {
  font-weight: 500;
}

.text-nowrap {
  white-space: nowrap;
}

.candidate-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 4px 0 10px;
  gap: 12px;
}

.candidate-title {
  font-size: 13px;
  font-weight: 600;
  color: var(--text-main);
}

.candidate-filters {
  display: flex;
  align-items: center;
  gap: 8px;
}

.candidate-pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 10px;
}

.paper-summary {
  display: flex;
  align-items: center;
  gap: 22px;
  margin-top: 14px;
  padding: 12px 16px;
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 6px;
  font-size: 13px;
  color: var(--text-regular);
}

.paper-summary strong {
  color: var(--brand);
  font-size: 16px;
  margin: 0 2px;
}

.rule-list {
  width: 100%;
}

.rule-head,
.rule-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.rule-head {
  color: var(--text-muted);
  font-size: 12px;
  padding-bottom: 6px;
}

.rule-head span:nth-child(1) {
  width: 140px;
}

.rule-head span:nth-child(2),
.rule-head span:nth-child(3) {
  width: 110px;
}

.rule-head span:nth-child(4) {
  width: 70px;
}

.rule-row {
  margin-bottom: 8px;
}

.rule-subtotal {
  width: 70px;
  color: var(--text-regular);
  font-size: 12px;
}

.auto-summary {
  display: flex;
  align-items: center;
  gap: 24px;
  padding: 12px 16px;
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 6px;
  font-size: 13px;
}

.auto-summary strong {
  color: var(--brand);
  font-size: 16px;
  margin: 0 2px;
}

.detail-head {
  padding-bottom: 16px;
  border-bottom: 1px solid #eef1f6;
  margin-bottom: 16px;
}

.detail-title {
  font-size: 17px;
  font-weight: 600;
  margin-bottom: 10px;
}

.detail-meta {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 20px;
  color: var(--text-muted);
  font-size: 12px;
}

.detail-questions {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.detail-question {
  border: 1px solid #eef1f6;
  border-radius: 6px;
  padding: 14px 16px;
}

.detail-question-head {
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
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 600;
}

.q-score {
  margin-left: auto;
  font-size: 12px;
  color: var(--text-muted);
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

.q-block {
  margin-top: 8px;
}
</style>
