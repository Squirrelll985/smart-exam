<template>
  <div class="page users-page">
    <PageHeader title="用户管理" desc="维护管理员、教师与学生账号，管理班级归属与登录状态">
      <template #actions>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>新增用户
        </el-button>
      </template>
    </PageHeader>

    <div class="card-block">
      <div class="role-tabs">
        <el-radio-group v-model="role" @change="handleRoleChange">
          <el-radio-button value="">全部</el-radio-button>
          <el-radio-button value="ADMIN">管理员</el-radio-button>
          <el-radio-button value="TEACHER">教师</el-radio-button>
          <el-radio-button value="STUDENT">学生</el-radio-button>
        </el-radio-group>
        <div class="role-search">
          <el-input
            v-model="keyword"
            placeholder="搜索用户名 / 姓名 / 手机号"
            clearable
            style="width: 240px"
            @keyup.enter="handleSearch"
            @clear="handleSearch"
          >
            <template #append>
              <el-button :icon="Search" @click="handleSearch" />
            </template>
          </el-input>
        </div>
      </div>

      <el-table v-loading="loading" :data="users" border>
        <el-table-column prop="username" label="用户名" width="130" show-overflow-tooltip />
        <el-table-column prop="realName" label="姓名" width="100" show-overflow-tooltip />
        <el-table-column label="角色" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="roleTag(row.role)">{{ roleLabel(row.role) }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="班级" min-width="140" show-overflow-tooltip>
          <template #default="{ row }">
            <span v-if="row.className">{{ row.className }}</span>
            <span v-else class="muted">未分配</span>
          </template>
        </el-table-column>
        <el-table-column prop="email" label="邮箱" min-width="180" show-overflow-tooltip>
          <template #default="{ row }">{{ row.email || '-' }}</template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain" :type="isEnabled(row.status) ? 'success' : 'info'">
              {{ isEnabled(row.status) ? '正常' : '禁用' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="最后登录" width="155">
          <template #default="{ row }">{{ formatDateTime(row.lastLogin) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="250" align="center" fixed="right" class-name="op-cell">
          <template #default="{ row }">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-button link type="primary" :disabled="row.role !== 'STUDENT'" @click="openAssign(row)">分配班级</el-button>
            <el-button link type="warning" @click="handleReset(row)">重置密码</el-button>
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无用户数据" :image-size="90" />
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
          @current-change="loadUsers"
        />
      </div>
    </div>

    <!-- 新增 / 编辑用户 -->
    <el-dialog
      v-model="formVisible"
      :title="form.id ? '编辑用户' : '新增用户'"
      width="560px"
      :close-on-click-modal="false"
      @closed="onFormClosed"
    >
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="86px">
        <el-row :gutter="16">
          <el-col :span="12">
            <el-form-item label="用户名" prop="username">
              <el-input v-model="form.username" :disabled="Boolean(form.id)" maxlength="30" placeholder="登录账号" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="姓名" prop="realName">
              <el-input v-model="form.realName" maxlength="20" placeholder="真实姓名" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="角色" prop="role">
              <el-select v-model="form.role" :disabled="Boolean(form.id)" style="width: 100%" @change="handleRoleFormChange">
                <el-option label="管理员" value="ADMIN" />
                <el-option label="教师" value="TEACHER" />
                <el-option label="学生" value="STUDENT" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="状态">
              <el-select v-model="form.status" style="width: 100%">
                <el-option label="正常" :value="1" />
                <el-option label="禁用" :value="0" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="邮箱" prop="email">
              <el-input v-model="form.email" maxlength="60" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="手机号" prop="phone">
              <el-input v-model="form.phone" maxlength="11" placeholder="选填" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="班级">
              <el-select
                v-model="form.classId"
                clearable
                filterable
                :disabled="form.role !== 'STUDENT'"
                placeholder="学生可选"
                style="width: 100%"
              >
                <el-option
                  v-for="item in classes"
                  :key="item.id"
                  :label="`${item.name}（${item.grade || ''}）`"
                  :value="item.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col v-if="!form.id" :span="12">
            <el-form-item label="初始密码" prop="password">
              <el-input v-model="form.password" type="password" show-password maxlength="32" placeholder="至少 6 位" />
            </el-form-item>
          </el-col>
        </el-row>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="formSubmitting" @click="submitForm">保存</el-button>
      </template>
    </el-dialog>

    <!-- 分配班级 -->
    <el-dialog v-model="assignVisible" title="分配班级" width="420px" :close-on-click-modal="false">
      <div class="assign-user">
        <span class="muted">用户：</span>
        <b>{{ assignRow?.realName }}</b>
        <span class="muted">（{{ assignRow?.username }}）</span>
      </div>
      <el-form label-width="70px">
        <el-form-item label="班级">
          <el-select v-model="assignClassId" clearable filterable placeholder="请选择班级" style="width: 100%">
            <el-option
              v-for="item in classes"
              :key="item.id"
              :label="`${item.name}（${item.studentCount ?? 0} 人）`"
              :value="item.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="assignVisible = false">取消</el-button>
        <el-button type="primary" :loading="assignSubmitting" @click="submitAssign">确定</el-button>
      </template>
    </el-dialog>

    <!-- 重置密码结果 -->
    <el-dialog v-model="passwordVisible" title="密码已重置" width="420px">
      <div class="pwd-result">
        <div class="muted small">请将新密码告知用户，并提醒其登录后及时修改。</div>
        <div class="pwd-value">
          <span class="num">{{ newPassword }}</span>
          <el-button size="small" @click="copyPassword">复制</el-button>
        </div>
        <div class="muted small">用户：{{ pwdUser }}</div>
      </div>
      <template #footer>
        <el-button type="primary" @click="passwordVisible = false">知道了</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus, Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import {
  fetchUsers,
  createUser,
  updateUser,
  deleteUser,
  resetPassword
} from '@/api/user'
import { fetchClasses } from '@/api/clazz'
import { formatDateTime, roleLabel } from '@/utils/format'

const users = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const role = ref('')
const keyword = ref('')
const loading = ref(false)
const classes = ref([])

const formVisible = ref(false)
const formSubmitting = ref(false)
const formRef = ref(null)
const form = ref(blankForm())

const assignVisible = ref(false)
const assignSubmitting = ref(false)
const assignRow = ref(null)
const assignClassId = ref(null)

const passwordVisible = ref(false)
const newPassword = ref('')
const pwdUser = ref('')

function blankForm() {
  return {
    id: null,
    username: '',
    realName: '',
    role: 'STUDENT',
    email: '',
    phone: '',
    password: '',
    status: 1,
    classId: null
  }
}

const formRules = {
  username: [
    { required: true, message: '请输入用户名', trigger: 'blur' },
    { min: 3, max: 30, message: '用户名长度为 3~30 位', trigger: 'blur' }
  ],
  realName: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  role: [{ required: true, message: '请选择角色', trigger: 'change' }],
  password: [
    { required: true, message: '请输入初始密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6~32 位', trigger: 'blur' }
  ],
  email: [{ type: 'email', message: '邮箱格式不正确', trigger: 'blur' }],
  phone: [{ pattern: /^1[3-9]\d{9}$/, message: '手机号格式不正确', trigger: 'blur' }]
}

function roleTag(value) {
  if (value === 'ADMIN') return 'primary'
  if (value === 'TEACHER') return 'success'
  return 'info'
}

function isEnabled(status) {
  return status === 1 || status === '1' || status === true || status === 'ACTIVE' || status === 'ENABLED' || status === '正常'
}

async function loadUsers() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (role.value) params.role = role.value
    if (keyword.value) params.keyword = keyword.value.trim()
    const data = await fetchUsers(params)
    users.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total) || 0
  } catch (e) {
    users.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

async function loadClasses() {
  try {
    const data = await fetchClasses()
    classes.value = Array.isArray(data) ? data : []
  } catch (e) {
    classes.value = []
  }
}

function handleSearch() {
  page.value = 1
  loadUsers()
}

function handleRoleChange() {
  page.value = 1
  loadUsers()
}

function handleSizeChange() {
  page.value = 1
  loadUsers()
}

function openCreate() {
  form.value = blankForm()
  formVisible.value = true
}

function openEdit(row) {
  form.value = {
    id: row.id,
    username: row.username,
    realName: row.realName || '',
    role: row.role,
    email: row.email || '',
    phone: row.phone || '',
    password: '',
    status: isEnabled(row.status) ? 1 : 0,
    classId: row.classId || null
  }
  formVisible.value = true
}

function handleRoleFormChange(value) {
  if (value !== 'STUDENT') form.value.classId = null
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
  formSubmitting.value = true
  try {
    if (form.value.id) {
      await updateUser(form.value.id, {
        realName: form.value.realName.trim(),
        email: form.value.email.trim(),
        phone: form.value.phone.trim(),
        status: form.value.status,
        classId: form.value.role === 'STUDENT' ? form.value.classId : null
      })
      ElMessage.success('用户信息已更新')
    } else {
      await createUser({
        username: form.value.username.trim(),
        realName: form.value.realName.trim(),
        role: form.value.role,
        email: form.value.email.trim(),
        phone: form.value.phone.trim(),
        password: form.value.password,
        classId: form.value.role === 'STUDENT' ? form.value.classId : null
      })
      ElMessage.success('用户已创建')
    }
    formVisible.value = false
    loadUsers()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    formSubmitting.value = false
  }
}

function openAssign(row) {
  assignRow.value = row
  assignClassId.value = row.classId || null
  assignVisible.value = true
}

async function submitAssign() {
  if (!assignRow.value) return
  const row = assignRow.value
  assignSubmitting.value = true
  try {
    await updateUser(row.id, {
      realName: row.realName,
      email: row.email,
      phone: row.phone,
      status: isEnabled(row.status) ? 1 : 0,
      classId: assignClassId.value || null
    })
    ElMessage.success('班级分配已更新')
    assignVisible.value = false
    loadUsers()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    assignSubmitting.value = false
  }
}

function handleReset(row) {
  ElMessageBox.confirm(`确认重置用户「${row.realName || row.username}」的密码？`, '重置密码', {
    type: 'warning',
    confirmButtonText: '重置',
    cancelButtonText: '取消'
  })
    .then(async () => {
      const data = await resetPassword(row.id)
      newPassword.value = data?.password || '123456'
      pwdUser.value = `${row.realName || ''}（${row.username}）`
      passwordVisible.value = true
    })
    .catch(() => {})
}

function copyPassword() {
  const text = newPassword.value
  if (navigator.clipboard && navigator.clipboard.writeText) {
    navigator.clipboard
      .writeText(text)
      .then(() => ElMessage.success('新密码已复制'))
      .catch(() => ElMessage.warning('复制失败，请手动记录'))
    return
  }
  ElMessage.info(`新密码：${text}`)
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除用户「${row.realName || row.username}」？删除后不可恢复。`, '删除用户', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await deleteUser(row.id)
      ElMessage.success('用户已删除')
      if (users.value.length === 1 && page.value > 1) page.value -= 1
      loadUsers()
    })
    .catch(() => {})
}

onMounted(async () => {
  await loadClasses()
  loadUsers()
})
</script>

<style scoped>
.role-tabs {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  padding: 16px 18px;
  border-bottom: 1px solid #eef1f6;
  flex-wrap: wrap;
}

.users-page :deep(.op-cell .cell) {
  white-space: nowrap;
}

.users-page :deep(.op-cell .el-button + .el-button) {
  margin-left: 9px;
}

.role-search {
  display: flex;
  align-items: center;
}

.assign-user {
  padding: 10px 12px;
  margin-bottom: 16px;
  background: #f8fafd;
  border: 1px solid #eef1f6;
  border-radius: 6px;
  font-size: 13px;
}

.pwd-result {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.pwd-value {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 16px;
  background: #f4f8ff;
  border: 1px solid #d9e6fb;
  border-radius: 6px;
}

.pwd-value .num {
  font-size: 20px;
  font-weight: 600;
  letter-spacing: 1px;
  color: var(--brand);
}
</style>
