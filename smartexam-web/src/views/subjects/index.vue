<template>
  <div class="page subjects-page">
    <PageHeader title="科目与知识点" desc="维护课程科目及其知识点体系，知识点权重用于组卷与掌握度分析">
      <template #actions>
        <el-button :icon="Refresh" :loading="subjectLoading" @click="loadSubjects">刷新</el-button>
      </template>
    </PageHeader>

    <div class="subject-layout">
      <div class="card-block subject-panel">
        <div class="card-head">
          <span class="card-title">科目列表</span>
          <span class="card-sub">{{ subjects.length }} 个</span>
        </div>
        <div v-loading="subjectLoading" class="subject-list">
          <button
            v-for="item in subjects"
            :key="item.id"
            type="button"
            class="subject-item"
            :class="{ active: item.id === currentSubjectId }"
            @click="selectSubject(item)"
          >
            <div class="subject-main">
              <div class="subject-name">{{ item.name }}</div>
              <div class="subject-code">{{ item.code || '-' }}</div>
            </div>
            <span class="subject-count num">{{ item.questionCount ?? 0 }}</span>
          </button>
          <el-empty v-if="!subjects.length && !subjectLoading" description="暂无科目数据" :image-size="80" />
        </div>
      </div>

      <div class="card-block point-panel">
        <div class="card-head">
          <div>
            <span class="card-title">{{ currentSubject ? `${currentSubject.name} · 知识点` : '知识点' }}</span>
            <span v-if="currentSubject" class="card-sub">{{ points.length }} 个知识点</span>
          </div>
          <el-button type="primary" size="small" :disabled="!currentSubjectId" @click="openCreate">
            <el-icon><Plus /></el-icon>新增知识点
          </el-button>
        </div>

        <div v-if="!currentSubjectId" class="card-body">
          <el-empty description="请从左侧选择科目后维护知识点" :image-size="100" />
        </div>
        <template v-else>
          <el-table v-loading="pointLoading" :data="points" border>
            <el-table-column prop="name" label="知识点名称" min-width="180" show-overflow-tooltip />
            <el-table-column label="父级知识点" min-width="160" show-overflow-tooltip>
              <template #default="{ row }">{{ parentName(row.parentId) }}</template>
            </el-table-column>
            <el-table-column label="权重" width="120" align="right">
              <template #default="{ row }">
                <span class="num">{{ row.weight ?? '-' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="题目数" width="100" align="right">
              <template #default="{ row }">
                <span class="num">{{ row.questionCount ?? 0 }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="140" align="center">
              <template #default="{ row }">
                <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
              </template>
            </el-table-column>
            <template #empty>
              <el-empty description="该科目暂无知识点，点击「新增知识点」添加" :image-size="80" />
            </template>
          </el-table>
        </template>
      </div>
    </div>

    <el-dialog
      v-model="formVisible"
      :title="form.id ? '编辑知识点' : '新增知识点'"
      width="480px"
      :close-on-click-modal="false"
      @closed="onFormClosed"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="92px">
        <el-form-item label="知识点名称" prop="name">
          <el-input v-model="form.name" maxlength="50" placeholder="例如：二叉树的遍历" />
        </el-form-item>
        <el-form-item label="父级知识点">
          <el-select v-model="form.parentId" clearable filterable placeholder="不选则为一级知识点" style="width: 100%">
            <el-option
              v-for="item in parentOptions"
              :key="item.id"
              :label="item.name"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="权重">
          <el-input-number
            v-model="form.weight"
            :min="0"
            :max="1"
            :step="0.05"
            :precision="2"
            controls-position="right"
            style="width: 160px"
          />
          <span class="muted small" style="margin-left: 10px">取值 0~1，用于掌握度加权</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formSubmitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Refresh } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import {
  fetchSubjects,
  fetchKnowledgePoints,
  createKnowledgePoint,
  updateKnowledgePoint,
  deleteKnowledgePoint
} from '@/api/subject'

const subjects = ref([])
const currentSubjectId = ref(null)
const subjectLoading = ref(false)
const points = ref([])
const pointLoading = ref(false)

const formVisible = ref(false)
const formSubmitting = ref(false)
const formRef = ref(null)
const form = ref(blankForm())

const currentSubject = computed(() => subjects.value.find((item) => item.id === currentSubjectId.value) || null)
const parentOptions = computed(() => points.value.filter((item) => item.id !== form.value.id))

const formRules = {
  name: [{ required: true, message: '请输入知识点名称', trigger: 'blur' }]
}

function blankForm() {
  return { id: null, name: '', parentId: null, weight: 0.5 }
}

function parentName(parentId) {
  if (!parentId) return '一级知识点'
  const parent = points.value.find((item) => item.id === parentId)
  return parent ? parent.name : '-'
}

async function loadSubjects() {
  subjectLoading.value = true
  try {
    const data = await fetchSubjects()
    subjects.value = Array.isArray(data) ? data : []
    if (subjects.value.length) {
      const exists = subjects.value.some((item) => item.id === currentSubjectId.value)
      if (!exists) {
        currentSubjectId.value = subjects.value[0].id
      }
      loadPoints()
    } else {
      currentSubjectId.value = null
      points.value = []
    }
  } catch (e) {
    subjects.value = []
    points.value = []
  } finally {
    subjectLoading.value = false
  }
}

async function loadPoints() {
  if (!currentSubjectId.value) {
    points.value = []
    return
  }
  pointLoading.value = true
  try {
    const data = await fetchKnowledgePoints(currentSubjectId.value)
    points.value = Array.isArray(data) ? data : []
  } catch (e) {
    points.value = []
  } finally {
    pointLoading.value = false
  }
}

function selectSubject(item) {
  if (item.id === currentSubjectId.value) return
  currentSubjectId.value = item.id
  loadPoints()
}

function openCreate() {
  form.value = blankForm()
  formVisible.value = true
}

function openEdit(row) {
  form.value = {
    id: row.id,
    name: row.name || '',
    parentId: row.parentId || null,
    weight: row.weight === null || row.weight === undefined ? 0.5 : Number(row.weight)
  }
  formVisible.value = true
}

function onFormClosed() {
  form.value = blankForm()
  if (formRef.value) formRef.value.clearValidate()
}

async function submitForm() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  if (!currentSubjectId.value) return
  const payload = {
    name: form.value.name.trim(),
    parentId: form.value.parentId || null,
    weight: form.value.weight
  }
  formSubmitting.value = true
  try {
    if (form.value.id) {
      await updateKnowledgePoint(form.value.id, payload)
      ElMessage.success('知识点已更新')
    } else {
      await createKnowledgePoint(currentSubjectId.value, payload)
      ElMessage.success('知识点已新增')
    }
    formVisible.value = false
    loadPoints()
    loadSubjects()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    formSubmitting.value = false
  }
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除知识点「${row.name}」？关联题目的知识点标记可能失效。`, '删除知识点', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await deleteKnowledgePoint(row.id)
      ElMessage.success('知识点已删除')
      loadPoints()
      loadSubjects()
    })
    .catch(() => {})
}

onMounted(loadSubjects)
</script>

<style scoped>
.subject-layout {
  display: grid;
  grid-template-columns: 280px minmax(0, 1fr);
  gap: 16px;
  align-items: start;
}

.subject-panel {
  display: flex;
  flex-direction: column;
  max-height: calc(100vh - 200px);
}

.subject-list {
  overflow-y: auto;
  padding: 6px 0;
}

.subject-item {
  display: flex;
  align-items: center;
  gap: 12px;
  width: 100%;
  padding: 12px 18px;
  border: none;
  border-left: 3px solid transparent;
  border-bottom: 1px solid #f4f6fa;
  background: transparent;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
}

.subject-item:hover {
  background: #f8fafd;
}

.subject-item.active {
  background: #f4f8ff;
  border-left-color: var(--brand);
}

.subject-main {
  flex: 1;
  min-width: 0;
}

.subject-name {
  font-size: 13px;
  color: var(--text-main);
  margin-bottom: 4px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.subject-item.active .subject-name {
  color: var(--brand);
  font-weight: 600;
}

.subject-code {
  font-size: 11px;
  color: var(--text-muted);
}

.subject-count {
  flex: none;
  min-width: 26px;
  padding: 2px 7px;
  border-radius: 10px;
  background: #f1f4f9;
  color: var(--text-muted);
  font-size: 11px;
  text-align: center;
}

.subject-item.active .subject-count {
  background: #e3eeff;
  color: var(--brand);
}

.point-panel {
  min-height: 420px;
}

@media (max-width: 1100px) {
  .subject-layout {
    grid-template-columns: 1fr;
  }
  .subject-panel {
    max-height: 320px;
  }
}
</style>
