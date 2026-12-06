<template>
  <div class="page questions-page">
    <PageHeader title="题库管理" desc="维护课程题库，支持多题型录入、Excel 批量导入与 AI 辅助命题">
      <template #actions>
        <el-tag type="info" effect="plain">共 {{ total }} 道题</el-tag>
      </template>
    </PageHeader>

    <div class="card-block">
      <div class="filter-bar">
        <el-form :inline="true" :model="filters" @submit.prevent>
          <el-form-item label="科目">
            <el-select v-model="filters.subjectId" placeholder="全部科目" clearable style="width: 170px" @change="handleSubjectChange">
              <el-option v-for="item in subjects" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="题型">
            <el-select v-model="filters.type" placeholder="全部题型" clearable style="width: 130px">
              <el-option v-for="item in QUESTION_TYPES" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="难度">
            <el-select v-model="filters.difficulty" placeholder="全部难度" clearable style="width: 120px">
              <el-option v-for="item in DIFFICULTIES" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="知识点">
            <el-select
              v-model="filters.kpId"
              placeholder="全部知识点"
              clearable
              filterable
              :disabled="!filters.subjectId"
              style="width: 160px"
            >
              <el-option v-for="item in filterKps" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" placeholder="题干关键词" clearable style="width: 160px" @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item label="来源">
            <el-select
              v-model="filters.source"
              placeholder="全部来源"
              clearable
              filterable
              allow-create
              default-first-option
              style="width: 130px"
            >
              <el-option v-for="item in SOURCES" :key="item" :label="item" :value="item" />
            </el-select>
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSearch">
              <el-icon><Search /></el-icon>查询
            </el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <div class="toolbar">
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新增题目
        </el-button>
        <el-button @click="openImport">
          <el-icon><Upload /></el-icon>Excel 导入
        </el-button>
        <el-button :loading="exporting" @click="handleExport">
          <el-icon><Download /></el-icon>导出
        </el-button>
        <el-button @click="openAi">
          <el-icon><MagicStick /></el-icon>AI 命题
        </el-button>
        <el-button type="danger" plain :disabled="!selection.length" @click="handleBatchDelete">
          <el-icon><Delete /></el-icon>批量删除{{ selection.length ? `（${selection.length}）` : '' }}
        </el-button>
        <div class="toolbar-right">
          <el-tooltip content="刷新列表" placement="top">
            <el-button circle :icon="Refresh" @click="loadQuestions" />
          </el-tooltip>
        </div>
      </div>

      <el-table
        v-loading="loading"
        :data="questions"
        row-key="id"
        border
        @selection-change="onSelectionChange"
      >
        <el-table-column type="selection" width="45" align="center" />
        <el-table-column label="题干" min-width="260" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="stem-text">{{ row.stem }}</span>
          </template>
        </el-table-column>
        <el-table-column label="题型" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="questionTypeTag(row.type)" effect="plain">
              {{ row.typeName || questionTypeLabel(row.type) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="难度" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="difficultyTag(row.difficulty)" effect="plain">
              {{ difficultyLabel(row.difficulty) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="subjectName" label="科目" width="100" show-overflow-tooltip />
        <el-table-column prop="kpName" label="知识点" width="120" show-overflow-tooltip>
          <template #default="{ row }">
            {{ row.kpName || '-' }}
          </template>
        </el-table-column>
        <el-table-column label="分值" width="70" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.score ?? '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="使用次数" width="80" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.usedCount ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="source" label="来源" width="100" show-overflow-tooltip>
          <template #default="{ row }">
            <span>{{ sourceLabel(row.source) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="170" fixed="right" align="center">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openSimilar(row)">查重</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无题目，点击「新增题目」开始建设题库" :image-size="90" />
        </template>
      </el-table>

      <div class="table-pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handleSizeChange"
          @current-change="loadQuestions"
        />
      </div>
    </div>

    <!-- 新增 / 编辑题目 -->
    <el-dialog
      v-model="formVisible"
      :title="form.id ? '编辑题目' : '新增题目'"
      width="760px"
      top="6vh"
      class="question-dialog"
      :close-on-click-modal="false"
      @closed="onFormClosed"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="82px" v-loading="formLoading">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="科目" prop="subjectId">
              <el-select v-model="form.subjectId" placeholder="请选择科目" style="width: 100%" @change="handleFormSubjectChange">
                <el-option v-for="item in subjects" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="知识点" prop="kpId">
              <el-select
                v-model="form.kpId"
                placeholder="请选择知识点"
                clearable
                filterable
                :disabled="!form.subjectId"
                style="width: 100%"
              >
                <el-option v-for="item in formKps" :key="item.id" :label="item.name" :value="item.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="题型" prop="type">
              <el-select v-model="form.type" style="width: 100%">
                <el-option v-for="item in QUESTION_TYPES" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="难度" prop="difficulty">
              <el-select v-model="form.difficulty" style="width: 100%">
                <el-option v-for="item in DIFFICULTIES" :key="item.value" :label="item.label" :value="item.value" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="6">
            <el-form-item label="分值" prop="score">
              <el-input-number v-model="form.score" :min="0.5" :max="100" :step="0.5" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="题干" prop="stem">
          <el-input v-model="form.stem" type="textarea" :rows="3" maxlength="1000" show-word-limit placeholder="请输入完整题干，支持换行" />
        </el-form-item>

        <template v-if="isChoice">
          <el-form-item label="选项">
            <div class="option-editor">
              <div v-for="(option, index) in form.options" :key="option.key" class="option-row">
                <span class="option-badge">{{ option.key }}</span>
                <el-input v-model="option.text" :placeholder="`选项 ${option.key} 内容`" maxlength="300" />
                <el-button
                  v-if="form.options.length > 2"
                  link
                  type="danger"
                  :icon="Delete"
                  @click="removeOption(index)"
                />
              </div>
              <div class="option-actions">
                <el-button v-if="form.options.length < 6" link type="primary" :icon="Plus" @click="addOption">添加选项</el-button>
                <span class="muted small">单选 / 多选至少需要两个有效选项</span>
              </div>
            </div>
          </el-form-item>

          <el-form-item label="正确答案">
            <el-radio-group v-if="form.type === 'SINGLE'" v-model="form.answer" class="answer-group">
              <el-radio
                v-for="option in form.options"
                :key="option.key"
                :value="option.key"
                :disabled="!(option.text || '').trim()"
                border
              >
                {{ option.key }}
              </el-radio>
            </el-radio-group>
            <el-checkbox-group v-else v-model="multiAnswer" class="answer-group">
              <el-checkbox
                v-for="option in form.options"
                :key="option.key"
                :value="option.key"
                :disabled="!(option.text || '').trim()"
                border
              >
                {{ option.key }}
              </el-checkbox>
            </el-checkbox-group>
            <span v-if="!validOptionKeys.length" class="muted small answer-hint">填写选项内容后可设置答案</span>
          </el-form-item>
        </template>

        <template v-else-if="form.type === 'JUDGE'">
          <el-form-item label="正确答案">
            <el-radio-group v-model="form.answer">
              <el-radio value="A" border>正确</el-radio>
              <el-radio value="B" border>错误</el-radio>
            </el-radio-group>
          </el-form-item>
        </template>

        <template v-else>
          <el-form-item label="标准答案" prop="answer">
            <el-input
              v-model="form.answer"
              type="textarea"
              :rows="3"
              :placeholder="form.type === 'BLANK' ? '多个空可用分号或逗号分隔' : '请输入参考答案，用于人工阅卷对照'"
            />
          </el-form-item>
        </template>

        <el-form-item label="解析">
          <el-input v-model="form.analysis" type="textarea" :rows="3" placeholder="选填，解析将在试卷详情与学生报告中展示" />
        </el-form-item>
      </el-form>

      <template #footer>
        <div class="dialog-footer">
          <el-button :loading="similarLoading" @click="checkSimilarFromForm">
            <el-icon><Search /></el-icon>相似题检测
          </el-button>
          <div class="footer-right">
            <el-button @click="formVisible = false">取消</el-button>
            <el-button type="primary" :loading="formSubmitting" @click="submitForm">保存</el-button>
          </div>
        </div>
      </template>
    </el-dialog>

    <!-- Excel 导入 -->
    <el-dialog v-model="importVisible" title="Excel 导入题目" width="560px" :close-on-click-modal="false" @closed="resetImport">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="导入说明"
        description="支持 .xlsx / .xls 文件，表头需包含题型、题干、选项、答案、解析等列；系统会逐行校验并返回导入结果。"
        class="alert-inline"
      />
      <el-upload
        ref="uploadRef"
        v-model:file-list="fileList"
        drag
        :auto-upload="false"
        :limit="1"
        accept=".xlsx,.xls"
        :on-exceed="handleExceed"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">将 Excel 文件拖到此处，或<em>点击选择文件</em></div>
        <template #tip>
          <div class="el-upload__tip">单次仅支持一个文件，大小不超过 10MB</div>
        </template>
      </el-upload>

      <div v-if="importResult" class="import-result">
        <div class="import-summary">
          <el-tag type="success" effect="plain">成功 {{ importResult.success ?? 0 }} 条</el-tag>
          <el-tag type="danger" effect="plain">失败 {{ importResult.failed ?? 0 }} 条</el-tag>
        </div>
        <ul v-if="importResult.messages && importResult.messages.length" class="import-messages">
          <li v-for="(message, index) in importResult.messages" :key="index">{{ message }}</li>
        </ul>
        <div v-else class="muted small">暂无错误信息</div>
      </div>

      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
        <el-button type="primary" :loading="importing" :disabled="!fileList.length" @click="submitImport">开始导入</el-button>
      </template>
    </el-dialog>

    <!-- AI 命题 -->
    <el-dialog v-model="aiVisible" title="AI 命题" width="880px" top="5vh" :close-on-click-modal="false" @closed="resetAi">
      <div class="ai-layout">
        <el-form :model="aiForm" label-width="76px" class="ai-form">
          <el-form-item label="科目" required>
            <el-select v-model="aiForm.subjectId" placeholder="请选择科目" style="width: 100%" @change="handleAiSubjectChange">
              <el-option v-for="item in subjects" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="知识点">
            <el-select
              v-model="aiForm.kpId"
              placeholder="可选，默认不限"
              clearable
              filterable
              :disabled="!aiForm.subjectId"
              style="width: 100%"
            >
              <el-option v-for="item in aiKps" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="题型" required>
            <el-select v-model="aiForm.type" style="width: 100%">
              <el-option v-for="item in QUESTION_TYPES" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="数量" required>
            <el-input-number v-model="aiForm.count" :min="1" :max="20" style="width: 100%" controls-position="right" />
          </el-form-item>
          <el-form-item label="难度" required>
            <el-select v-model="aiForm.difficulty" style="width: 100%">
              <el-option v-for="item in DIFFICULTIES" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="分值" required>
            <el-input-number v-model="aiForm.score" :min="0.5" :max="100" :step="0.5" style="width: 100%" controls-position="right" />
          </el-form-item>
          <el-form-item label-width="0">
            <el-button type="primary" :loading="aiGenerating" style="width: 100%" @click="generateAi">
              <el-icon><MagicStick /></el-icon>{{ aiGenerating ? '生成中…' : '生成题目' }}
            </el-button>
          </el-form-item>
        </el-form>

        <div class="ai-result">
          <el-alert
            v-if="aiFallback"
            class="alert-inline"
            type="warning"
            :closable="false"
            show-icon
            title="当前由本地规则引擎生成，建议教师复核后使用"
          />
          <div v-if="aiItems.length" class="ai-result-head">
            <div class="gap-8">
              <span class="card-title">生成结果</span>
              <span class="muted small">共 {{ aiItems.length }} 道，已选 {{ aiCheckedCount }} 道</span>
            </div>
            <div class="gap-8">
              <el-checkbox v-model="aiAllChecked" @change="toggleAiAll">全选</el-checkbox>
              <el-button size="small" type="primary" :loading="aiSaving" :disabled="!aiCheckedCount" @click="saveAiItems">
                保存入库（{{ aiCheckedCount }}）
              </el-button>
            </div>
          </div>
          <div v-if="aiItems.length" class="ai-items">
            <label v-for="(item, index) in aiItems" :key="index" class="ai-item" :class="{ checked: item._checked }">
              <el-checkbox v-model="item._checked" class="ai-check" />
              <div class="ai-item-body">
                <div class="ai-item-head">
                  <el-tag size="small" effect="plain" :type="questionTypeTag(item.type)">
                    {{ item.typeName || questionTypeLabel(item.type) }}
                  </el-tag>
                  <el-tag size="small" type="info" effect="plain">{{ difficultyLabel(item.difficulty) }}</el-tag>
                  <span class="muted small">{{ item.score }} 分</span>
                  <span v-if="item.kpName" class="muted small">{{ item.kpName }}</span>
                </div>
                <div class="ai-stem">{{ item.stem }}</div>
                <div v-if="normalizeDisplayOptions(item).length" class="ai-options">
                  <div v-for="option in normalizeDisplayOptions(item)" :key="option.key" class="ai-option">
                    <span class="option-badge">{{ option.key }}</span>
                    <span>{{ option.text }}</span>
                  </div>
                </div>
                <div class="ai-meta"><span class="answer-label">答案</span>{{ item.answer || '-' }}</div>
                <div v-if="item.analysis" class="ai-meta"><span class="answer-label">解析</span>{{ item.analysis }}</div>
              </div>
            </label>
          </div>
          <el-empty
            v-else
            :description="aiGenerating ? '正在生成题目，请稍候…' : '设置条件后点击「生成题目」'"
            :image-size="80"
          />
        </div>
      </div>

      <template #footer>
        <el-button @click="aiVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 相似题抽屉 -->
    <el-drawer v-model="similarVisible" title="相似题检测" size="640px">
      <div class="similar-head">
        <div class="answer-label">检测题干</div>
        <div class="answer-block">{{ similarStem }}</div>
        <div class="muted small" style="margin-top: 8px">相似度基于题干文本向量计算，数值越高越可能重复，建议高于 0.85 的题目人工复核。</div>
      </div>
      <el-table v-loading="similarLoading" :data="similarList" border>
        <el-table-column label="相似题目" min-width="260" show-overflow-tooltip>
          <template #default="{ row }">{{ row.stem }}</template>
        </el-table-column>
        <el-table-column label="相似度" width="180">
          <template #default="{ row }">
            <div class="similar-rate">
              <el-progress
                :percentage="Math.round((Number(row.score) || 0) * 100)"
                :stroke-width="8"
                :color="similarColor(row.score)"
                :show-text="false"
              />
              <span class="num small">{{ Math.round((Number(row.score) || 0) * 100) }}%</span>
            </div>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="未检测到相似题目" :image-size="80" />
        </template>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Delete, Search, Refresh, Upload, Download, MagicStick, UploadFilled } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import {
  fetchQuestions,
  createQuestion,
  updateQuestion,
  deleteQuestion,
  batchDeleteQuestions,
  importQuestions,
  exportQuestions,
  aiGenerateQuestions,
  aiSaveQuestions,
  findSimilarQuestions
} from '@/api/question'
import { fetchSubjects, fetchKnowledgePoints } from '@/api/subject'
import {
  QUESTION_TYPES,
  DIFFICULTIES,
  difficultyLabel,
  difficultyTag,
  questionTypeLabel,
  questionTypeTag,
  shortId
} from '@/utils/format'
import { downloadBlobResponse } from '@/utils/download'

const SOURCES = ['手动录入', 'Excel导入', 'AI生成', '系统预置']

const subjects = ref([])
const filterKps = ref([])
const formKps = ref([])
const aiKps = ref([])

const filters = reactive({
  subjectId: null,
  type: '',
  difficulty: null,
  kpId: null,
  keyword: '',
  source: ''
})

const questions = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const selection = ref([])
const exporting = ref(false)

/* 表单 */
const formVisible = ref(false)
const formLoading = ref(false)
const formSubmitting = ref(false)
const formRef = ref(null)
const multiAnswer = ref([])
const blankForm = () => ({
  id: null,
  subjectId: null,
  kpId: null,
  type: 'SINGLE',
  stem: '',
  options: defaultOptions(),
  answer: '',
  analysis: '',
  difficulty: 3,
  score: 5
})
const form = ref(blankForm())

function defaultOptions() {
  return ['A', 'B', 'C', 'D'].map((key) => ({ key, text: '' }))
}

// 题目来源在界面显示为中文，数据库中仍保存英文枚举
const SOURCE_LABELS = { MANUAL: '手工录入', IMPORT: '批量导入', AI: '模型生成' }

function sourceLabel(source) {
  if (!source) return '-'
  return SOURCE_LABELS[source] || source
}

const isChoice = computed(() => form.value.type === 'SINGLE' || form.value.type === 'MULTI')

const validOptionKeys = computed(() => {
  return form.value.options.filter((item) => (item.text || '').trim() !== '').map((item) => item.key)
})

const formRules = {
  subjectId: [{ required: true, message: '请选择科目', trigger: 'change' }],
  type: [{ required: true, message: '请选择题型', trigger: 'change' }],
  stem: [
    { required: true, message: '请输入题干', trigger: 'blur' },
    { min: 4, message: '题干至少 4 个字符', trigger: 'blur' }
  ],
  score: [{ required: true, message: '请设置分值', trigger: 'change' }]
}

function normalizeOptions(options, type) {
  if (type === 'JUDGE') {
    return [
      { key: 'A', text: '正确' },
      { key: 'B', text: '错误' }
    ]
  }
  if (Array.isArray(options) && options.length) {
    return options.map((option, index) => ({
      key: option.key || String.fromCharCode(65 + index),
      text: option.text ?? option.content ?? ''
    }))
  }
  return defaultOptions()
}

function syncJudgeOptions() {
  if (form.value.type === 'JUDGE') {
    form.value.options = [
      { key: 'A', text: '正确' },
      { key: 'B', text: '错误' }
    ]
    if (form.value.answer !== 'A' && form.value.answer !== 'B') {
      form.value.answer = 'A'
    }
  }
}

watch(
  () => form.value.type,
  (type) => {
    if (type === 'JUDGE') {
      syncJudgeOptions()
      multiAnswer.value = []
      return
    }
    if (type === 'SINGLE' || type === 'MULTI') {
      const hasJudgeOptions =
        form.value.options.length === 2 &&
        form.value.options[0]?.text === '正确' &&
        form.value.options[1]?.text === '错误'
      if (form.value.options.length < 2 || hasJudgeOptions) {
        form.value.options = defaultOptions()
        form.value.answer = ''
        multiAnswer.value = []
      }
    } else {
      multiAnswer.value = []
    }
    if (type === 'SINGLE' && form.value.answer && form.value.answer.includes(',')) {
      form.value.answer = form.value.answer.split(',')[0]
    }
  }
)

function handleSubjectChange() {
  filters.kpId = null
  if (filters.subjectId) {
    loadKps(filters.subjectId, filterKps)
  } else {
    filterKps.value = []
  }
}

async function loadKps(subjectId, target) {
  if (!subjectId) {
    target.value = []
    return
  }
  try {
    const data = await fetchKnowledgePoints(subjectId)
    target.value = Array.isArray(data) ? data : []
  } catch (e) {
    target.value = []
  }
}

function handleFormSubjectChange() {
  form.value.kpId = null
  loadKps(form.value.subjectId, formKps)
}

async function loadSubjects() {
  try {
    const data = await fetchSubjects()
    subjects.value = Array.isArray(data) ? data : []
  } catch (e) {
    subjects.value = []
  }
}

async function loadQuestions() {
  loading.value = true
  try {
    const params = {
      page: page.value,
      size: size.value
    }
    if (filters.subjectId) params.subjectId = filters.subjectId
    if (filters.type) params.type = filters.type
    if (filters.difficulty) params.difficulty = filters.difficulty
    if (filters.kpId) params.kpId = filters.kpId
    if (filters.keyword) params.keyword = filters.keyword.trim()
    if (filters.source) params.source = filters.source

    const data = await fetchQuestions(params)
    questions.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total) || 0
  } catch (e) {
    questions.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadQuestions()
}

function handleReset() {
  filters.subjectId = null
  filters.type = ''
  filters.difficulty = null
  filters.kpId = null
  filters.keyword = ''
  filters.source = ''
  filterKps.value = []
  page.value = 1
  loadQuestions()
}

function handleSizeChange() {
  page.value = 1
  loadQuestions()
}

function onSelectionChange(rows) {
  selection.value = rows
}

function openCreate() {
  form.value = blankForm()
  multiAnswer.value = []
  formKps.value = []
  if (filters.subjectId) {
    form.value.subjectId = filters.subjectId
    loadKps(filters.subjectId, formKps)
  }
  formVisible.value = true
}

function openEdit(row) {
  form.value = {
    id: row.id,
    subjectId: row.subjectId,
    kpId: row.kpId,
    type: row.type,
    stem: row.stem || '',
    options: normalizeOptions(row.options, row.type),
    answer: row.answer || '',
    analysis: row.analysis || '',
    difficulty: row.difficulty ?? 3,
    score: row.score ?? 5
  }
  if (row.type === 'MULTI') {
    multiAnswer.value = String(row.answer || '')
      .split(/[,，\s]+/)
      .filter(Boolean)
  } else {
    multiAnswer.value = []
  }
  formKps.value = []
  if (row.subjectId) loadKps(row.subjectId, formKps)
  syncJudgeOptions()
  formVisible.value = true
}

function addOption() {
  const index = form.value.options.length
  form.value.options.push({ key: String.fromCharCode(65 + index), text: '' })
}

function removeOption(index) {
  const option = form.value.options[index]
  form.value.options.splice(index, 1)
  form.value.options.forEach((item, i) => {
    item.key = String.fromCharCode(65 + i)
  })
  if (form.value.answer === option.key) form.value.answer = ''
  multiAnswer.value = multiAnswer.value.filter((key) => key !== option.key)
}

function onFormClosed() {
  form.value = blankForm()
  multiAnswer.value = []
  formKps.value = []
  if (formRef.value) formRef.value.clearValidate()
}

function buildOptionsPayload() {
  return form.value.options
    .filter((item) => (item.text || '').trim() !== '')
    .map((item) => ({ key: item.key, text: item.text.trim() }))
}

async function submitForm() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }

  const type = form.value.type
  const payload = {
    subjectId: form.value.subjectId,
    kpId: form.value.kpId || null,
    type,
    stem: form.value.stem.trim(),
    options: [],
    answer: '',
    analysis: form.value.analysis ? form.value.analysis.trim() : '',
    difficulty: form.value.difficulty,
    score: form.value.score
  }

  if (type === 'SINGLE' || type === 'MULTI') {
    const options = buildOptionsPayload()
    if (options.length < 2) {
      ElMessage.warning('选择题至少需要两个有效选项')
      return
    }
    const answerValue = type === 'MULTI' ? [...multiAnswer.value].sort().join(',') : form.value.answer
    if (!answerValue) {
      ElMessage.warning('请设置正确答案')
      return
    }
    const keys = options.map((item) => item.key)
    const answerKeys = answerValue.split(',')
    if (answerKeys.some((key) => !keys.includes(key))) {
      ElMessage.warning('正确答案包含已被删除的选项，请重新设置')
      return
    }
    if (type === 'MULTI' && answerKeys.length < 2) {
      ElMessage.warning('多选题请至少选择两个正确答案')
      return
    }
    payload.options = options
    payload.answer = answerValue
  } else if (type === 'JUDGE') {
    if (!form.value.answer) {
      ElMessage.warning('请选择正确答案')
      return
    }
    payload.options = [
      { key: 'A', text: '正确' },
      { key: 'B', text: '错误' }
    ]
    payload.answer = form.value.answer
  } else {
    if (!form.value.answer || !form.value.answer.trim()) {
      ElMessage.warning('请填写标准答案')
      return
    }
    payload.answer = form.value.answer.trim()
  }

  formSubmitting.value = true
  try {
    if (form.value.id) {
      await updateQuestion(form.value.id, payload)
      ElMessage.success('题目已更新')
    } else {
      await createQuestion(payload)
      ElMessage.success('题目已新增')
    }
    formVisible.value = false
    loadQuestions()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    formSubmitting.value = false
  }
}

function handleDelete(row) {
  ElMessageBox.confirm('删除后该题目将从题库移除，且无法恢复。确认删除？', '删除题目', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await deleteQuestion(row.id)
      ElMessage.success('题目已删除')
      if (questions.value.length === 1 && page.value > 1) page.value -= 1
      loadQuestions()
    })
    .catch(() => {})
}

function handleBatchDelete() {
  if (!selection.value.length) return
  ElMessageBox.confirm(`确认删除选中的 ${selection.value.length} 道题目？`, '批量删除', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await batchDeleteQuestions(selection.value.map((item) => item.id))
      ElMessage.success('批量删除成功')
      selection.value = []
      loadQuestions()
    })
    .catch(() => {})
}

/* Excel 导入 */
const importVisible = ref(false)
const importResult = ref(null)
const importing = ref(false)
const fileList = ref([])
const uploadRef = ref(null)

function openImport() {
  importVisible.value = true
}

function resetImport() {
  fileList.value = []
  importResult.value = null
  importing.value = false
}

function handleExceed() {
  ElMessage.warning('单次只能导入一个文件，请先移除已选文件')
}

async function submitImport() {
  if (!fileList.value.length) {
    ElMessage.warning('请先选择 Excel 文件')
    return
  }
  const raw = fileList.value[0]?.raw
  if (!raw) {
    ElMessage.warning('文件读取失败，请重新选择')
    return
  }
  importing.value = true
  try {
    const data = await importQuestions(raw)
    importResult.value = {
      success: data?.success ?? 0,
      failed: data?.failed ?? 0,
      messages: Array.isArray(data?.messages) ? data.messages : []
    }
    if ((data?.success ?? 0) > 0) {
      ElMessage.success(`成功导入 ${data.success} 道题目`)
      loadQuestions()
    }
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    importing.value = false
  }
}

async function handleExport() {
  exporting.value = true
  try {
    const response = await exportQuestions(filters.subjectId || undefined)
    await downloadBlobResponse(response, `题库导出_${Date.now()}.xlsx`)
    ElMessage.success('导出成功')
  } catch (e) {
    ElMessage.error(e?.message || '导出失败')
  } finally {
    exporting.value = false
  }
}

/* AI 命题 */
const aiVisible = ref(false)
const aiGenerating = ref(false)
const aiSaving = ref(false)
const aiFallback = ref(false)
const aiModel = ref('')
const aiItems = ref([])
const aiAllChecked = ref(false)
const aiForm = reactive({
  subjectId: null,
  kpId: null,
  type: 'SINGLE',
  count: 5,
  difficulty: 3,
  score: 5
})

const aiCheckedCount = computed(() => aiItems.value.filter((item) => item._checked).length)

function openAi() {
  aiVisible.value = true
  if (!aiForm.subjectId && filters.subjectId) {
    aiForm.subjectId = filters.subjectId
    loadKps(aiForm.subjectId, aiKps)
  }
}

function resetAi() {
  aiItems.value = []
  aiFallback.value = false
  aiModel.value = ''
  aiAllChecked.value = false
}

function handleAiSubjectChange() {
  aiForm.kpId = null
  loadKps(aiForm.subjectId, aiKps)
}

function normalizeDisplayOptions(item) {
  if (!Array.isArray(item.options)) return []
  return item.options.filter((option) => option && option.text)
}

async function generateAi() {
  if (!aiForm.subjectId) {
    ElMessage.warning('请先选择科目')
    return
  }
  aiGenerating.value = true
  try {
    const data = await aiGenerateQuestions({
      subjectId: aiForm.subjectId,
      kpId: aiForm.kpId || null,
      type: aiForm.type,
      count: aiForm.count,
      difficulty: aiForm.difficulty,
      score: aiForm.score
    })
    const items = Array.isArray(data?.items) ? data.items : []
    aiItems.value = items.map((item) => ({
      ...item,
      type: item.type || aiForm.type,
      difficulty: item.difficulty ?? aiForm.difficulty,
      score: item.score ?? aiForm.score,
      options: Array.isArray(item.options) ? item.options : [],
      _checked: true
    }))
    aiFallback.value = Boolean(data?.fallback)
    aiModel.value = data?.model || ''
    aiAllChecked.value = aiItems.value.length > 0
    if (!items.length) ElMessage.warning('未生成题目，请调整条件后重试')
  } catch (e) {
    aiItems.value = []
  } finally {
    aiGenerating.value = false
  }
}

function toggleAiAll(value) {
  aiItems.value.forEach((item) => {
    item._checked = Boolean(value)
  })
}

async function saveAiItems() {
  const checked = aiItems.value.filter((item) => item._checked)
  if (!checked.length) {
    ElMessage.warning('请先勾选要保存的题目')
    return
  }
  if (!aiForm.subjectId) {
    ElMessage.warning('请选择科目')
    return
  }
  aiSaving.value = true
  try {
    const items = checked.map((item) => ({
      type: item.type,
      stem: item.stem,
      options: Array.isArray(item.options) ? item.options : [],
      answer: item.answer,
      analysis: item.analysis || '',
      difficulty: item.difficulty ?? aiForm.difficulty,
      score: item.score ?? aiForm.score,
      kpName: item.kpName || ''
    }))
    const data = await aiSaveQuestions({
      subjectId: aiForm.subjectId,
      kpId: aiForm.kpId || null,
      items
    })
    ElMessage.success(`已保存 ${data?.saved ?? items.length} 道题目`)
    aiVisible.value = false
    resetAi()
    loadQuestions()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    aiSaving.value = false
  }
}

/* 相似题 */
const similarVisible = ref(false)
const similarLoading = ref(false)
const similarList = ref([])
const similarStem = ref('')

async function openSimilar(row) {
  similarStem.value = row.stem || ''
  similarList.value = []
  similarVisible.value = true
  await runSimilar({ stem: row.stem, subjectId: row.subjectId })
}

async function runSimilar(payload) {
  similarLoading.value = true
  try {
    const data = await findSimilarQuestions(payload)
    similarList.value = Array.isArray(data) ? data.filter((item) => item.id) : []
  } catch (e) {
    similarList.value = []
  } finally {
    similarLoading.value = false
  }
}

async function checkSimilarFromForm() {
  const stem = (form.value.stem || '').trim()
  if (stem.length < 4) {
    ElMessage.warning('请先填写题干内容再检测')
    return
  }
  similarStem.value = stem
  similarList.value = []
  similarVisible.value = true
  await runSimilar({ stem, subjectId: form.value.subjectId })
}

function similarColor(score) {
  const n = Number(score) || 0
  if (n >= 0.85) return '#f56c6c'
  if (n >= 0.7) return '#f59e0b'
  return '#1f6feb'
}

onMounted(async () => {
  await loadSubjects()
  loadQuestions()
})
</script>

<style scoped>
.stem-text {
  color: var(--text-main);
}

.filter-bar :deep(.el-form-item__label) {
  font-size: 12px;
  color: var(--text-muted);
}

.option-editor {
  width: 100%;
}

.option-actions {
  display: flex;
  align-items: center;
  gap: 12px;
}

.answer-group {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.answer-hint {
  margin-left: 12px;
}

.answer-group :deep(.el-radio),
.answer-group :deep(.el-checkbox) {
  margin-right: 0;
}

.dialog-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.footer-right {
  display: flex;
  gap: 10px;
}

.import-result {
  margin-top: 18px;
  border-top: 1px dashed #e6eaf1;
  padding-top: 14px;
}

.import-summary {
  display: flex;
  gap: 10px;
  margin-bottom: 10px;
}

.import-messages {
  margin: 0;
  padding-left: 18px;
  max-height: 180px;
  overflow-y: auto;
  color: #b26a00;
  font-size: 12px;
  line-height: 1.9;
}

.ai-layout {
  display: grid;
  grid-template-columns: 300px minmax(0, 1fr);
  gap: 20px;
  min-height: 420px;
}

.ai-form {
  border-right: 1px solid #eef1f6;
  padding-right: 20px;
}

.ai-result {
  min-width: 0;
  max-height: 62vh;
  overflow-y: auto;
  padding-right: 4px;
}

.ai-result-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 12px;
  gap: 12px;
}

.ai-items {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.ai-item {
  display: flex;
  gap: 10px;
  padding: 12px 14px;
  border: 1px solid #e6eaf1;
  border-radius: 6px;
  cursor: pointer;
  background: #fff;
}

.ai-item.checked {
  border-color: #c9dcf9;
  background: #fbfdff;
}

.ai-check {
  margin-top: 2px;
}

.ai-item-body {
  flex: 1;
  min-width: 0;
}

.ai-item-head {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 8px;
}

.ai-stem {
  font-size: 13px;
  line-height: 1.7;
  color: var(--text-main);
  margin-bottom: 8px;
  white-space: pre-wrap;
}

.ai-options {
  display: flex;
  flex-direction: column;
  gap: 5px;
  margin-bottom: 8px;
}

.ai-option {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: 12px;
  color: var(--text-regular);
  line-height: 1.6;
}

.ai-option .option-badge {
  width: 20px;
  height: 20px;
  line-height: 20px;
  font-size: 11px;
}

.ai-meta {
  font-size: 12px;
  color: var(--text-regular);
  line-height: 1.7;
  margin-top: 4px;
}

.ai-meta .answer-label {
  display: inline-block;
  margin-right: 6px;
}

.similar-head {
  margin-bottom: 16px;
}

.similar-rate {
  display: flex;
  align-items: center;
  gap: 10px;
}

.similar-rate :deep(.el-progress) {
  flex: 1;
}

@media (max-width: 900px) {
  .ai-layout {
    grid-template-columns: 1fr;
  }
  .ai-form {
    border-right: none;
    border-bottom: 1px solid #eef1f6;
    padding-right: 0;
    padding-bottom: 10px;
  }
}
</style>
