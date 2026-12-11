<template>
  <div class="log-management-container oa-page-container">
    <div class="oa-page-content">
      <BaseTable
        :data="logList"
        :columns="columns"
        :current-page="currentPage"
        :page-size="pageSize"
        :total="total"
        :show-pagination="total > 0"
        @size-change="handleSizeChange"
        @page-change="handleCurrentChange"
      />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../utils/axios.js'
import { ElMessage } from 'element-plus'
import BaseTable from '@/components/BaseTable.vue'

const logList = ref([])
const currentPage = ref(1)
const pageSize = ref(10)
const total = ref(0)

const columns = [
  { prop: 'timestamp', label: '时间', width: 180 },
  { prop: 'username', label: '用户', width: 120 },
  { prop: 'action', label: '操作' },
  { prop: 'details', label: '详情' },
  { prop: 'ip', label: 'IP地址', width: 150 }
]

const fetchLogs = async () => {
  try {
    const response = await api.get('/api/logs', {
      params: {
        page: currentPage.value,
        size: pageSize.value
      }
    })
    logList.value = response.data.items
    total.value = response.data.total
  } catch (error) {
    ElMessage.error('获取日志失败: ' + error.message)
  }
}

const handleSizeChange = (val) => {
  pageSize.value = val
  fetchLogs()
}

const handleCurrentChange = (val) => {
  currentPage.value = val
  fetchLogs()
}

onMounted(() => {
  fetchLogs()
})
</script>

<style scoped>
.log-management-container {
  padding: 0;
}
</style>
