<template>
  <div class="page notices-page">
    <PageHeader title="公告管理" desc="向全体师生发布考试安排与教务通知">
      <template #actions>
        <el-button type="primary" @click="openCreate">
          <el-icon><Plus /></el-icon>发布公告
        </el-button>
      </template>
    </PageHeader>

    <div class="card-block">
      <el-table v-loading="loading" :data="notices" border>
        <el-table-column prop="title" label="公告标题" min-width="260" show-overflow-tooltip />
        <el-table-column prop="content" label="公告内容" min-width="380" show-overflow-tooltip>
          <template #default="{ row }">
            <span class="notice-content">{{ row.content }}</span>
          </template>
        </el-table-column>
        <el-table-column label="发布人" width="130" show-overflow-tooltip>
          <template #default="{ row }">{{ row.authorName || '-' }}</template>
        </el-table-column>
        <el-table-column label="发布时间" width="175">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="90" align="center" fixed="right">
          <template #default="{ row }">
            <el-button link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无公告，点击「发布公告」创建" :image-size="90" />
        </template>
      </el-table>
    </div>

    <el-dialog v-model="formVisible" title="发布公告" width="600px" :close-on-click-modal="false" @closed="resetForm">
      <el-form ref="formRef" :model="form" :rules="formRules" label-width="76px">
        <el-form-item label="公告标题" prop="title">
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="请输入公告标题" />
        </el-form-item>
        <el-form-item label="公告内容" prop="content">
          <el-input
            v-model="form.content"
            type="textarea"
            :rows="7"
            maxlength="2000"
            show-word-limit
            placeholder="请输入公告正文，建议包含考试时间、地点与注意事项"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="formVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitForm">发布</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import { fetchNotices, createNotice, deleteNotice } from '@/api/common'
import { formatDateTime } from '@/utils/format'

const notices = ref([])
const loading = ref(false)
const formVisible = ref(false)
const submitting = ref(false)
const formRef = ref(null)
const form = ref({ title: '', content: '' })

const formRules = {
  title: [{ required: true, message: '请输入公告标题', trigger: 'blur' }],
  content: [
    { required: true, message: '请输入公告内容', trigger: 'blur' },
    { min: 5, message: '公告内容至少 5 个字符', trigger: 'blur' }
  ]
}

async function loadNotices() {
  loading.value = true
  try {
    const data = await fetchNotices()
    notices.value = Array.isArray(data) ? data : []
  } catch (e) {
    notices.value = []
  } finally {
    loading.value = false
  }
}

function openCreate() {
  form.value = { title: '', content: '' }
  formVisible.value = true
}

function resetForm() {
  form.value = { title: '', content: '' }
  if (formRef.value) formRef.value.clearValidate()
}

async function submitForm() {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  submitting.value = true
  try {
    await createNotice({
      title: form.value.title.trim(),
      content: form.value.content.trim()
    })
    ElMessage.success('公告已发布')
    formVisible.value = false
    loadNotices()
  } catch (e) {
    /* 拦截器已提示 */
  } finally {
    submitting.value = false
  }
}

function handleDelete(row) {
  ElMessageBox.confirm(`确认删除公告「${row.title}」？`, '删除公告', {
    type: 'warning',
    confirmButtonText: '删除',
    cancelButtonText: '取消'
  })
    .then(async () => {
      await deleteNotice(row.id)
      ElMessage.success('公告已删除')
      loadNotices()
    })
    .catch(() => {})
}

onMounted(loadNotices)
</script>

<style scoped>
.notice-content {
  color: var(--text-regular);
}
</style>
