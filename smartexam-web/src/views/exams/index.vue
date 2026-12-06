<template>
  <div class="page exams-page">
    <PageHeader title="考试管理" desc="发布考试、配置考试时间与防作弊策略，跟踪交卷进度">
      <template #actions>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新建考试
        </el-button>
      </template>
    </PageHeader>

    <div class="card-block">
      <div class="filter-bar">
        <el-form :inline="true" @submit.prevent>
          <el-form-item label="班级">
            <el-select v-model="filters.classId" placeholder="全部班级" clearable filterable style="width: 180px" @change="handleSearch">
              <el-option v-for="item in classes" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="状态">
            <el-select v-model="filters.status" placeholder="全部状态" clearable style="width: 130px" @change="handleSearch">
              <el-option v-for="item in statusOptions" :key="item.value" :label="item.label" :value="item.value" />
            </el-select>
          </el-form-item>
          <el-form-item label="关键词">
            <el-input v-model="filters.keyword" placeholder="考试名称" clearable style="width: 200px" @keyup.enter="handleSearch" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSearch">
              <el-icon><Search /></el-icon>查询
            </el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="exams" border>
        <el-table-column prop="title" label="考试名称" min-width="185" show-overflow-tooltip />
        <el-table-column prop="paperTitle" label="试卷" min-width="150" show-overflow-tooltip />
        <el-table-column prop="className" label="班级" width="130" show-overflow-tooltip />
        <el-table-column label="考试时间" width="170">
          <template #default="{ row }">
            <div class="time-cell">
              <span>{{ formatDateTime(row.startTime) }}</span>
              <span class="muted">{{ formatDateTime(row.endTime) }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="时长" width="80">
          <template #default="{ row }">{{ row.duration ? `${row.duration} 分钟` : '-' }}</template>
        </el-table-column>
        <el-table-column label="参考/已交" width="90" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.participants ?? 0 }} / {{ row.submitted ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="平均分" width="75" align="right">
          <template #default="{ row }">
            <span class="num">{{ formatScore(row.avgScore) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="85" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="examStatusTag(row.status, row.statusName)">
              {{ row.statusName || '-' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" @click="openRecords(row)">答卷</el-button>
            <el-button v-if="isDraft(row)" link type="success" @click="handlePublish(row)">发布</el-button>
            <el-dropdown v-else trigger="click" @command="(command) => handleCommand(command, row)">
              <el-button link type="primary" class="more-btn">
                更多<el-icon><ArrowDown /></el-icon>
              </el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="finish" :disabled="row.statusName === '已结束'">结束考试</el-dropdown-item>
                  <el-dropdown-item command="delete" divided>删除考试</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无考试，点击「新建考试」创建" :image-size="90" />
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
          @current-change="loadExams"
        />
      </div>
    </div>

    <!-- 新建 / 编辑考试 -->
    <el-dialog
      v-model="formVisible"
      :title="form.id ? '编辑考试' : '新建考试'"
      width="680px"
      :close-on-click-modal="false"
      @closed="onFormClosed"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="96px">
        <el-form-item label="选择试卷" prop="paperId">
          <el-select v-model="form.paperId" placeholder="请选择试卷" filterable style="width: 100%" @change="handlePaperChange">
            <el-option
              v-for="item in papers"
              :key="item.id"
              :label="`${item.title}（${item.totalScore ?? '-'} 分 / ${item.duration ?? '-'} 分钟）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="考试名称" prop="title">
          <el-input v-model="form.title" maxlength="80" placeholder="请输入考试名称" />
        </el-form-item>
        <el-form-item label="参考班级" prop="classId">
          <el-select v-model="form.classId" placeholder="请选择班级" filterable style="width: 100%">
            <el-option
              v-for="item in classes"
              :key="item.id"
              :label="`${item.name}（${item.studentCount ?? 0} 人）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="考试时间" prop="timeRange">
          <el-date-picker
            v-model="form.timeRange"
            type="datetimerange"
            range-separator="至"
            start-placeholder="开始时间"
            end-placeholder="结束时间"
            value-format="YYYY-MM-DD HH:mm:ss"
            format="YYYY-MM-DD HH:mm"
            style="width: 100%"
          />
        </el-form-item>
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="考试时长" prop="duration">
              <el-input-number v-model="form.duration" :min="5" :max="300" :step="5" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="切屏上限">
              <el-input-number v-model="form.switchLimit" :min="0" :max="99" controls-position="right" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>
        <el-form-item label="防作弊">
          <div class="anti-cheat">
            <el-switch v-model="form.limitCopy" active-text="禁止复制题目内容" />
            <div class="muted small">切屏次数达到上限后，系统将记录异常并可由监考教师处理；0 表示不限制。</div>
          </div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formSubmitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 答卷列表 -->
    <el-drawer v-model="recordsVisible" :title="`答卷记录 · ${currentExam?.title || ''}`" size="760px">
      <div class="records-head">
        <span>试卷：{{ currentExam?.paperTitle || '-' }}</span>
        <span>班级：{{ currentExam?.className || '-' }}</span>
        <span>参考：{{ currentExam?.participants ?? 0 }} 人</span>
        <span>已交：{{ currentExam?.submitted ?? 0 }} 人</span>
      </div>
      <el-table v-loading="recordsLoading" :data="records" border>
        <el-table-column prop="studentName" label="学生" width="110" show-overflow-tooltip />
        <el-table-column prop="studentNo" label="学号" width="140" show-overflow-tooltip />
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="recordStatusTag(row.status)">
              {{ row.statusName || recordStatusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="总分" width="80" align="right">
          <template #default="{ row }">
            <span class="num">{{ formatScore(row.totalScore) }}</span>
          </template>
        </el-table-column>
        <el-table-column label="交卷时间" width="165">
          <template #default="{ row }">{{ formatDateTime(row.submitTime) }}</template>
        </el-table-column>
        <el-table-column label="切屏" width="80" align="center">
          <template #default="{ row }">
            <el-tag v-if="Number(row.switchCount) > 0" size="small" type="warning" effect="plain">
              {{ row.switchCount }} 次
            </el-tag>
            <span v-else class="muted">0</span>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无考生答卷记录" :image-size="90" />
        </template>
      </el-table>
    </el-drawer>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search, ArrowDown } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import {
  fetchExams,
  fetchExam,
  createExam,
  updateExam,
  deleteExam,
  publishExam,
  finishExam,
  fetchExamRecords
} from '@/api/exam'
import { fetchPapers } from '@/api/paper'
import { fetchClasses } from '@/api/clazz'
import {
  examStatusTag,
  formatDateTime,
  formatScore,
  recordStatusLabel,
  recordStatusTag
} from '@/utils/format'

const statusOptions = [
  { value: 'DRAFT', label: '草稿' },
  { value: 'PUBLISHED', label: '已发布' },
  { value: 'ONGOING', label: '进行中' },
  { value: 'FINISHED', label: '已结束' }
]

const classes = ref([])
const papers = ref([])
const exams = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const loading = ref(false)
const filters = reactive({ classId: null, status: '', keyword: '' })

const formVisible = ref(false)
const formSubmitting = ref(false)
const formRef = ref(null)
const form = ref(blankForm())

const recordsVisible = ref(false)
const recordsLoading = ref(false)
const records = ref([])
const currentExam = ref(null)

const formRules = {
  paperId: [{ required: true, message: '请选择试卷', trigger: 'change' }],
  title: [{ required: true, message: '请输入考试名称', trigger: 'blur' }],
  classId: [{ required: true, message: '请选择参考班级', trigger: 'change' }],
  duration: [{ required: true, message: '请设置考试时长', trigger: 'change' }],
  timeRange: [{ required: true, message: '请选择考试时间范围', trigger: 'change' }]
}

function blankForm() {
  return {
    id: null,
    paperId: null,
    title: '',
    classId: null,
    timeRange: [],
    duration: 90,
    switchLimit: 5,
    limitCopy: true
  }
}

function isDraft(row) {
  return row.status === 'DRAFT' || row.statusName === '草稿'
}

async function loadExams() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (filters.classId) params.classId = filters.classId
    if (filters.status) params.status = filters.status
    if (filters.keyword) params.keyword = filters.keyword.trim()
    const data = await fetchExams(params)
    exams.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total) || 0
  } catch (e) {
    exams.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadExams()
}

function handleReset() {
  filters.classId = null
  filters.status = ''
  filters.keyword = ''
  page.value = 1
  loadExams()
}

function handleSizeChange() {
  page.value = 1
  loadExams()
}

async function loadOptions() {
  try {
    const [classData, paperData] = await Promise.all([fetchClasses(), fetchPapers({ page: 1, size: 100 })])
    classes.value = Array.isArray(classData) ? classData : []
    papers.value = Array.isArray(paperData?.records) ? paperData.records : []
  } catch (e) {
    classes.value = []
    papers.value = []
  }
}

function openCreate() {
  form.value = blankForm()
  if (filters.classId) form.value.classId = filters.classId
  formVisible.value = true
}

async function openEdit(row) {
  let detail = row
  try {
    const data = await fetchExam(row.id)
    if (data) detail = data
  } catch (e) {
    detail = row
  }
  form.value = {
    id: detail.id,
    paperId: detail.paperId,
    title: detail.title || '',
    classId: detail.classId,
    timeRange: detail.startTime && detail.endTime ? [detail.startTime, detail.endTime] : [],
    duration: detail.duration ?? 90,
    switchLimit: detail.antiCheat?.switchLimit ?? 5,
    limitCopy: detail.antiCheat?.limitCopy ?? true
  }
  formVisible.value = true
}

function onFormClosed() {
  form.value = blankForm()
  if (formRef.value) formRef.value.clearValidate()
}

function handlePaperChange(paperId) {
  const paper = papers.value.find((item) => item.id === paperId)
  if (!paper) return
  if (!form.value.title) form.value.title = paper.title || ''
  if (paper.duration) form.value.duration = paper.duration
}

async function submitForm() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  if (!Array.isArray(form.value.timeRange) || form.value.timeRange.length !== 2) {
    ElMessage.warning('请选择完整的考试时间范围')
    return
  }
  const payload = {
    paperId: form.value.paperId,
    title: form.value.title.trim(),
    classId: form.value.classId,
    startTime: form.value.timeRange[0],
    endTime: form.value.timeRange[1],
    duration: form.value.duration,
    antiCheat: {
      switchLimit: form.value.switchLimit,
      limitCopy: form.value.limitCopy
    }
  }
  formSubmitting.value = true
  try {
    if (form.value.id) {
      await updateExam(form.value.id, payload)
      ElMessage.success('考试已更新')
    } else {
      await createExam(payload)
      ElMessage.success('考试已创建，发布后学生方可参加')
    }
    formVisible.value = false
    loadExams()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    formSubmitting.value = false
  }
}

function handlePublish(row) {
  ElMessageBox.confirm(`发布考试「${row.title}」后，学生将在考试时间窗内看到该考试。确认发布？`, '发布考试', {
    type: 'info',
    confirmButtonText: '发布',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await publishExam(row.id)
      ElMessage.success('考试已发布')
      loadExams()
    })
    .catch(() => {})
}

function handleFinish(row) {
  ElMessageBox.confirm(
    `确认结束考试「${row.title}」？系统将自动批改客观题，未提交的考生将无法继续作答。`,
    '结束考试',
    { type: 'warning', confirmButtonText: '结束考试', cancelButtonText: '取消' }
  )
    .then(async () => {
      const data = await finishExam(row.id)
      ElMessage.success(`考试已结束，处理答卷 ${data?.records ?? 0} 份`)
      loadExams()
    })
    .catch(() => {})
}

async function openRecords(row) {
  currentExam.value = row
  recordsVisible.value = true
  recordsLoading.value = true
  records.value = []
  try {
    const data = await fetchExamRecords(row.id)
    records.value = Array.isArray(data) ? data : []
  } catch (e) {
    records.value = []
  } finally {
    recordsLoading.value = false
  }
}

function handleCommand(command, row) {
  if (command === 'finish') {
    handleFinish(row)
    return
  }
  if (command === 'delete') {
    ElMessageBox.confirm(`确认删除考试「${row.title}」？关联的答卷记录可能一并受影响。`, '删除考试', {
      type: 'warning',
      confirmButtonText: '删除',
      cancelButtonText: '取消'
    })
      .then(async () => {
        await deleteExam(row.id)
        ElMessage.success('考试已删除')
        if (exams.value.length === 1 && page.value > 1) page.value -= 1
        loadExams()
      })
      .catch(() => {})
  }
}

onMounted(async () => {
  await loadOptions()
  loadExams()
})
</script>

<style scoped>
.time-cell {
  display: flex;
  flex-direction: column;
  font-size: 12px;
  line-height: 1.6;
}

.anti-cheat {
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 100%;
  padding: 10px 12px;
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 6px;
}

.records-head {
  display: flex;
  flex-wrap: wrap;
  gap: 8px 22px;
  padding: 12px 14px;
  margin-bottom: 16px;
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 6px;
  font-size: 12px;
  color: var(--text-regular);
}

.more-btn {
  margin-left: 12px;
}
</style>
