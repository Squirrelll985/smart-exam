<template>
  <div class="login-page">
    <section class="brand-panel">
      <div class="brand-top">
        <div class="logo-row">
          <div class="logo-mark">智</div>
          <div>
            <div class="logo-name">智考云</div>
            <div class="logo-en">SmartExam Cloud</div>
          </div>
        </div>
        <h1>融合大语言模型的<br />在线考试系统</h1>
        <p class="brand-desc">
          面向高校教务场景的一体化考试平台，覆盖题库建设、智能组卷、在线作答、阅卷评分与成绩分析全流程。
        </p>
        <div class="feature-list">
          <div class="feature-item">
            <el-icon class="feature-icon"><Document /></el-icon>
            <div>
              <div class="feature-title">全题型题库与智能命题</div>
              <div class="feature-desc">支持单选、多选、判断、填空与简答，可结合大模型辅助生成与查重。</div>
            </div>
          </div>
          <div class="feature-item">
            <el-icon class="feature-icon"><Monitor /></el-icon>
            <div>
              <div class="feature-title">稳定可靠的在线作答</div>
              <div class="feature-desc">倒计时、自动保存、切屏监控与断点续答，保障考试过程可控。</div>
            </div>
          </div>
          <div class="feature-item">
            <el-icon class="feature-icon"><DataAnalysis /></el-icon>
            <div>
              <div class="feature-title">数据驱动的教学反馈</div>
              <div class="feature-desc">成绩分布、题目区分度与知识点掌握度分析，辅助教学改进。</div>
            </div>
          </div>
        </div>
      </div>
      <div class="brand-foot">
        <span>智考云在线考试系统</span>
        <span class="sep">|</span>
        <span>软件工程课程设计</span>
      </div>
    </section>

    <section class="login-panel">
      <div class="login-card">
        <div class="login-head">
          <h2>账号登录</h2>
          <p>请使用教务系统分配的账号登录</p>
        </div>

        <el-form ref="formRef" :model="form" :rules="rules" label-position="top" size="large" @submit.prevent>
          <el-form-item label="账号" prop="username">
            <el-input v-model="form.username" placeholder="请输入账号" :prefix-icon="User" autocomplete="username" clearable />
          </el-form-item>
          <el-form-item label="密码" prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              :prefix-icon="Lock"
              show-password
              autocomplete="current-password"
              @keyup.enter="handleLogin"
            />
          </el-form-item>
          <div class="login-extra">
            <el-checkbox v-model="remember">记住账号</el-checkbox>
            <span class="help-text">忘记密码请联系教务管理员</span>
          </div>
          <el-button type="primary" class="login-btn" :loading="loading" @click="handleLogin">
            {{ loading ? '正在登录…' : '登 录' }}
          </el-button>
        </el-form>

        <div class="demo-block">
          <div class="demo-title">演示账号</div>
          <div class="demo-list">
            <button v-for="account in demoAccounts" :key="account.username" type="button" class="demo-item" @click="fillAccount(account)">
              <span class="demo-role">{{ account.role }}</span>
              <span class="demo-account">{{ account.username }} / {{ account.password }}</span>
            </button>
          </div>
        </div>
      </div>
      <div class="login-foot">© 2026 智考云 · 在线考试系统</div>
    </section>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { User, Lock } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const formRef = ref(null)
const loading = ref(false)
const remember = ref(true)
const form = ref({ username: '', password: '' })

const rules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

const demoAccounts = [
  { role: '管理员', username: 'admin', password: '' },
  { role: '教师', username: 'teacher01', password: '' },
  { role: '学生', username: 'stu20230101', password: '' }
]

function fillAccount(account) {
  form.value.username = account.username
  form.value.password = account.password
  ElMessage.success(`已填入${account.role}演示账号`)
}

async function handleLogin() {
  if (loading.value || !formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  loading.value = true
  try {
    await userStore.login({
      username: form.value.username.trim(),
      password: form.value.password
    })
    if (remember.value) {
      localStorage.setItem('smartexam_last_username', form.value.username.trim())
    } else {
      localStorage.removeItem('smartexam_last_username')
    }
    ElMessage.success(`欢迎回来，${userStore.realName || userStore.user?.username || ''}`)
    const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    router.replace(redirect && redirect !== '/login' ? redirect : '/dashboard')
  } catch (e) {
    /* 错误提示已由响应拦截器统一处理 */
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  const last = localStorage.getItem('smartexam_last_username')
  if (last) form.value.username = last
})
</script>

<style scoped>
.login-page {
  display: flex;
  min-height: 100vh;
  background: #fff;
}

.brand-panel {
  position: relative;
  display: flex;
  flex-direction: column;
  justify-content: space-between;
  width: 54%;
  max-width: 760px;
  padding: 56px 64px 32px;
  background: #1d283a;
  color: #fff;
  overflow: hidden;
}

.brand-panel::after {
  content: '';
  position: absolute;
  top: 0;
  right: 0;
  width: 4px;
  height: 100%;
  background: #1f6feb;
}

.logo-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.logo-mark {
  width: 40px;
  height: 40px;
  border-radius: 9px;
  background: #1f6feb;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  font-weight: 600;
}

.logo-name {
  font-size: 18px;
  font-weight: 600;
  letter-spacing: 2px;
}

.logo-en {
  font-size: 10px;
  color: #7f8b9e;
  letter-spacing: 1.2px;
  margin-top: 2px;
}

.brand-panel h1 {
  margin: 56px 0 18px;
  font-size: 34px;
  line-height: 1.45;
  font-weight: 600;
  letter-spacing: 1px;
}

.brand-desc {
  margin: 0;
  max-width: 460px;
  color: #9aa6b8;
  font-size: 13px;
  line-height: 1.9;
}

.feature-list {
  margin-top: 44px;
  display: flex;
  flex-direction: column;
  gap: 24px;
  max-width: 470px;
}

.feature-item {
  display: flex;
  gap: 14px;
  align-items: flex-start;
}

.feature-icon {
  flex: none;
  width: 34px;
  height: 34px;
  border: 1px solid rgba(255, 255, 255, 0.14);
  border-radius: 7px;
  color: #6fa5f5;
  font-size: 16px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: rgba(31, 111, 235, 0.1);
}

.feature-title {
  font-size: 13px;
  font-weight: 600;
  color: #e5eaf2;
  margin-bottom: 5px;
}

.feature-desc {
  font-size: 12px;
  color: #8391a6;
  line-height: 1.75;
}

.brand-foot {
  color: #66738a;
  font-size: 11px;
  letter-spacing: 0.4px;
}

.brand-foot .sep {
  margin: 0 8px;
}

.login-panel {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 40px 24px;
  background: #f7f9fc;
}

.login-card {
  width: 100%;
  max-width: 400px;
  background: #fff;
  border: 1px solid #e6eaf1;
  border-radius: 10px;
  box-shadow: 0 6px 24px rgba(16, 24, 40, 0.05);
  padding: 34px 36px 28px;
}

.login-head h2 {
  margin: 0;
  font-size: 22px;
  font-weight: 600;
  color: #1f2937;
}

.login-head p {
  margin: 8px 0 26px;
  color: #8a94a6;
  font-size: 12px;
}

.login-extra {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin: 2px 0 20px;
}

.help-text {
  font-size: 12px;
  color: #9aa4b2;
}

.login-btn {
  width: 100%;
  height: 42px;
  font-size: 14px;
  letter-spacing: 4px;
}

.demo-block {
  margin-top: 26px;
  padding-top: 18px;
  border-top: 1px dashed #e6eaf1;
}

.demo-title {
  font-size: 11px;
  color: #9aa4b2;
  margin-bottom: 10px;
  letter-spacing: 0.5px;
}

.demo-list {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.demo-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 5px 8px;
  border: none;
  border-radius: 5px;
  background: transparent;
  cursor: pointer;
  text-align: left;
  font-family: inherit;
  font-size: 11px;
  color: #6b7280;
}

.demo-item:hover {
  background: #f4f8ff;
}

.demo-role {
  flex: none;
  width: 46px;
  color: #1f6feb;
}

.demo-account {
  font-variant-numeric: tabular-nums;
}

.login-foot {
  margin-top: 26px;
  color: #a3acba;
  font-size: 11px;
}

@media (max-width: 960px) {
  .brand-panel {
    display: none;
  }
  .login-panel {
    width: 100%;
  }
}
</style>
