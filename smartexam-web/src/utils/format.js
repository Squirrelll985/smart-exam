export const QUESTION_TYPES = [
  { value: 'SINGLE', label: '单选题' },
  { value: 'MULTI', label: '多选题' },
  { value: 'JUDGE', label: '判断题' },
  { value: 'BLANK', label: '填空题' },
  { value: 'SHORT', label: '简答题' }
]

export const DIFFICULTIES = [
  { value: 1, label: '简单' },
  { value: 2, label: '较易' },
  { value: 3, label: '中等' },
  { value: 4, label: '较难' },
  { value: 5, label: '困难' }
]

export const ROLE_LABELS = {
  ADMIN: '管理员',
  TEACHER: '教师',
  STUDENT: '学生'
}

const TYPE_TAG_MAP = {
  SINGLE: 'primary',
  MULTI: 'warning',
  JUDGE: 'success',
  BLANK: 'info',
  SHORT: 'danger'
}

export function questionTypeLabel(type) {
  const item = QUESTION_TYPES.find((t) => t.value === type)
  return item ? item.label : type || '-'
}

export function questionTypeTag(type) {
  return TYPE_TAG_MAP[type] || 'info'
}

export function difficultyLabel(value) {
  const item = DIFFICULTIES.find((d) => Number(d.value) === Number(value))
  return item ? item.label : value == null ? '-' : `难度 ${value}`
}

export function difficultyTag(value) {
  const n = Number(value)
  if (n <= 2) return 'success'
  if (n === 3) return 'primary'
  if (n === 4) return 'warning'
  return 'danger'
}

export function roleLabel(role) {
  return ROLE_LABELS[role] || role || '-'
}

export function recordStatusLabel(status) {
  const map = {
    IN_PROGRESS: '进行中',
    SUBMITTED: '待阅卷',
    PENDING: '待阅卷',
    GRADED: '已阅卷',
    FINISHED: '已结束',
    NOT_STARTED: '未开始',
    ABSENT: '缺考'
  }
  return map[status] || status || '-'
}

export function recordStatusTag(status) {
  const map = {
    IN_PROGRESS: 'primary',
    SUBMITTED: 'warning',
    PENDING: 'warning',
    GRADED: 'success',
    FINISHED: 'success',
    NOT_STARTED: 'info',
    ABSENT: 'danger'
  }
  return map[status] || 'info'
}

export function examStatusTag(status, statusName) {
  if (status === 'DRAFT' || statusName === '草稿') return 'info'
  if (status === 'ONGOING' || statusName === '进行中') return 'primary'
  if (status === 'FINISHED' || statusName === '已结束') return 'success'
  return 'warning'
}

export function formatDateTime(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 19)
}

export function formatDate(value) {
  if (!value) return '-'
  return String(value).replace('T', ' ').slice(0, 10)
}

export function formatScore(value, digits = 1) {
  if (value === null || value === undefined || value === '') return '-'
  const n = Number(value)
  if (Number.isNaN(n)) return String(value)
  return Number.isInteger(n) ? String(n) : n.toFixed(digits)
}

export function toPercent(value, digits = 1) {
  if (value === null || value === undefined || value === '') return '-'
  const n = Number(value)
  if (Number.isNaN(n)) return String(value)
  // 后端比率类字段统一为 0~100 的百分数，直接拼接百分号
  return `${n.toFixed(digits)}%`
}

export function formatSeconds(total) {
  const n = Math.max(0, Number(total) || 0)
  const h = Math.floor(n / 3600)
  const m = Math.floor((n % 3600) / 60)
  const s = n % 60
  const pad = (v) => String(v).padStart(2, '0')
  return h > 0 ? `${pad(h)}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`
}

export function formatDuration(minutes) {
  const n = Number(minutes)
  if (!n) return '-'
  if (n < 60) return `${n} 分钟`
  const h = Math.floor(n / 60)
  const m = n % 60
  return m ? `${h} 小时 ${m} 分钟` : `${h} 小时`
}

export function shortId() {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0
    const v = c === 'x' ? r : (r & 0x3) | 0x8
    return v.toString(16)
  })
}

export const CHART_COLORS = ['#1f6feb', '#13a8a8', '#f59e0b', '#94a3b8']
