<template>
  <div class="tasks-container oa-page-container">
    <div class="oa-page-content">
      <div class="oa-page-toolbar">
        <div class="oa-page-toolbar-left"></div>
        <div class="oa-page-toolbar-right">
          <el-button type="primary" @click="handleCreate">新建任务</el-button>
        </div>
      </div>
      <BaseTable :data="tasks" :columns="columns" :show-pagination="false">
        <template #action="{ row }">
          <el-button size="small" @click="handleEdit(row)">编辑</el-button>
          <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </BaseTable>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import api from '../utils/axios'
import BaseTable from '@/components/BaseTable.vue'

const router = useRouter()
const tasks = ref([])
const columns = [
  { prop: 'name', label: '任务名称' },
  { prop: 'status', label: '状态' },
  { prop: 'priority', label: '优先级' },
  { prop: 'dueDate', label: '截止日期' },
  { prop: 'action', label: '操作', width: 180, slot: 'action' }
]

const fetchTasks = async () => {
  try {
    const response = await api.get('/api/tasks')
    tasks.value = response.data
  } catch (error) {
    console.error('获取任务列表失败:', error)
  }
}

const handleCreate = () => {
  router.push('/tasks/new')
}

const handleEdit = (task) => {
  router.push(`/tasks/edit/${task.id}`)
}

const handleDelete = async (task) => {
  try {
    await api.delete(`/api/tasks/${task.id}`)
    await fetchTasks()
  } catch (error) {
    console.error('删除任务失败:', error)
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
</style>
