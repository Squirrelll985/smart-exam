<template>
  <div class="page logs-page">
    <PageHeader title="操作日志" desc="记录管理员与教师的系统操作，便于审计与问题追溯" />

    <div class="card-block">
      <div class="filter-bar">
        <el-form :inline="true" @submit.prevent>
          <el-form-item label="关键词">
            <el-input
              v-model="keyword"
              placeholder="搜索操作人 / 操作 / 详情"
              clearable
              style="width: 260px"
              @keyup.enter="handleSearch"
              @clear="handleSearch"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSearch">
              <el-icon><Search /></el-icon>查询
            </el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <el-table v-loading="loading" :data="logs" border>
        <el-table-column label="操作时间" width="175">
          <template #default="{ row }">{{ formatDateTime(row.createdAt) }}</template>
        </el-table-column>
        <el-table-column prop="username" label="操作人" width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="180" show-overflow-tooltip>
          <template #default="{ row }">
            <el-tag size="small" type="info" effect="plain">{{ row.action || '-' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="detail" label="详情" min-width="360" show-overflow-tooltip />
        <el-table-column prop="ip" label="IP 地址" width="150">
          <template #default="{ row }">{{ row.ip || '-' }}</template>
        </el-table-column>
        <template #empty>
          <el-empty description="暂无操作日志" :image-size="90" />
        </template>
      </el-table>

      <div class="table-pager">
        <el-pagination
          v-model:current-page="page"
          v-model:page-size="size"
          :page-sizes="[10, 20, 50, 100]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @size-change="handleSizeChange"
          @current-change="loadLogs"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { Search } from '@element-plus/icons-vue'
import PageHeader from '@/components/PageHeader.vue'
import { fetchLogs } from '@/api/common'
import { formatDateTime } from '@/utils/format'

const logs = ref([])
const total = ref(0)
const page = ref(1)
const size = ref(10)
const keyword = ref('')
const loading = ref(false)

async function loadLogs() {
  loading.value = true
  try {
    const params = { page: page.value, size: size.value }
    if (keyword.value) params.keyword = keyword.value.trim()
    const data = await fetchLogs(params)
    logs.value = Array.isArray(data?.records) ? data.records : []
    total.value = Number(data?.total) || 0
  } catch (e) {
    logs.value = []
    total.value = 0
  } finally {
    loading.value = false
  }
}

function handleSearch() {
  page.value = 1
  loadLogs()
}

function handleReset() {
  keyword.value = ''
  page.value = 1
  loadLogs()
}

function handleSizeChange() {
  page.value = 1
  loadLogs()
}

onMounted(loadLogs)
</script>
