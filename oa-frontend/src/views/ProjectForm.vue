<template>
  <div class="project-form-container oa-page-container">
    <div class="oa-page-content">
      <div class="project-form-content">
        <el-alert v-if="accessDenied" :title="accessDeniedMessage" type="error" show-icon :closable="false" />
        <div v-else-if="!accessChecked" v-loading="true" class="project-form__loading" />
        <el-form v-else ref="projectFormRef" :model="projectForm" :rules="rules" label-width="120px">
          <el-form-item label="项目名称" prop="name">
            <el-input v-model="projectForm.name"></el-input>
          </el-form-item>
          <el-form-item label="开始日期" prop="startDate">
            <el-date-picker
              v-model="projectForm.startDate"
              type="date"
              placeholder="选择日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
            ></el-date-picker>
          </el-form-item>
          <el-form-item label="结束日期" prop="endDate">
            <el-date-picker
              v-model="projectForm.endDate"
              type="date"
              placeholder="选择日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
            ></el-date-picker>
          </el-form-item>
          <el-form-item label="项目经理" prop="managerId">
            <PersonnelSelector
              v-model="projectForm.managerId"
              :multiple="false"
              placeholder="请选择项目经理"
              :show-search="false"
              :show-status-filter="false"
              :show-employee-number="false"
              :show-department="true"
              :include-statuses="['ACTIVE', 'PROBATION']"
              :filterable="true"
              @change="handleManagerChange"
            />
          </el-form-item>
          <el-form-item label="项目成员" prop="memberIds">
            <PersonnelSelector
              v-model="projectForm.memberIds"
              :multiple="true"
              placeholder="请选择项目成员"
              :disabled="isClosedProject"
              :show-search="false"
              :show-status-filter="false"
              :show-employee-number="false"
              :show-department="true"
              :show-selected-info="true"
              :include-statuses="['ACTIVE', 'PROBATION']"
              :filterable="true"
              :collapse-tags="true"
              :collapse-tags-tooltip="true"
              @change="handleMembersChange"
            />
          </el-form-item>
          <el-form-item label="项目描述" prop="description">
            <el-input v-model="projectForm.description" type="textarea" rows="4"></el-input>
          </el-form-item>
          <el-form-item label="项目状态" prop="status">
            <el-select v-model="projectForm.status" placeholder="请选择项目状态">
              <el-option label="规划中" :value="'PLANNING'"></el-option>
              <el-option label="进行中" :value="'IN_PROGRESS'"></el-option>
              <el-option label="需求阶段" :value="'REQUIREMENT'"></el-option>
              <el-option label="设计阶段" :value="'DESIGN'"></el-option>
              <el-option label="开发阶段" :value="'DEVELOPMENT'"></el-option>
              <el-option label="终验阶段" :value="'ACCEPTANCE'"></el-option>
              <el-option label="正常结项" :value="'COMPLETED'"></el-option>
              <el-option label="已取消" :value="'CANCELLED'"></el-option>
              <el-option label="中途关闭" :value="'CLOSED'"></el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="优先级" prop="priority">
            <el-input v-model="projectForm.priority"></el-input>
          </el-form-item>
          <el-form-item label="项目类型" prop="type">
            <el-input v-model="projectForm.type"></el-input>
          </el-form-item>
          <el-form-item v-if="canEditTotalBudget" label="项目总预算" prop="totalBudget">
            <el-input-number
              v-model="projectForm.totalBudget"
              :min="0"
              :precision="2"
              :controls="false"
              placeholder="请输入项目总预算"
              style="width: 240px"
            />
          </el-form-item>
          <el-form-item>
            <el-button v-throttle:2000="submitForm" type="primary">提交</el-button>
            <el-button @click="resetForm">重置</el-button>
            <el-button @click="goBack">返回</el-button>
          </el-form-item>
        </el-form>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, nextTick, defineEmits } from 'vue'
import api from '../utils/axios.js'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import PersonnelSelector from '../components/PersonnelSelector.vue'
import { useUserStore } from '../stores/user'
import {
  canCreateProject as canUserCreateProject,
  canManageProject as canUserManageProject
} from '@/utils/projectAccess'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const projectFormRef = ref(null)
const initialTotalBudget = ref(null)
const accessDenied = ref(!route.params.id && !canUserCreateProject(userStore.user))
const accessDeniedMessage = ref(route.params.id ? '您没有权限编辑该项目' : '您没有权限创建项目')
const accessChecked = ref(!route.params.id)

const projectForm = ref({
  id: null,
  name: '',
  description: '',
  startDate: '',
  endDate: '',
  managerId: null,
  memberIds: [],
  status: '', // 默认状态为空
  priority: '0', // 默认优先级
  type: '0', // 默认类型
  totalBudget: null,
  isFormal: false
})

// 终态项目不允许再调整人员
const isClosedProject = computed(() => ['CLOSED', 'COMPLETED'].includes(projectForm.value.status))

// 正式项目或已有总预算的项目允许补录/更正总预算；新建和未转正项目不展示该字段
const canEditTotalBudget = computed(() => projectForm.value.isFormal === true || projectForm.value.totalBudget != null)

const rules = {
  name: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }],
  managerId: [{ required: true, message: '请选择项目经理', trigger: 'change' }],
  memberIds: [{ required: true, type: 'array', message: '请选择至少一名成员', trigger: 'change' }],
  description: [{ required: false, message: '请输入项目描述', trigger: 'blur' }],
  status: [{ required: true, message: '请选择项目状态', trigger: 'change' }],
  priority: [{ required: false, message: '请输入优先级', trigger: 'blur' }],
  type: [{ required: false, message: '请输入项目类型', trigger: 'blur' }]
}

const fetchProject = async (id) => {
  try {
    const response = await api.get(`/api/projects/${id}`)
    const data = response.data
    if (!canUserManageProject(userStore.user, data)) {
      accessDenied.value = true
      accessChecked.value = true
      return
    }
    projectForm.value.id = data.id
    projectForm.value.name = data.name
    projectForm.value.description = data.description
    projectForm.value.startDate = data.startDate
    projectForm.value.endDate = data.endDate
    projectForm.value.managerId = data.manager?.id || data.managerId
    projectForm.value.memberIds = Array.isArray(data.members) ? data.members.map((m) => m.id) : data.memberIds || []
    projectForm.value.status = data.status
    projectForm.value.priority = data.priority
    projectForm.value.type = data.type
    projectForm.value.totalBudget = data.totalBudget ?? null
    projectForm.value.isFormal = data.isFormal === true
    initialTotalBudget.value = data.totalBudget ?? null
    accessChecked.value = true
  } catch (error) {
    accessDeniedMessage.value = '获取项目详情失败，无法确认编辑权限'
    accessDenied.value = true
    accessChecked.value = true
    ElMessage.error('获取项目详情失败: ' + error.message)
  }
}

// 处理项目经理变更
const handleManagerChange = (managerId) => {
  // PersonnelSelector 组件内部已处理显示逻辑
  console.log('项目经理已更换:', managerId)
}

// 处理项目成员变更
const handleMembersChange = (memberIds) => {
  // PersonnelSelector 组件内部已处理显示逻辑
  console.log('项目成员已更改:', memberIds)
}

// 定义 emit 事件
const emit = defineEmits(['projectCreated'])

const submitForm = async () => {
  if (!projectFormRef.value) return
  await projectFormRef.value.validate(async (valid) => {
    if (valid) {
      try {
        // 使用原始实体格式发送数据
        const payload = {
          name: projectForm.value.name,
          description: projectForm.value.description,
          startDate: projectForm.value.startDate,
          endDate: projectForm.value.endDate,
          status: projectForm.value.status,
          priority: projectForm.value.priority,
          type: projectForm.value.type,
          manager: projectForm.value.managerId ? { id: projectForm.value.managerId } : null,
          members: projectForm.value.memberIds ? projectForm.value.memberIds.map((id) => ({ id })) : []
        }

        if (projectForm.value.totalBudget != null && projectForm.value.totalBudget !== initialTotalBudget.value) {
          payload.totalBudget = projectForm.value.totalBudget
        }

        // 如果是编辑模式，添加id
        if (route.params.id) {
          payload.id = projectForm.value.id
        }

        console.log('提交项目的 payload:', JSON.stringify(payload, null, 2))

        if (route.params.id) {
          await api.put(`/api/projects/${route.params.id}`, payload)
          ElMessage.success('项目更新成功')
        } else {
          await api.post('/api/projects', payload)
          ElMessage.success('项目创建成功')
          emit('projectCreated')
        }
        router.push('/projects')
      } catch (error) {
        console.error('保存项目失败:', error)
        const errorMsg = error.response?.data?.message || error.response?.data?.error || error.message
        ElMessage.error(`保存项目失败: ${errorMsg}`)
      }
    }
  })
}

const resetForm = () => {
  projectForm.value.id = null
  projectForm.value.name = ''
  projectForm.value.description = ''
  projectForm.value.startDate = ''
  projectForm.value.endDate = ''
  projectForm.value.managerId = null
  projectForm.value.memberIds = []
  projectForm.value.status = ''
  projectForm.value.priority = '0'
  projectForm.value.type = '0'
  projectForm.value.totalBudget = null
  projectForm.value.isFormal = false
  initialTotalBudget.value = null
  nextTick(() => {
    projectFormRef.value?.clearValidate()
  })
}

const goBack = () => {
  router.push('/projects')
}

onMounted(() => {
  if (route.params.id) {
    fetchProject(route.params.id)
  } else {
    resetForm()
  }
})
</script>

<style scoped>
.project-form-container {
  padding: 0;
}

.project-form-content {
  max-width: 800px;
  margin: 0 auto;
}

.el-select {
  width: 100%;
}

/* 响应式设计 */
.project-form__loading {
  min-height: 240px;
}

@media (max-width: 768px) {
  .project-form-content {
    margin: 0;
  }
}

/* 表单项样式优化 */
:deep(.el-form-item__label) {
  font-weight: 500;
  color: #495057;
}

:deep(.el-form-item__content) {
  flex-wrap: wrap;
}

/* PersonnelSelector 样式 */
:deep(.personnel-selector) {
  width: 100%;
}
</style>
