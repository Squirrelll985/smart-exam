<template>
  <div class="layout">
    <aside class="sidebar" :class="{ 'is-collapsed': collapse }">
      <div class="brand" @click="$router.push('/dashboard')">
        <div class="brand-mark">智</div>
        <div v-show="!collapse" class="brand-text">
          <div class="brand-name">智考云</div>
          <div class="brand-sub">SmartExam Cloud</div>
        </div>
      </div>

      <el-scrollbar class="menu-scroll">
        <el-menu
          :default-active="activeMenu"
          :collapse="collapse"
          :collapse-transition="false"
          router
          background-color="#1d283a"
          text-color="#aab4c3"
          active-text-color="#ffffff"
          class="side-menu"
        >
          <template v-for="group in menuGroups" :key="group.title">
            <div v-if="!collapse" class="menu-group-label">{{ group.title }}</div>
            <el-menu-item v-for="item in group.items" :key="item.path" :index="item.path">
              <el-icon><component :is="item.icon" /></el-icon>
              <template #title>{{ item.label }}</template>
            </el-menu-item>
          </template>
        </el-menu>
      </el-scrollbar>

      <div v-show="!collapse" class="sidebar-foot">
        <span>v1.0.0</span>
        <span class="dot">·</span>
        <span>软件工程课程设计</span>
      </div>
    </aside>

    <div class="layout-main">
      <header class="topbar">
        <div class="topbar-left">
          <button class="collapse-btn" type="button" :title="collapse ? '展开菜单' : '收起菜单'" @click="collapse = !collapse">
            <el-icon><Expand v-if="collapse" /><Fold v-else /></el-icon>
          </button>
          <el-breadcrumb separator="/" class="crumb">
            <el-breadcrumb-item v-for="(item, index) in crumbs" :key="index" :to="item.path || undefined">
              {{ item.label }}
            </el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="topbar-right">
          <div v-if="userStore.isStudent" class="exam-hint" title="点击前往我的考试" @click="$router.push('/my-exams')">
            <span class="exam-hint-label">当前考试</span>
            <span class="exam-hint-value">{{ activeExamTitle }}</span>
          </div>
          <div class="clock num">{{ clock }}</div>
          <el-tag size="small" effect="plain" class="role-tag">{{ userStore.roleName }}</el-tag>
          <el-dropdown trigger="click" @command="handleCommand">
            <div class="user-trigger">
              <span class="avatar">{{ userStore.avatarText }}</span>
              <span class="user-name">{{ userStore.realName || '未登录' }}</span>
              <el-icon class="caret"><ArrowDown /></el-icon>
            </div>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="password">
                  <el-icon><Lock /></el-icon>修改密码
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>
                  <el-icon><SwitchButton /></el-icon>退出登录
                </el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view />
      </main>
    </div>

    <el-dialog v-model="pwdVisible" title="修改密码" width="440px" :close-on-click-modal="false" @closed="resetPwdForm">
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
        <el-form-item label="原密码" prop="oldPassword">
          <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
        </el-form-item>
        <el-form-item label="新密码" prop="newPassword">
          <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="至少 6 位字符" />
        </el-form-item>
        <el-form-item label="确认密码" prop="confirmPassword">
          <el-input v-model="pwdForm.confirmPassword" type="password" show-password placeholder="请再次输入新密码" />
        </el-form-item>
      </el-form>
      <div class="pwd-tip">修改成功后建议重新登录，以保证所有页面使用新的登录凭证。</div>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdSubmitting" @click="submitPassword">确认修改</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useUserStore } from '@/stores/user'
import { changePassword } from '@/api/auth'
import { fetchStudentExams } from '@/api/exam'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const collapse = ref(false)
const clock = ref('')
const activeExamTitle = ref('暂无进行中的考试')
let timer = null

const allMenuGroups = [
  {
    title: '总览',
    items: [
      { path: '/dashboard', label: '工作台', icon: 'Odometer', roles: ['ADMIN', 'TEACHER', 'STUDENT'] },
      { path: '/ai-assistant', label: '智能助手', icon: 'ChatDotRound', roles: ['ADMIN', 'TEACHER', 'STUDENT'] }
    ]
  },
  {
    title: '教学管理',
    items: [
      { path: '/questions', label: '题库管理', icon: 'Document', roles: ['ADMIN', 'TEACHER'] },
      { path: '/papers', label: '试卷管理', icon: 'Files', roles: ['ADMIN', 'TEACHER'] },
      { path: '/exams', label: '考试管理', icon: 'Calendar', roles: ['ADMIN', 'TEACHER'] },
      { path: '/grading', label: '阅卷中心', icon: 'EditPen', roles: ['ADMIN', 'TEACHER'] },
      { path: '/analysis', label: '成绩分析', icon: 'DataAnalysis', roles: ['ADMIN', 'TEACHER'] }
    ]
  },
  {
    title: '学习中心',
    items: [
      { path: '/my-exams', label: '我的考试', icon: 'Notebook', roles: ['STUDENT'] },
      { path: '/my-scores', label: '我的成绩', icon: 'Trophy', roles: ['STUDENT'] }
    ]
  },
  {
    title: '系统管理',
    items: [
      { path: '/users', label: '用户管理', icon: 'User', roles: ['ADMIN'] },
      { path: '/classes', label: '班级管理', icon: 'School', roles: ['ADMIN'] },
      { path: '/subjects', label: '科目与知识点', icon: 'Collection', roles: ['ADMIN'] },
      { path: '/notices', label: '公告管理', icon: 'Bell', roles: ['ADMIN'] },
      { path: '/logs', label: '操作日志', icon: 'Tickets', roles: ['ADMIN'] }
    ]
  }
]

const menuGroups = computed(() => {
  return allMenuGroups
    .map((group) => ({
      title: group.title,
      items: group.items.filter((item) => item.roles.includes(userStore.role))
    }))
    .filter((group) => group.items.length > 0)
})

const activeMenu = computed(() => {
  if (route.path.startsWith('/exam/')) return '/my-exams'
  return route.path
})

const crumbs = computed(() => {
  const title = route.meta.title || ''
  const group = route.meta.group || ''
  if (!title || route.path === '/dashboard') {
    return [{ label: title || '工作台' }]
  }
  const list = [{ label: '首页', path: '/dashboard' }]
  if (group) list.push({ label: group })
  list.push({ label: title })
  return list
})

function updateClock() {
  const now = new Date()
  const pad = (v) => String(v).padStart(2, '0')
  const week = ['日', '一', '二', '三', '四', '五', '六'][now.getDay()]
  clock.value = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} 周${week} ${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
}

async function loadActiveExam() {
  if (!userStore.isStudent) return
  try {
    const list = await fetchStudentExams()
    const items = Array.isArray(list) ? list : []
    const active =
      items.find((item) => item.recordStatus === 'IN_PROGRESS') ||
      items.find((item) => item.canStart && item.statusName === '进行中')
    activeExamTitle.value = active ? active.title : '暂无进行中的考试'
  } catch (e) {
    activeExamTitle.value = '暂无进行中的考试'
  }
}

/* 修改密码 */
const pwdVisible = ref(false)
const pwdSubmitting = ref(false)
const pwdFormRef = ref(null)
const pwdForm = ref({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度为 6~32 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入新密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== pwdForm.value.newPassword) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

function resetPwdForm() {
  pwdForm.value = { oldPassword: '', newPassword: '', confirmPassword: '' }
  if (pwdFormRef.value) pwdFormRef.value.clearValidate()
}

async function submitPassword() {
  if (!pwdFormRef.value) return
  try {
    await pwdFormRef.value.validate()
  } catch (e) {
    return
  }
  pwdSubmitting.value = true
  try {
    await changePassword({
      oldPassword: pwdForm.value.oldPassword,
      newPassword: pwdForm.value.newPassword
    })
    ElMessage.success('密码修改成功')
    pwdVisible.value = false
  } catch (e) {
    /* 错误提示已由拦截器处理 */
  } finally {
    pwdSubmitting.value = false
  }
}

function handleCommand(command) {
  if (command === 'password') {
    pwdVisible.value = true
    return
  }
  if (command === 'logout') {
    ElMessageBox.confirm('确认退出当前账号？', '退出登录', {
      type: 'warning',
      confirmButtonText: '退出',
      cancelButtonText: '取消'
    })
      .then(() => {
        userStore.logout()
        router.replace('/login')
      })
      .catch(() => {})
  }
}

onMounted(() => {
  updateClock()
  timer = setInterval(updateClock, 1000)
  loadActiveExam()
})

onBeforeUnmount(() => {
  if (timer) clearInterval(timer)
})
</script>

<style scoped>
.layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
  background: var(--page-bg);
}

.sidebar {
  display: flex;
  flex-direction: column;
  width: 220px;
  flex: none;
  background: #1d283a;
  transition: width 0.2s ease;
  overflow: hidden;
}

.sidebar.is-collapsed {
  width: 64px;
}

.brand {
  display: flex;
  align-items: center;
  gap: 10px;
  height: 64px;
  padding: 0 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.06);
  cursor: pointer;
  flex: none;
}

.brand-mark {
  width: 32px;
  height: 32px;
  flex: none;
  border-radius: 7px;
  background: #1f6feb;
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  letter-spacing: 0;
}

.brand-text {
  overflow: hidden;
  white-space: nowrap;
}

.brand-name {
  color: #fff;
  font-size: 16px;
  font-weight: 600;
  letter-spacing: 1px;
  line-height: 1.2;
}

.brand-sub {
  color: #7f8b9e;
  font-size: 10px;
  letter-spacing: 0.6px;
  margin-top: 2px;
}

.menu-scroll {
  flex: 1;
  overflow: hidden;
}

.side-menu {
  border-right: none;
  padding-top: 6px;
}

.menu-group-label {
  padding: 14px 20px 6px;
  color: #64718a;
  font-size: 11px;
  letter-spacing: 0.5px;
}

.sidebar-foot {
  flex: none;
  padding: 14px 16px;
  border-top: 1px solid rgba(255, 255, 255, 0.06);
  color: #6b7789;
  font-size: 11px;
  white-space: nowrap;
  overflow: hidden;
}

.sidebar-foot .dot {
  margin: 0 5px;
}

.sidebar :deep(.el-menu-item) {
  height: 42px;
  line-height: 42px;
  margin: 2px 8px;
  border-radius: 6px;
  font-size: 13px;
}

.sidebar :deep(.el-menu-item:hover) {
  background: #26334a !important;
  color: #fff !important;
}

.sidebar :deep(.el-menu-item.is-active) {
  background: #1f6feb !important;
  color: #fff !important;
}

.sidebar :deep(.el-menu--collapse) {
  width: 64px;
}

.sidebar :deep(.el-menu--collapse .el-menu-item) {
  margin: 2px 8px;
  padding: 0 12px !important;
}

.layout-main {
  display: flex;
  flex-direction: column;
  flex: 1;
  min-width: 0;
  overflow: hidden;
}

.topbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  height: 56px;
  flex: none;
  padding: 0 20px;
  background: #fff;
  border-bottom: 1px solid #e6eaf1;
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 14px;
  min-width: 0;
}

.collapse-btn {
  width: 30px;
  height: 30px;
  border: none;
  background: transparent;
  border-radius: 5px;
  color: #5b6472;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 17px;
}

.collapse-btn:hover {
  background: #f1f4f9;
  color: var(--brand);
}

.crumb {
  font-size: 12px;
  white-space: nowrap;
}

.topbar-right {
  display: flex;
  align-items: center;
  gap: 16px;
}

.exam-hint {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 4px 10px;
  background: #f4f8ff;
  border: 1px solid #e0ebfc;
  border-radius: 20px;
  cursor: pointer;
  max-width: 320px;
}

.exam-hint-label {
  color: var(--text-muted);
  font-size: 11px;
  flex: none;
}

.exam-hint-value {
  color: var(--brand);
  font-size: 12px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.clock {
  color: #6b7280;
  font-size: 12px;
}

.role-tag {
  color: var(--brand);
  border-color: #c9dcf9;
  background: #f4f8ff;
}

.user-trigger {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  padding: 4px 6px;
  border-radius: 6px;
  outline: none;
}

.user-trigger:hover {
  background: #f5f7fa;
}

.avatar {
  width: 28px;
  height: 28px;
  border-radius: 50%;
  background: #e8f0fe;
  color: var(--brand);
  font-size: 12px;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.user-name {
  font-size: 13px;
  color: var(--text-main);
  max-width: 120px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.caret {
  color: #9aa4b2;
  font-size: 12px;
}

.content {
  flex: 1;
  overflow-y: auto;
  padding: 20px;
}

.pwd-tip {
  color: var(--text-muted);
  font-size: 12px;
  line-height: 1.6;
  padding-left: 90px;
}

@media (max-width: 1200px) {
  .clock {
    display: none;
  }
  .exam-hint {
    display: none;
  }
}
</style>
