<template>
  <div class="task-manager">
    <div class="task-manager__toolbar">
      <div>
        <h3 class="task-manager__title">{{ fixedProject ? '项目任务' : '任务列表' }}</h3>
        <p v-if="!canCreateTask" class="task-manager__hint">仅项目负责人、创建者或管理员可维护任务</p>
      </div>
      <div class="task-manager__actions">
        <el-button size="small" @click="refreshTasks">刷新</el-button>
        <el-button v-if="canCreateTask" type="primary" size="small" @click="openCreateDialog">新建任务</el-button>
      </div>
    </div>

    <el-table :data="tasks" v-loading="loading" empty-text="暂无任务" class="task-manager__table">
      <el-table-column prop="name" label="任务名称" min-width="160" show-overflow-tooltip />
      <el-table-column v-if="!fixedProject" label="所属项目" min-width="150" show-overflow-tooltip>
        <template #default="{ row }">
          {{ getProjectName(row.project?.id) || row.project?.name || '-' }}
        </template>
      </el-table-column>
      <el-table-column label="负责人" width="120">
        <template #default="{ row }">
          {{ row.assignee?.realName || row.assignee?.username || '-' }}
        </template>
      </el-table-column>
      <el-table-column label="状态" width="100">
        <template #default="{ row }">
          <el-tag :type="getStatusType(row.status)" size="small">{{ formatStatus(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="优先级" width="90">
        <template #default="{ row }">
          {{ formatPriority(row.priority) }}
        </template>
      </el-table-column>
      <el-table-column label="开始日期" width="110">
        <template #default="{ row }">{{ formatDate(row.startDate) }}</template>
      </el-table-column>
      <el-table-column label="截止日期" width="110">
        <template #default="{ row }">{{ formatDate(row.dueDate) }}</template>
      </el-table-column>
      <el-table-column label="操作" width="150" fixed="right">
        <template #default="{ row }">
          <template v-if="canManageTask(row)">
            <el-button size="small" link type="primary" @click="openEditDialog(row)">编辑</el-button>
            <el-button size="small" link type="danger" @click="handleDelete(row)">删除</el-button>
          </template>
          <span v-else class="task-manager__readonly">只读</span>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="dialogVisible" :title="editingTask ? '编辑任务' : '新建任务'" width="680px" destroy-on-close>
      <el-form ref="taskFormRef" :model="taskForm" :rules="rules" label-width="100px">
        <el-form-item label="所属项目" prop="projectId">
          <el-select
            v-model="taskForm.projectId"
            placeholder="请选择项目"
            :disabled="fixedProject"
            filterable
            class="task-form__wide"
          >
            <el-option v-for="project in projectOptions" :key="project.id" :label="project.name" :value="project.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="任务名称" prop="name">
          <el-input v-model="taskForm.name" maxlength="100" show-word-limit placeholder="请输入任务名称" />
        </el-form-item>
        <el-form-item label="任务描述" prop="description">
          <el-input
            v-model="taskForm.description"
            type="textarea"
            rows="3"
            placeholder="请输入任务描述（最多255个字符）"
          />
        </el-form-item>
        <el-form-item label="负责人" prop="assigneeId">
          <PersonnelSelector
            v-model="taskForm.assigneeId"
            :multiple="false"
            placeholder="请选择负责人"
            :show-search="false"
            :show-status-filter="false"
            :show-employee-number="false"
            :show-department="true"
            :include-statuses="['ACTIVE', 'PROBATION']"
            :filterable="true"
          />
        </el-form-item>
        <div class="task-form__grid">
          <el-form-item label="状态" prop="status">
            <el-select v-model="taskForm.status" class="task-form__wide">
              <el-option label="待处理" value="TODO" />
              <el-option label="进行中" value="INPROGRESS" />
              <el-option label="已完成" value="DONE" />
            </el-select>
          </el-form-item>
          <el-form-item label="优先级" prop="priority">
            <el-select v-model="taskForm.priority" class="task-form__wide">
              <el-option label="低" value="LOW" />
              <el-option label="中" value="MEDIUM" />
              <el-option label="高" value="HIGH" />
            </el-select>
          </el-form-item>
        </div>
        <div class="task-form__grid">
          <el-form-item label="开始日期" prop="startDate">
            <el-date-picker
              v-model="taskForm.startDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择开始日期"
              class="task-form__wide"
            />
          </el-form-item>
          <el-form-item label="截止日期" prop="dueDate">
            <el-date-picker
              v-model="taskForm.dueDate"
              type="date"
              value-format="YYYY-MM-DD"
              placeholder="选择截止日期"
              class="task-form__wide"
            />
          </el-form-item>
        </div>
        <el-form-item v-if="taskForm.status === 'DONE' || taskForm.completedDate" label="完成日期" prop="completedDate">
          <el-date-picker
            v-model="taskForm.completedDate"
            type="date"
            value-format="YYYY-MM-DD"
            placeholder="选择完成日期"
            class="task-form__wide"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitTask">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../utils/axios'
import PersonnelSelector from './PersonnelSelector.vue'
import { useUserStore } from '../stores/user'

const props = defineProps({
  project: {
    type: Object,
    default: null
  }
})

const userStore = useUserStore()
const tasks = ref([])
const projects = ref([])
const loading = ref(false)
const saving = ref(false)
const dialogVisible = ref(false)
const editingTask = ref(null)
const taskFormRef = ref(null)

const emptyForm = () => ({
  id: null,
  projectId: props.project?.id || null,
  name: '',
  description: '',
  status: 'TODO',
  priority: 'MEDIUM',
  startDate: '',
  dueDate: '',
  completedDate: '',
  assigneeId: null
})

const taskForm = ref(emptyForm())

const rules = {
  projectId: [{ required: true, message: '请选择项目', trigger: 'change' }],
  name: [
    { required: true, message: '请输入任务名称', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (!value || !value.trim()) {
          callback(new Error('任务名称不能只包含空白字符'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  status: [{ required: true, message: '请选择状态', trigger: 'change' }],
  priority: [{ required: true, message: '请选择优先级', trigger: 'change' }],
  description: [
    {
      validator: (rule, value, callback) => {
        if (Array.from(value || '').length > 255) {
          callback(new Error('任务描述不能超过255个字符'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ],
  dueDate: [
    {
      validator: (rule, value, callback) => {
        if (value && taskForm.value.startDate && value < taskForm.value.startDate) {
          callback(new Error('截止日期不能早于开始日期'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}

const fixedProject = computed(() => props.project != null)
const projectMap = computed(() => new Map(projects.value.map((project) => [project.id, project])))
const currentUserId = computed(() => userStore.user?.id)

const hasAdminRole = () => {
  const roles = userStore.user?.roles || []
  return (
    userStore.isAdmin ||
    roles.some((role) => {
      const roleName = typeof role === 'string' ? role : role?.name
      return roleName === 'ADMIN' || roleName === 'ROLE_ADMIN'
    })
  )
}

const canManageProject = (project) => {
  if (!project || !currentUserId.value) return false
  return hasAdminRole() || project.manager?.id === currentUserId.value || project.createdBy === currentUserId.value
}

const resolveProject = (projectReference) => {
  if (fixedProject.value) return props.project
  const projectId = typeof projectReference === 'object' ? projectReference?.id : projectReference
  return projectMap.value.get(projectId) || projectReference || null
}

const projectOptions = computed(() => {
  if (fixedProject.value) return props.project ? [props.project] : []
  return projects.value.filter((project) => canManageProject(project))
})

const canCreateTask = computed(() => {
  if (fixedProject.value) return canManageProject(props.project)
  return projectOptions.value.length > 0
})

const canManageTask = (task) => canManageProject(resolveProject(task.project))

const getProjectName = (projectId) => projectMap.value.get(projectId)?.name || ''

const fetchProjects = async () => {
  if (fixedProject.value) return
  try {
    const response = await api.get('/api/projects')
    projects.value = Array.isArray(response.data) ? response.data : []
  } catch (error) {
    console.error('获取项目列表失败:', error)
    projects.value = []
  }
}

const fetchTasks = async () => {
  loading.value = true
  try {
    const url = fixedProject.value ? `/api/tasks/project/${props.project.id}` : '/api/tasks'
    const response = await api.get(url)
    tasks.value = Array.isArray(response.data) ? response.data : []
  } catch (error) {
    console.error('获取任务列表失败:', error)
    ElMessage.error('获取任务列表失败')
  } finally {
    loading.value = false
  }
}

const refreshTasks = async () => {
  await Promise.all([fetchProjects(), fetchTasks()])
}

const resetForm = () => {
  editingTask.value = null
  taskForm.value = emptyForm()
}

const openCreateDialog = () => {
  resetForm()
  dialogVisible.value = true
}

const openEditDialog = (task) => {
  editingTask.value = task
  taskForm.value = {
    id: task.id,
    projectId: task.project?.id || props.project?.id || null,
    name: task.name || '',
    description: task.description || '',
    status: task.status || 'TODO',
    priority: task.priority || 'MEDIUM',
    startDate: task.startDate || '',
    dueDate: task.dueDate || '',
    completedDate: task.completedDate || '',
    assigneeId: task.assignee?.id || null
  }
  dialogVisible.value = true
}

const buildPayload = () => ({
  name: taskForm.value.name.trim(),
  description: taskForm.value.description,
  status: taskForm.value.status,
  priority: taskForm.value.priority,
  startDate: taskForm.value.startDate || null,
  dueDate: taskForm.value.dueDate || null,
  completedDate: taskForm.value.status === 'DONE' ? taskForm.value.completedDate || null : null,
  assignee: taskForm.value.assigneeId ? { id: taskForm.value.assigneeId } : null,
  project: { id: taskForm.value.projectId }
})

const submitTask = async () => {
  if (!taskFormRef.value) return
  const valid = await taskFormRef.value.validate().catch(() => false)
  if (!valid) return

  saving.value = true
  try {
    const payload = buildPayload()
    if (editingTask.value) {
      payload.id = editingTask.value.id
      await api.post('/api/tasks/update', payload)
      ElMessage.success('任务更新成功')
    } else {
      await api.post('/api/tasks', payload)
      ElMessage.success('任务创建成功')
    }
    dialogVisible.value = false
    await fetchTasks()
  } catch (error) {
    console.error('保存任务失败:', error)
    const errorMsg = error.response?.data?.message || error.response?.data?.error || error.message
    ElMessage.error(`保存任务失败: ${errorMsg}`)
  } finally {
    saving.value = false
  }
}

const handleDelete = async (task) => {
  try {
    await ElMessageBox.confirm(`确定删除任务“${task.name}”吗？`, '删除任务', {
      confirmButtonText: '删除',
      cancelButtonText: '取消',
      type: 'warning'
    })
  } catch {
    return
  }

  try {
    await api.post('/api/tasks/delete', { id: task.id })
    ElMessage.success('任务删除成功')
    await fetchTasks()
  } catch (error) {
    console.error('删除任务失败:', error)
    const errorMsg = error.response?.data?.message || error.response?.data?.error || error.message
    ElMessage.error(`删除任务失败: ${errorMsg}`)
  }
}

const formatStatus = (status) =>
  ({
    TODO: '待处理',
    INPROGRESS: '进行中',
    DONE: '已完成'
  })[status] ||
  status ||
  '-'

const getStatusType = (status) =>
  ({
    TODO: 'info',
    INPROGRESS: 'warning',
    DONE: 'success'
  })[status] || 'info'

const formatPriority = (priority) =>
  ({
    LOW: '低',
    MEDIUM: '中',
    HIGH: '高'
  })[priority] ||
  priority ||
  '-'

const formatDate = (value) => {
  if (!value) return '-'
  if (typeof value === 'string') {
    const dateOnly = value.match(/^(\d{4}-\d{2}-\d{2})/)
    if (dateOnly) return dateOnly[1]
  }
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return '-'
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

onMounted(() => {
  refreshTasks()
})
</script>

<style scoped>
.task-manager__toolbar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 16px;
}

.task-manager__title {
  margin: 0;
  font-size: 18px;
  font-weight: 600;
}

.task-manager__hint {
  margin: 4px 0 0;
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.task-manager__actions {
  display: flex;
  gap: 8px;
  flex-shrink: 0;
}

.task-manager__table {
  width: 100%;
}

.task-manager__readonly {
  color: var(--el-text-color-secondary);
  font-size: 13px;
}

.task-form__wide {
  width: 100%;
}

.task-form__grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  column-gap: 16px;
}

@media (max-width: 720px) {
  .task-manager__toolbar,
  .task-manager__actions {
    flex-direction: column;
    align-items: stretch;
  }

  .task-form__grid {
    grid-template-columns: 1fr;
  }
}
</style>
