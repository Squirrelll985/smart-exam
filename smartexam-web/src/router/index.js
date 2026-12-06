import { createRouter, createWebHistory } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '@/stores/user'

const Layout = () => import('@/layout/index.vue')

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/login/index.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: Layout,
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/dashboard/index.vue'),
        meta: { title: '工作台', group: '总览', roles: ['ADMIN', 'TEACHER', 'STUDENT'] }
      },
      {
        path: 'questions',
        name: 'Questions',
        component: () => import('@/views/questions/index.vue'),
        meta: { title: '题库管理', group: '教学管理', roles: ['ADMIN', 'TEACHER'] }
      },
      {
        path: 'papers',
        name: 'Papers',
        component: () => import('@/views/papers/index.vue'),
        meta: { title: '试卷管理', group: '教学管理', roles: ['ADMIN', 'TEACHER'] }
      },
      {
        path: 'exams',
        name: 'Exams',
        component: () => import('@/views/exams/index.vue'),
        meta: { title: '考试管理', group: '教学管理', roles: ['ADMIN', 'TEACHER'] }
      },
      {
        path: 'grading',
        name: 'Grading',
        component: () => import('@/views/grading/index.vue'),
        meta: { title: '阅卷中心', group: '教学管理', roles: ['ADMIN', 'TEACHER'] }
      },
      {
        path: 'analysis',
        name: 'Analysis',
        component: () => import('@/views/analysis/index.vue'),
        meta: { title: '成绩分析', group: '教学管理', roles: ['ADMIN', 'TEACHER'] }
      },
      {
        path: 'my-exams',
        name: 'MyExams',
        component: () => import('@/views/my-exams/index.vue'),
        meta: { title: '我的考试', group: '学习中心', roles: ['STUDENT'] }
      },
      {
        path: 'my-scores',
        name: 'MyScores',
        component: () => import('@/views/my-scores/index.vue'),
        meta: { title: '我的成绩', group: '学习中心', roles: ['STUDENT'] }
      },
      {
        path: 'ai-assistant',
        name: 'AiAssistant',
        component: () => import('@/views/ai-assistant/index.vue'),
        meta: { title: '智能助手', group: '智能服务', roles: ['ADMIN', 'TEACHER', 'STUDENT'] }
      },
      {
        path: 'users',
        name: 'Users',
        component: () => import('@/views/users/index.vue'),
        meta: { title: '用户管理', group: '系统管理', roles: ['ADMIN'] }
      },
      {
        path: 'classes',
        name: 'Classes',
        component: () => import('@/views/classes/index.vue'),
        meta: { title: '班级管理', group: '系统管理', roles: ['ADMIN'] }
      },
      {
        path: 'subjects',
        name: 'Subjects',
        component: () => import('@/views/subjects/index.vue'),
        meta: { title: '科目与知识点', group: '系统管理', roles: ['ADMIN'] }
      },
      {
        path: 'notices',
        name: 'Notices',
        component: () => import('@/views/notices/index.vue'),
        meta: { title: '公告管理', group: '系统管理', roles: ['ADMIN'] }
      },
      {
        path: 'logs',
        name: 'Logs',
        component: () => import('@/views/logs/index.vue'),
        meta: { title: '操作日志', group: '系统管理', roles: ['ADMIN'] }
      }
    ]
  },
  {
    path: '/exam/:examId',
    name: 'ExamTaking',
    component: () => import('@/views/exam-taking/index.vue'),
    meta: { title: '在线答题', roles: ['STUDENT'] }
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/dashboard'
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach(async (to) => {
  const userStore = useUserStore()

  if (to.meta.public) {
    if (userStore.token && to.path === '/login') {
      return '/dashboard'
    }
    return true
  }

  if (!userStore.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }

  if (!userStore.user) {
    try {
      await userStore.fetchMe()
    } catch (e) {
      userStore.logout()
      return { path: '/login', query: { redirect: to.fullPath } }
    }
  }

  const roles = to.meta.roles
  if (Array.isArray(roles) && roles.length > 0 && !roles.includes(userStore.role)) {
    ElMessage.error('当前账号无权访问该页面')
    return '/dashboard'
  }

  return true
})

router.afterEach((to) => {
  const base = '智考云'
  document.title = to.meta.title ? `${to.meta.title} · ${base}` : base
})

export default router
