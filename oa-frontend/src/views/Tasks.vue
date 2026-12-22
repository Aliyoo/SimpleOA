<template>
  <div class="tasks-container oa-page-container">
    <div class="oa-page-content">
      <el-alert
        type="info"
        :closable="false"
        show-icon
        title="任务创建、编辑和删除暂未开放，当前页面仅用于查看任务"
        class="tasks-readonly-alert"
      />
      <BaseTable :data="tasks" :columns="columns" :show-pagination="false" />
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import api from '../utils/axios'
import BaseTable from '@/components/BaseTable.vue'

const tasks = ref([])
const columns = [
  { prop: 'name', label: '任务名称' },
  { prop: 'status', label: '状态' },
  { prop: 'priority', label: '优先级' },
  { prop: 'dueDate', label: '截止日期' }
]

const fetchTasks = async () => {
  try {
    const response = await api.get('/api/tasks')
    tasks.value = response.data
  } catch (error) {
    console.error('获取任务列表失败:', error)
  }
}

onMounted(() => {
  fetchTasks()
})
</script>

<style scoped>
.tasks-container {
  padding: 0;
}

.tasks-readonly-alert {
  margin-bottom: 16px;
}
</style>
