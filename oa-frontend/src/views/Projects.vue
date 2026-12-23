<template>
  <div class="projects-container oa-page-container">
    <router-view v-if="$route.path !== '/projects'" @project-created="fetchProjects" />
    
    <div v-else class="oa-page-content">
      <div class="oa-page-toolbar">
        <div class="oa-page-toolbar-left"></div>
        <div class="oa-page-toolbar-right">
          <el-button v-if="$route.path === '/projects'" type="primary" @click="handleCreate">新建项目</el-button>
        </div>
      </div>
      <!-- 查询区域 -->
      <div class="search-section oa-filter-card">
        <el-form :model="searchForm" :inline="true" label-width="80px" class="project-filter-form">
          <el-form-item label="项目名称">
            <el-input v-model="searchForm.name" placeholder="请输入项目名称" clearable aria-label="项目名称"></el-input>
          </el-form-item>
          <el-form-item label="项目状态">
            <el-select v-model="searchForm.status" placeholder="请选择状态" clearable style="width: 200px" aria-label="项目状态">
              <el-option label="已取消" value="CANCELLED"></el-option>
              <el-option label="正常结项" value="COMPLETED"></el-option>
              <el-option label="中途关闭" value="CLOSED"></el-option>
              <el-option label="需求阶段" value="REQUIREMENT"></el-option>
              <el-option label="设计阶段" value="DESIGN"></el-option>
              <el-option label="开发阶段" value="DEVELOPMENT"></el-option>
              <el-option label="终验阶段" value="ACCEPTANCE"></el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="项目经理">
            <el-select
              v-model="searchForm.managerId"
              placeholder="请选择项目经理"
              clearable
              style="width: 200px"
              aria-label="项目经理"
            >
              <el-option
                v-for="manager in managerOptions"
                :key="manager.id"
                :label="manager.name"
                :value="manager.id">
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item class="project-filter-actions">
            <el-button type="primary" @click="handleSearch">查询</el-button>
            <el-button @click="handleReset">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <!-- 项目列表 -->
      <div class="oa-table-card project-list-surface">
        <BaseTable class="desktop-project-table" :data="filteredProjects" :columns="columns" :show-pagination="false">
          <template #name="{ row }">
            <div class="project-name-cell">
              <el-tag v-if="isNewProject(row)" type="danger" size="small" effect="dark" class="new-project-tag">
                【新】
              </el-tag>
              <span class="project-name-text">{{ row.name }}</span>
              <el-tag v-if="row.isFormal" type="success" size="small" class="formal-project-tag">正式</el-tag>
            </div>
          </template>
          <template #status="{ row }">
            {{ formatStatus(null, null, row.status) }}
          </template>
          <template #manager="{ row }">
            <div class="manager-info">
              <span>{{ row.manager?.realName || row.manager?.username || '-' }}</span>
              <el-tag
                v-if="row.manager && row.manager.personnelStatus === 'RESIGNED'"
                type="danger"
                size="small"
                class="status-tag"
              >
                已离职
              </el-tag>
            </div>
          </template>
          <template #members="{ row }">
            <div class="members-info-row">
              <span class="member-count">{{ getMembersCount(row) }} 名成员</span>
              <el-tag v-if="hasResignedMembers(row)" type="warning" size="small" class="resigned-tag">
                <el-icon><Warning /></el-icon><span>含离职成员</span>
              </el-tag>
              <el-button
                type="text"
                size="small"
                @click="handleViewMembers(row)"
                class="view-members-btn"
              >
                查看详情
              </el-button>
            </div>
          </template>
          <template #startDate="{ row }">
            {{ formatDate(null, null, row.startDate) }}
          </template>
          <template #endDate="{ row }">
            {{ formatDate(null, null, row.endDate) }}
          </template>
          <template #action="{ row }">
            <el-button size="small" type="primary" plain @click="handleViewDetail(row)">详情</el-button>
            <el-button size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button v-if="canFormalizeProject(row)" size="small" type="primary" plain @click="handleFormalizeProject(row)">
              转为正式项目
            </el-button>
            <el-button v-if="canCompleteProject(row)" size="small" type="success" @click="handleCompleteProject(row)">
              正常结项
            </el-button>
            <el-button v-if="canCloseProject(row)" size="small" type="warning" @click="handleCloseProject(row)">
              中途关闭
            </el-button>
            <el-button size="small" type="info" @click="handleViewMemberHistory(row)">成员历史</el-button>
            <el-button
              v-if="userStore.isAdmin"
              size="small"
              type="danger"
              @click="handleDelete(row)">
              删除
            </el-button>
          </template>
        </BaseTable>

        <section class="mobile-project-cards" aria-label="项目列表">
          <div v-if="filteredProjects.length" class="mobile-project-cards__list">
            <article v-for="project in filteredProjects" :key="project.id" class="mobile-project-card">
              <header class="mobile-project-card__header">
                <div class="mobile-project-title">
                  <el-tag v-if="isNewProject(project)" type="danger" size="small" effect="dark" class="new-project-tag">
                    【新】
                  </el-tag>
                  <h3>{{ project.name }}</h3>
                  <el-tag v-if="project.isFormal" type="success" size="small" class="formal-project-tag">正式</el-tag>
                </div>
                <el-tag :type="getProjectStatusType(project.status)" size="small">
                  {{ formatStatus(null, null, project.status) }}
                </el-tag>
              </header>

              <dl class="mobile-project-card__details">
                <dt>项目经理</dt>
                <dd>{{ project.manager?.realName || project.manager?.username || '-' }}</dd>
                <dt>项目成员</dt>
                <dd>
                  {{ getMembersCount(project) }} 名成员
                  <el-tag v-if="hasResignedMembers(project)" type="warning" size="small" class="mobile-resigned-tag">
                    含离职成员
                  </el-tag>
                </dd>
                <dt>项目周期</dt>
                <dd>{{ formatDate(null, null, project.startDate) || '-' }} 至 {{ formatDate(null, null, project.endDate) || '-' }}</dd>
              </dl>

              <footer class="mobile-project-card__actions">
                <el-button size="small" type="primary" plain @click="handleViewDetail(project)">详情</el-button>
                <el-button size="small" @click="handleEdit(project)">编辑</el-button>
                <el-button v-if="canFormalizeProject(project)" size="small" type="primary" plain @click="handleFormalizeProject(project)">
                  转为正式项目
                </el-button>
                <el-button v-if="canCompleteProject(project)" size="small" type="success" @click="handleCompleteProject(project)">
                  正常结项
                </el-button>
                <el-button v-if="canCloseProject(project)" size="small" type="warning" @click="handleCloseProject(project)">
                  中途关闭
                </el-button>
                <el-button size="small" @click="handleViewMembers(project)">成员详情</el-button>
                <el-button size="small" type="info" @click="handleViewMemberHistory(project)">成员历史</el-button>
                <el-button v-if="userStore.isAdmin" size="small" type="danger" @click="handleDelete(project)">
                  删除项目
                </el-button>
              </footer>
            </article>
          </div>
          <el-empty v-else description="暂无项目" />
        </section>
      </div>

      <!-- 转为正式项目对话框 -->
      <el-dialog v-model="formalizeDialogVisible" title="转为正式项目" width="760px">
        <el-alert
          title="转正确认后可修改项目基本信息、项目类型和总预算；预算不强制立即录入，可稍后补录。"
          type="info"
          show-icon
          :closable="false"
          class="formalize-alert"
        />
        <el-form ref="formalizeFormRef" :model="formalizeForm" :rules="formalizeRules" label-width="110px">
          <el-form-item label="项目名称" prop="name">
            <el-input v-model="formalizeForm.name" placeholder="请输入项目名称" />
          </el-form-item>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="开始日期" prop="startDate">
                <el-date-picker
                  v-model="formalizeForm.startDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  :clearable="false"
                  placeholder="选择开始日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="结束日期" prop="endDate">
                <el-date-picker
                  v-model="formalizeForm.endDate"
                  type="date"
                  value-format="YYYY-MM-DD"
                  :clearable="false"
                  placeholder="选择结束日期"
                  style="width: 100%"
                />
              </el-form-item>
            </el-col>
          </el-row>
          <el-row :gutter="16">
            <el-col :span="12">
              <el-form-item label="项目类型" prop="type">
                <el-input v-model="formalizeForm.type" placeholder="请输入项目类型" />
              </el-form-item>
            </el-col>
            <el-col :span="12">
              <el-form-item label="优先级" prop="priority">
                <el-input v-model="formalizeForm.priority" placeholder="请输入优先级" />
              </el-form-item>
            </el-col>
          </el-row>
          <el-form-item label="总预算" prop="totalBudget">
            <el-input-number
              v-model="formalizeForm.totalBudget"
              :min="0"
              :precision="2"
              :controls="false"
              placeholder="可稍后补录"
              style="width: 240px"
            />
          </el-form-item>
          <el-form-item label="项目经理" prop="managerId">
            <PersonnelSelector
              v-model="formalizeForm.managerId"
              :multiple="false"
              placeholder="请选择项目经理"
              :show-search="false"
              :show-status-filter="false"
              :show-employee-number="false"
              :show-department="true"
              :include-statuses="['ACTIVE', 'PROBATION']"
              :filterable="true"
              :clearable="false"
            />
          </el-form-item>
          <el-form-item label="项目描述" prop="description">
            <el-input v-model="formalizeForm.description" type="textarea" rows="4" placeholder="请输入项目描述" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="formalizeDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="formalizeSubmitting" @click="submitFormalizeProject">确认转正</el-button>
        </template>
      </el-dialog>

      <!-- 项目成员详情对话框 -->
      <el-dialog v-model="membersDialogVisible" title="项目成员详情" width="600px">
        <div v-if="selectedProject" class="members-dialog-content">
          <div class="project-info">
            <h3>{{ selectedProject.name }}</h3>
            <p class="project-description">{{ selectedProject.description || '暂无描述' }}</p>
          </div>
          
          <div class="current-members">
            <h4>当前成员 ({{ currentMembers.length }})</h4>
            <div v-if="currentMembers.length > 0" class="members-list">
              <div 
                v-for="member in currentMembers" 
                :key="member.id" 
                class="member-item"
              >
                <div class="member-info">
                  <span class="member-name">{{ member.realName || member.username }}</span>
                  <el-tag 
                    :type="getStatusTagType(member.personnelStatus)" 
                    size="small"
                    class="member-status-tag"
                  >
                    {{ getStatusDisplayName(member.personnelStatus) }}
                  </el-tag>
                </div>
                <div v-if="member.personnelStatus === 'RESIGNED'" class="resignation-info">
                  <span class="resignation-date">离职日期: {{ formatDate(member.resignationDate) }}</span>
                </div>
              </div>
            </div>
            <el-empty v-else description="暂无成员" />
          </div>
        </div>
        
        <template #footer>
          <el-button @click="membersDialogVisible = false">关闭</el-button>
          <el-button type="primary" @click="handleViewMemberHistory(selectedProject)">查看成员历史</el-button>
        </template>
      </el-dialog>

      <!-- 项目成员历史对话框 -->
      <el-dialog v-model="memberHistoryDialogVisible" title="项目成员历史" width="800px">
        <div v-if="selectedProject" class="member-history-content">
          <div class="project-info">
            <h3>{{ selectedProject.name }}</h3>
            <el-descriptions :column="2" border size="small">
              <el-descriptions-item label="项目状态">
                <el-tag :type="getProjectStatusType(selectedProject.status)">
                  {{ formatStatus(null, null, selectedProject.status) }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="项目经理">
                {{ selectedProject.manager?.realName || selectedProject.manager?.username || '-' }}
              </el-descriptions-item>
              <el-descriptions-item label="开始日期">{{ formatDate(selectedProject.startDate) }}</el-descriptions-item>
              <el-descriptions-item label="结束日期">{{ formatDate(selectedProject.endDate) }}</el-descriptions-item>
            </el-descriptions>
          </div>
          
          <div class="member-history-timeline">
            <h4>成员变更历史</h4>
            <el-timeline v-if="memberHistory.length > 0">
              <el-timeline-item
                v-for="(record, index) in memberHistory"
                :key="record.id"
                :timestamp="formatDateTime(record.createdAt)"
                placement="top"
                :type="record.leaveDate ? 'danger' : 'success'"
              >
                <el-card class="history-card">
                  <div class="history-item">
                    <div class="member-change">
                      <div class="member-info">
                        <strong>{{ record.userRealName || record.userName || '未知用户' }}</strong>
                        <span v-if="record.userDepartment" class="user-department">
                          ({{ record.userDepartment }})
                        </span>
                        <el-tag 
                          :type="record.leaveDate ? 'danger' : 'success'" 
                          size="small"
                          class="action-tag"
                        >
                          {{ record.leaveDate ? '离开项目' : '加入项目' }}
                        </el-tag>
                      </div>
                      <div class="date-info">
                        <span v-if="!record.leaveDate" class="join-date">
                          加入日期: {{ formatDate(record.joinDate) }}
                        </span>
                        <span v-else class="leave-date">
                          离开日期: {{ formatDate(record.leaveDate) }}
                        </span>
                      </div>
                      <div v-if="record.operatorRealName || record.operatorName" class="operator-info">
                        操作人: {{ record.operatorRealName || record.operatorName }}
                      </div>
                    </div>
                  </div>
                </el-card>
              </el-timeline-item>
            </el-timeline>
            <el-empty v-else description="暂无成员变更记录" />
          </div>
        </div>
        
        <template #footer>
          <el-button @click="memberHistoryDialogVisible = false">关闭</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import api from '../utils/axios'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Warning } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'
import BaseTable from '@/components/BaseTable.vue'
import PersonnelSelector from '@/components/PersonnelSelector.vue'

const router = useRouter()
const userStore = useUserStore()
const projects = ref([])
const managerOptions = ref([])
const membersDialogVisible = ref(false)
const memberHistoryDialogVisible = ref(false)
const formalizeDialogVisible = ref(false)
const formalizeSubmitting = ref(false)
const formalizeFormRef = ref(null)
const formalizeTargetProject = ref(null)
const selectedProject = ref(null)
const currentMembers = ref([])
const memberHistory = ref([])
const formalizeForm = ref({
  name: '',
  description: '',
  startDate: '',
  endDate: '',
  priority: null,
  type: null,
  totalBudget: null,
  managerId: null
})
const formalizeRules = {
  name: [{ required: true, message: '请输入项目名称', trigger: 'blur' }],
  startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }],
  endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }]
}
const columns = [
  { prop: 'name', label: '项目名称', minWidth: 280, slot: 'name' },
  { prop: 'status', label: '状态', width: 120, slot: 'status' },
  { prop: 'manager', label: '项目经理', width: 140, slot: 'manager' },
  { prop: 'members', label: '项目成员', width: 280, slot: 'members' },
  { prop: 'startDate', label: '开始日期', width: 120, slot: 'startDate' },
  { prop: 'endDate', label: '结束日期', width: 120, slot: 'endDate' },
  { prop: 'action', label: '操作', width: 560, slot: 'action', fixed: 'right' }
]

// 搜索表单
const searchForm = ref({
  name: '',
  status: '',
  managerId: null
})

// 根据搜索条件过滤项目
const filteredProjects = computed(() => {
  let filtered = projects.value

  if (searchForm.value.name) {
    filtered = filtered.filter(project => 
      project.name.toLowerCase().includes(searchForm.value.name.toLowerCase())
    )
  }

  if (searchForm.value.status) {
    filtered = filtered.filter(project => project.status === searchForm.value.status)
  }

  if (searchForm.value.managerId) {
    filtered = filtered.filter(project => 
      project.manager && project.manager.id === searchForm.value.managerId
    )
  }

  return filtered
})

const fetchProjects = async () => {
  try {
    const response = await api.get('/api/projects')
    projects.value = response.data
  } catch (error) {
    console.error('获取项目列表失败:', error)
    ElMessage.error('获取项目列表失败')
  }
}

const fetchManagers = async () => {
  try {
    const response = await api.get('/api/users/assignable')
    managerOptions.value = response.data.map(user => ({
      id: user.id,
      name: user.realName || user.username
    }))
  } catch (error) {
    console.error('获取项目经理列表失败:', error)
  }
}

// 获取成员数量
const getMembersCount = (project) => {
  return project.members ? project.members.length : 0
}

// 检查是否有离职成员
const hasResignedMembers = (project) => {
  if (!project.members) return false
  return project.members.some(member => member.personnelStatus === 'RESIGNED')
}

// 获取状态显示名称
const getStatusDisplayName = (status) => {
  const statusMap = {
    'ACTIVE': '在职',
    'PROBATION': '试用期',
    'SUSPENDED': '停职',
    'RESIGNED': '离职'
  }
  return statusMap[status] || status
}

// 获取状态标签类型
const getStatusTagType = (status) => {
  const typeMap = {
    'ACTIVE': 'success',
    'PROBATION': 'warning',
    'SUSPENDED': 'info',
    'RESIGNED': 'danger'
  }
  return typeMap[status] || 'default'
}

// 获取项目状态标签类型
const getProjectStatusType = (status) => {
  const typeMap = {
    'PLANNING': 'info',
    'IN_PROGRESS': 'primary',
    'REQUIREMENT': 'warning',
    'DESIGN': 'warning',
    'DEVELOPMENT': 'primary',
    'ACCEPTANCE': 'success',
    'COMPLETED': 'success',
    'CANCELLED': 'danger',
    'CLOSED': 'info'
  }
  return typeMap[status] || 'default'
}

// 查看项目成员详情
const handleViewMembers = async (project) => {
  selectedProject.value = project
  currentMembers.value = project.members || []
  membersDialogVisible.value = true
}

// 查看项目成员历史
const handleViewMemberHistory = async (project) => {
  selectedProject.value = project
  
  try {
    const response = await api.get(`/api/projects/${project.id}/member-history`)
    memberHistory.value = response.data
    memberHistoryDialogVisible.value = true
    
    // 如果成员详情对话框是打开的，关闭它
    if (membersDialogVisible.value) {
      membersDialogVisible.value = false
    }
  } catch (error) {
    console.error('获取项目成员历史失败:', error)
    ElMessage.error('获取项目成员历史失败: ' + error.message)
  }
}

// 格式化日期时间
const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

const handleCreate = () => {
  router.push('/projects/new')
}

const handleViewDetail = (project) => {
  router.push(`/projects/${project.id}`)
}

const handleEdit = (project) => {
  router.push(`/projects/edit/${project.id}`)
}

const hasAdminRole = () => {
  const roles = userStore.user?.roles || []
  return userStore.isAdmin || roles.some((role) => {
    const roleName = typeof role === 'string' ? role : role?.name
    return roleName === 'ADMIN' || roleName === 'ROLE_ADMIN'
  })
}

const canManageProject = (project) => {
  const currentUserId = userStore.user?.id
  if (!currentUserId) return false
  return hasAdminRole() || project.manager?.id === currentUserId || project.createdBy === currentUserId
}

const isLifecycleFinal = (project) => ['COMPLETED', 'CLOSED', 'CANCELLED'].includes(project.status)

const canCloseProject = (project) => canManageProject(project) && !isLifecycleFinal(project)

const canCompleteProject = (project) =>
  canManageProject(project) && !isLifecycleFinal(project) && project.status !== 'PLANNING'

const canFormalizeProject = (project) =>
  canManageProject(project) && !isLifecycleFinal(project) && project.isFormal !== true

const isNewProject = (project) => {
  if (!project.createdAt) return false
  const createdAt = new Date(project.createdAt)
  if (Number.isNaN(createdAt.getTime())) return false
  const now = new Date()
  return createdAt.getFullYear() === now.getFullYear() && createdAt.getMonth() === now.getMonth()
}

const toDateInputValue = (value) => {
  if (!value) return ''
  if (typeof value === 'string' && /^\d{4}-\d{2}-\d{2}/.test(value)) {
    return value.slice(0, 10)
  }
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? '' : date.toISOString().slice(0, 10)
}

const handleFormalizeProject = (project) => {
  formalizeTargetProject.value = project
  formalizeForm.value = {
    name: project.name || '',
    description: project.description || '',
    startDate: toDateInputValue(project.startDate),
    endDate: toDateInputValue(project.endDate),
    priority: project.priority ?? null,
    type: project.type ?? null,
    totalBudget: project.totalBudget ?? null,
    managerId: project.manager?.id || null
  }
  formalizeDialogVisible.value = true
}

const offerBudgetBackfill = async (project) => {
  try {
    await ElMessageBox.confirm(
      `项目 "${project.name}" 已转为正式项目。总预算可后续补录，是否现在前往项目编辑页？`,
      '转正成功',
      {
        confirmButtonText: '去补录总预算',
        cancelButtonText: '稍后',
        type: 'success'
      }
    )
    await router.push(`/projects/edit/${project.id}`)
  } catch (action) {
    if (action !== 'cancel' && action !== 'close') {
      console.warn('预算补录确认框异常:', action)
    }
  }
}

const submitFormalizeProject = async () => {
  if (!formalizeFormRef.value || !formalizeTargetProject.value) return
  const valid = await formalizeFormRef.value.validate().catch(() => false)
  if (!valid) return

  const project = formalizeTargetProject.value
  formalizeSubmitting.value = true
  try {
    const payload = {
      name: formalizeForm.value.name,
      description: formalizeForm.value.description,
      startDate: formalizeForm.value.startDate || null,
      endDate: formalizeForm.value.endDate || null,
      priority: formalizeForm.value.priority,
      type: formalizeForm.value.type,
      totalBudget: formalizeForm.value.totalBudget ?? null,
      managerId: formalizeForm.value.managerId
    }
    const response = await api.post(`/api/projects/${project.id}/formalize`, payload)
    const formalizedProject = response.data || project
    formalizeDialogVisible.value = false
    await fetchProjects()
    if (canManageProject(formalizedProject)) {
      await offerBudgetBackfill(formalizedProject)
    } else {
      ElMessage.success('项目已转为正式项目')
    }
  } catch (error) {
    const errorMsg = error.response?.data?.message || error.response?.data?.error || error.message
    ElMessage.error(`转正失败: ${errorMsg}`)
  } finally {
    formalizeSubmitting.value = false
  }
}

const updateProjectLifecycleStatus = async (project, status, actionName, confirmMessage) => {
  try {
    await ElMessageBox.confirm(confirmMessage, `${actionName}确认`, {
      confirmButtonText: actionName,
      cancelButtonText: '取消',
      type: 'warning'
    })

    await api.put(`/api/projects/${project.id}/status`, {}, { params: { status } })
    await fetchProjects()
    ElMessage.success(`项目已${actionName}`)
  } catch (error) {
    if (error === 'cancel') return
    const errorMsg = error.response?.data?.message || error.response?.data?.error || error.message
    ElMessage.error(`${actionName}失败: ${errorMsg}`)
  }
}

const handleCloseProject = (project) =>
  updateProjectLifecycleStatus(
    project,
    'CLOSED',
    '中途关闭',
    `确定要中途关闭项目 "${project.name}" 吗？关闭后普通用户不能新增工时或报销。`
  )

const handleCompleteProject = (project) =>
  updateProjectLifecycleStatus(
    project,
    'COMPLETED',
    '正常结项',
    `确定项目 "${project.name}" 已正常结项吗？结项后普通用户不能新增工时或报销。`
  )

const handleDelete = async (project) => {
  // 双重验证：前端验证超管权限
  if (!userStore.isAdmin) {
    ElMessage.error('只有超级管理员才能删除项目')
    return
  }

  try {
    await ElMessageBox.confirm(
      `确定要删除项目 "${project.name}" 吗？此操作不可撤销。`,
      '删除确认',
      {
        confirmButtonText: '确定删除',
        cancelButtonText: '取消',
        type: 'warning',
        confirmButtonClass: 'el-button--danger'
      }
    )

    await api.delete(`/api/projects/${project.id}`)
    await fetchProjects()
    ElMessage.success('项目删除成功')
  } catch (error) {
    if (error === 'cancel') {
      // 用户取消删除
      return
    }
    console.error('删除项目失败:', error)
    const errorMsg = error.response?.data?.message || error.message || '删除项目失败'
    ElMessage.error(errorMsg)
  }
}

// 搜索功能
const handleSearch = () => {
  // 由于使用了 computed 属性，搜索会自动执行
}

// 重置搜索条件
const handleReset = () => {
  searchForm.value = {
    name: '',
    status: '',
    managerId: null
  }
}

const formatStatus = (row, col, status) => {
  const statusMap = {
    PLANNING: '规划中',
    IN_PROGRESS: '进行中',
    REQUIREMENT: '需求阶段',
    DESIGN: '设计阶段',
    DEVELOPMENT: '开发阶段',
    ACCEPTANCE: '终验阶段',
    COMPLETED: '正常结项',
    CANCELLED: '已取消',
    CLOSED: '中途关闭'
  }
  return statusMap[status] || status;
}

const formatDate = (row, col, date) => {
  if (!date) return '';

  // 尝试将日期字符串转换为 Date 对象
  const d = new Date(date);
  
  // 检查日期是否有效
  if (isNaN(d.getTime())) {
    console.error('无效日期:', date);
    return '无效日期';
  }

  // 格式化为可读的日期格式，例如 'YYYY-MM-DD'
  return d.toISOString().split('T')[0]; // 只返回日期部分
}

onMounted(() => {
  fetchProjects()
  fetchManagers()
})
</script>

<style scoped>
.projects-container {
  padding: 0;
}

.mobile-project-cards {
  display: none;
}

.project-name-cell,
.mobile-project-title {
  display: flex;
  align-items: center;
  gap: 6px;
  min-width: 0;
}

.project-name-text,
.mobile-project-title h3 {
  min-width: 0;
  overflow-wrap: anywhere;
}

.new-project-tag,
.formal-project-tag {
  flex-shrink: 0;
}

.formalize-alert {
  margin-bottom: 18px;
}

/* 项目经理信息样式 */
.manager-info {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.status-tag {
  align-self: flex-start;
}

/* 项目成员信息样式 */
.members-info-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: nowrap;
}

.member-count {
  white-space: nowrap;
  flex-shrink: 0;
}

.resigned-tag {
  flex-shrink: 0;
  display: inline-flex !important;
  align-items: center !important;
  gap: 4px !important;
  white-space: nowrap !important;
}

.resigned-tag :deep(.el-tag__content) {
  display: inline-flex !important;
  align-items: center !important;
  white-space: nowrap !important;
}

.resigned-tag :deep(.el-icon) {
  margin-right: 0 !important;
  font-size: 14px !important;
}

.view-members-btn {
  padding: 0;
  font-size: 12px;
  margin-left: auto;
}

/* 成员详情对话框样式 */
.members-dialog-content {
  max-height: 500px;
  overflow-y: auto;
}

.project-info {
  margin-bottom: 20px;
  padding-bottom: 16px;
  border-bottom: 1px solid #e9ecef;
}

.project-info h3 {
  margin: 0 0 8px 0;
  color: #495057;
}

.project-description {
  margin: 0;
  color: #6c757d;
  font-size: 14px;
}

.current-members h4 {
  margin: 0 0 12px 0;
  color: #495057;
}

.members-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.member-item {
  padding: 12px;
  background-color: #f8f9fa;
  border-radius: 6px;
  border: 1px solid #e9ecef;
}

.member-info {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 4px;
}

.member-name {
  font-weight: 500;
  color: #495057;
}

.member-status-tag {
  margin-left: 8px;
}

.resignation-info {
  font-size: 12px;
  color: #6c757d;
}

.resignation-date {
  font-style: italic;
}

/* 成员历史对话框样式 */
.member-history-content {
  max-height: 600px;
  overflow-y: auto;
}

.member-history-timeline h4 {
  margin: 20px 0 16px 0;
  color: #495057;
}

.history-card {
  margin-bottom: 8px;
}

.history-item {
  padding: 8px 0;
}

.member-change {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.member-info {
  display: flex;
  align-items: center;
  gap: 8px;
}

.action-tag {
  margin-left: 8px;
}

.user-department {
  font-size: 12px;
  color: #6c757d;
  font-weight: normal;
}

.date-info,
.operator-info {
  font-size: 12px;
  color: #6c757d;
}

.join-date {
  color: #28a745;
}

.leave-date {
  color: #dc3545;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .projects-container .oa-page-toolbar-right {
    width: 100%;
  }

  .projects-container .oa-page-toolbar-right :deep(.el-button) {
    width: 100%;
    min-height: 44px;
  }

  .project-filter-form .el-form-item {
    display: block;
    margin: 0 0 12px;
  }

  .project-filter-form :deep(.el-form-item__label) {
    display: block;
    width: auto !important;
    height: auto;
    padding: 0 0 6px;
    line-height: 1.5;
    text-align: left;
  }

  .project-filter-form :deep(.el-form-item__content),
  .project-filter-form :deep(.el-select),
  .project-filter-form :deep(.el-input) {
    display: block;
    width: 100% !important;
  }

  .project-filter-form .project-filter-actions :deep(.el-form-item__content) {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 12px;
  }

  .project-filter-form .project-filter-actions :deep(.el-button) {
    width: 100%;
    min-height: 44px;
    margin-left: 0;
  }

  .desktop-project-table {
    display: none;
  }

  .project-list-surface {
    overflow: visible;
  }

  .mobile-project-cards {
    display: block;
  }

  .mobile-project-cards__list {
    display: grid;
    gap: 12px;
  }

  .mobile-project-card {
    padding: 14px;
    border-bottom: 1px solid var(--oa-border-light);
  }

  .mobile-project-card:last-child {
    border-bottom: 0;
  }

  .mobile-project-card__header {
    display: flex;
    align-items: flex-start;
    justify-content: space-between;
    gap: 12px;
  }

  .mobile-project-card__header h3 {
    margin: 0;
    color: var(--oa-text-primary);
    font-size: var(--oa-font-size-base);
    line-height: 1.45;
    overflow-wrap: anywhere;
  }

  .mobile-project-card__header :deep(.el-tag) {
    flex: 0 0 auto;
  }

  .mobile-project-card__details {
    display: grid;
    grid-template-columns: 72px minmax(0, 1fr);
    gap: 8px 12px;
    margin: 14px 0;
    color: var(--oa-text-regular);
    font-size: var(--oa-font-size-sm);
    line-height: 1.5;
  }

  .mobile-project-card__details dt {
    color: var(--oa-text-secondary);
  }

  .mobile-project-card__details dd {
    min-width: 0;
    margin: 0;
    overflow-wrap: anywhere;
  }

  .mobile-resigned-tag {
    margin-left: 6px;
  }

  .mobile-project-card__actions {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }

  .mobile-project-card__actions :deep(.el-button) {
    width: 100%;
    min-height: 44px;
    margin-left: 0;
  }

  .mobile-project-card__actions :deep(.el-button--info),
  .mobile-project-card__actions :deep(.el-button--danger) {
    grid-column: 1 / -1;
  }

  .members-summary {
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
  }
  
  .member-info {
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
  }
  
  .member-status-tag {
    margin-left: 0;
  }
}

/* 表格样式优化 */
:deep(.el-table .el-table__cell) {
  padding: 8px 0;
}

/* 对话框样式 */
:deep(.el-dialog__body) {
  padding: 20px;
}

:deep(.el-timeline-item__timestamp) {
  font-size: 12px;
  color: #909399;
}

/* 标签样式 */
.el-tag {
  margin-right: 4px;
}

/* 描述列表样式 */
:deep(.el-descriptions__label) {
  font-weight: 500;
}

:deep(.el-descriptions__content) {
  font-weight: 400;
}
</style>
