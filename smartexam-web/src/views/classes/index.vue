<template>
  <div class="page classes-page">
    <PageHeader title="班级管理" desc="维护教学班级、班主任与班级成员">
      <template #actions>
        <el-button :icon="Refresh" :loading="loading" @click="loadClasses">刷新</el-button>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新增班级
        </el-button>
      </template>
    </PageHeader>

    <div class="card-block">
      <el-table v-loading="loading" :data="classes" border>
        <el-table-column prop="name" label="班级名称" min-width="200" show-overflow-tooltip />
        <el-table-column prop="grade" label="年级" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.grade || '-' }}</template>
        </el-table-column>
        <el-table-column prop="major" label="专业" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.major || '-' }}</template>
        </el-table-column>
        <el-table-column label="班主任" width="140" show-overflow-tooltip>
          <template #default="{ row }">{{ row.teacherName || '-' }}</template>
        </el-table-column>
        <el-table-column label="学生人数" width="110" align="right">
          <template #default="{ row }">
            <span class="num">{{ row.studentCount ?? 0 }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="230" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" @click="openMembers(row)">成员管理</el-button>
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无班级，点击「新增班级」创建" :image-size="90" />
        </template>
      </el-table>
    </div>

    <!-- 新增 / 编辑班级 -->
    <el-dialog
      v-model="formVisible"
      :title="form.id ? '编辑班级' : '新增班级'"
      width="520px"
      :close-on-click-modal="false"
      @closed="onFormClosed"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="80px">
        <el-form-item label="班级名称" prop="name">
          <el-input v-model="form.name" maxlength="50" placeholder="例如：计算机科学与技术 2023-1 班" />
        </el-form-item>
        <el-form-item label="年级" prop="grade">
          <el-input v-model="form.grade" maxlength="20" placeholder="例如：2023 级" />
        </el-form-item>
        <el-form-item label="专业" prop="major">
          <el-input v-model="form.major" maxlength="50" placeholder="例如：计算机科学与技术" />
        </el-form-item>
        <el-form-item label="班主任">
          <el-select v-model="form.teacherId" clearable filterable placeholder="请选择教师" style="width: 100%">
            <el-option
              v-for="item in teachers"
              :key="item.id"
              :label="`${item.realName || item.username}（${item.username}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formSubmitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 成员管理 -->
    <el-drawer v-model="membersVisible" :title="`班级成员 · ${currentClass?.name || ''}`" size="680px">
      <div class="members-head">
        <div class="muted small">
          共 {{ members.length }} 名学生
          <span v-if="currentClass?.teacherName"> · 班主任 {{ currentClass.teacherName }}</span>
        </div>
        <el-button type="primary" size="small" @click="openAddStudents">
          <el-icon><Plus /></el-icon>添加学生
        </el-button>
      </div>
      <el-table v-loading="membersLoading" :data="members" border>
        <el-table-column prop="realName" label="姓名" width="110" show-overflow-tooltip />
        <el-table-column prop="username" label="学号 / 用户名" min-width="150" show-overflow-tooltip />
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column prop="phone" label="手机号" width="130">
          <template #default="{ row }">{{ row.phone || '-' }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="center">
          <template #default="{ row }">
            <el-button link type="danger" @click="handleRemoveMember(row)">移除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="该班级暂无学生" :image-size="80" />
        </template>
      </el-table>
    </el-drawer>

    <!-- 添加学生 -->
    <el-dialog v-model="addVisible" title="添加学生" width="520px" :close-on-click-modal="false">
      <el-form label-width="80px">
        <el-form-item label="选择学生">
          <el-select
            v-model="selectedStudentIds"
            multiple
            filterable
            collapse-tags
            collapse-tags-tooltip
            placeholder="可按姓名或学号搜索"
            style="width: 100%"
          >
            <el-option
              v-for="item in availableStudents"
              :key="item.id"
              :label="`${item.realName || item.username}（${item.username}）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <div class="muted small">已在本班的学生不会重复出现在列表中。</div>
      <template #footer>
        <el-button @click="addVisible = false">取消</el-button>
        <el-button type="primary" :loading="adding" :disabled="!selectedStudentIds.length" @click="submitAddStudents">
          确定添加
        </el-button>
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
  fetchClasses,
  createClass,
  updateClass,
  deleteClass,
  fetchClassStudents,
  addClassStudents,
  removeClassStudent
} from '@/api/clazz'
import { fetchUserOptions } from '@/api/user'

const classes = ref([])
const loading = ref(false)
const teachers = ref([])
const studentOptions = ref([])

const formVisible = ref(false)
const formSubmitting = ref(false)
const formRef = ref(null)
const form = ref(blankForm())

const membersVisible = ref(false)
const membersLoading = ref(false)
const members = ref([])
const currentClass = ref(null)

const addVisible = ref(false)
const adding = ref(false)
const selectedStudentIds = ref([])

const formRules = {
  name: [{ required: true, message: '请输入班级名称', trigger: 'blur' }],
  grade: [{ required: true, message: '请输入年级', trigger: 'blur' }]
}

function blankForm() {
  return { id: null, name: '', grade: '', major: '', teacherId: null }
}

const existingMemberIds = computed(() => members.value.map((item) => item.id))
const availableStudents = computed(() =>
  studentOptions.value.filter((item) => !existingMemberIds.value.includes(item.id))
)

async function loadClasses() {
  loading.value = true
  try {
    const data = await fetchClasses()
    classes.value = Array.isArray(data) ? data : []
  } catch (e) {
    classes.value = []
  } finally {
    loading.value = false
  }
}

async function loadUserOptions() {
  try {
    const [teacherData, studentData] = await Promise.all([
      fetchUserOptions('TEACHER'),
      fetchUserOptions('STUDENT')
    ])
    teachers.value = Array.isArray(teacherData) ? teacherData : []
    studentOptions.value = Array.isArray(studentData) ? studentData : []
  } catch (e) {
    teachers.value = []
    studentOptions.value = []
  }
}

function openCreate() {
  form.value = blankForm()
  formVisible.value = true
}

function openEdit(row) {
  form.value = {
    id: row.id,
    name: row.name || '',
    grade: row.grade || '',
    major: row.major || '',
    teacherId: row.teacherId || null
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
  const payload = {
    name: form.value.name.trim(),
    grade: form.value.grade.trim(),
    major: form.value.major.trim(),
    teacherId: form.value.teacherId || null
  }
  formSubmitting.value = true
  try {
    if (form.value.id) {
      await updateClass(form.value.id, payload)
      ElMessage.success('班级信息已更新')
    } else {
      await createClass(payload)
      ElMessage.success('班级已创建')
    }
    formVisible.value = false
    loadClasses()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    formSubmitting.value = false
  }
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除班级「${row.name}」？班级下的学生将变为未分配状态。`, '删除班级', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await deleteClass(row.id)
      ElMessage.success('班级已删除')
      loadClasses()
    })
    .catch(() => {})
}

async function openMembers(row) {
  currentClass.value = row
  membersVisible.value = true
  await loadMembers(row.id)
}

async function loadMembers(classId) {
  membersLoading.value = true
  try {
    const data = await fetchClassStudents(classId)
    members.value = Array.isArray(data) ? data : []
  } catch (e) {
    members.value = []
  } finally {
    membersLoading.value = false
  }
}

function openAddStudents() {
  selectedStudentIds.value = []
  addVisible.value = true
}

async function submitAddStudents() {
  if (!currentClass.value || !selectedStudentIds.value.length) return
  adding.value = true
  try {
    await addClassStudents(currentClass.value.id, selectedStudentIds.value)
    ElMessage.success('学生已加入班级')
    addVisible.value = false
    await loadMembers(currentClass.value.id)
    loadClasses()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    adding.value = false
  }
}

function handleRemoveMember(row) {
  ElMessageBox.confirm(`确认将「${row.realName || row.username}」移出班级？`, '移除学生', {
    type: 'warning',
    confirmButtonText: '移除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await removeClassStudent(currentClass.value.id, row.id)
      ElMessage.success('学生已移出班级')
      await loadMembers(currentClass.value.id)
      loadClasses()
    })
    .catch(() => {})
}

onMounted(async () => {
  await loadUserOptions()
  loadClasses()
})
</script>

<style scoped>
.members-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
}
</style>
