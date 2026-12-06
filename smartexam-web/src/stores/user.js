import { defineStore } from 'pinia'
import { login as loginApi, getMe } from '@/api/auth'
import { TOKEN_KEY, USER_KEY } from '@/utils/request'
import { ROLE_LABELS } from '@/utils/format'

function readCachedUser() {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? JSON.parse(raw) : null
  } catch (e) {
    return null
  }
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem(TOKEN_KEY) || '',
    user: readCachedUser()
  }),
  getters: {
    role: (state) => (state.user && state.user.role) || '',
    roleName: (state) => ROLE_LABELS[(state.user && state.user.role) || ''] || '访客',
    realName: (state) => {
      if (!state.user) return ''
      return state.user.realName || state.user.username || ''
    },
    avatarText: (state) => {
      if (!state.user) return '用'
      const name = state.user.realName || state.user.username || ''
      return name ? name.slice(0, 1) : '用'
    },
    isAdmin: (state) => (state.user && state.user.role) === 'ADMIN',
    isTeacher: (state) => (state.user && state.user.role) === 'TEACHER',
    isStudent: (state) => (state.user && state.user.role) === 'STUDENT'
  },
  actions: {
    async login(payload) {
      const data = await loginApi(payload)
      if (!data || !data.token) {
        throw new Error('登录失败：未获取到 token')
      }
      this.token = data.token
      this.user = data.user || null
      localStorage.setItem(TOKEN_KEY, data.token)
      if (data.user) {
        localStorage.setItem(USER_KEY, JSON.stringify(data.user))
      }
      return data
    },
    async fetchMe() {
      const user = await getMe()
      this.user = user || null
      if (user) {
        localStorage.setItem(USER_KEY, JSON.stringify(user))
      }
      return user
    },
    setUser(user) {
      this.user = user || null
      if (user) {
        localStorage.setItem(USER_KEY, JSON.stringify(user))
      }
    },
    logout() {
      this.token = ''
      this.user = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }
})
