<template>
  <div class="user-management-container oa-page-container">
    <div class="oa-page-content">
    <div class="oa-page-toolbar">
      <div class="oa-page-toolbar-left"></div>
      <div class="oa-page-toolbar-right">
        <el-button type="primary" @click="showAddDialog">添加用户</el-button>
        <el-button @click="handleViewStatusHistory" :disabled="!selectedUser">查看状态历史</el-button>
      </div>
    </div>
    
    <!-- 筛选器 -->
    <div class="filter-section oa-filter-card">
      <PersonnelFilter
        v-model="filterParams"
        :show-presets="true"
        :show-department="true"
        :show-role="true"
        :show-hire-date="false"
        :show-keyword="true"
        :show-include-resigned="true"
        :show-export="false"
        :show-stats="true"
        :auto-search="true"
        @search="handleFilterSearch"
        @reset="handleFilterReset"
        @filter-change="handleFilterChange"
        ref="personnelFilterRef"
      />
    </div>

    <div class="oa-table-card">
    <BaseTable
      :data="filteredUserList"
      :columns="columns"
      row-key="id"
      show-selection
      @selection-change="handleSelectionChange"
    >
      <template #personnelStatus="{ row }">
        <el-tag :type="getStatusTagType(row.personnelStatus)" size="small">
          {{ getStatusDisplayName(row.personnelStatus) }}
        </el-tag>
      </template>
      <template #resignationInfo="{ row }">
        <div v-if="row.personnelStatus === 'RESIGNED'" class="resignation-info">
          <div class="resignation-date">
            <el-icon><Calendar /></el-icon>
            {{ formatDate(row.resignationDate) }}
          </div>
          <div v-if="row.resignationReason" class="resignation-reason">
            <el-tooltip :content="row.resignationReason" placement="top">
              <span class="reason-text">{{ truncateText(row.resignationReason, 20) }}</span>
            </el-tooltip>
          </div>
        </div>
        <span v-else class="no-resignation-info">-</span>
      </template>
      <template #enabled="{ row }">
        <el-switch
          v-model="row.enabled"
          :active-value="1"
          :inactive-value="0"
          active-text="启用"
          inactive-text="禁用"
          :loading="row.statusLoading"
          :before-change="() => confirmEnabledStatusChange(row)"
        />
      </template>
      <template #roles="{ row }">
        <template v-if="row.roles && row.roles.length > 0">
          <el-tag v-for="role in row.roles" :key="role.id" :title="role.name" style="margin-right: 5px">
            {{ formatRoleLabel(role) }}
          </el-tag>
        </template>
        <span v-else style="color: #909399">暂无角色</span>
      </template>
      <template #action="{ row }">
        <el-button size="small" @click="handleEdit(row)">编辑</el-button>
        <el-button size="small" type="warning" @click="handleChangePersonnelStatus(row)">状态变更</el-button>
        <el-button size="small" @click="handleAssignRoles(row)">分配角色</el-button>
        <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
      </template>
    </BaseTable>
    </div>

    <el-dialog v-model="dialogVisible" :title="dialogTitle" @closed="onDialogClosed">
      <el-form ref="userFormRef" :model="userForm" :rules="rules" label-width="100px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="userForm.username" :disabled="isEdit" />
        </el-form-item>
        <el-form-item v-if="!isEdit" label="密码" prop="password">
          <el-input v-model="userForm.password" type="password" />
        </el-form-item>
        <el-form-item v-else label="密码" prop="newPassword">
          <el-input v-model="userForm.newPassword" type="password" placeholder="留空则不修改密码" />
        </el-form-item>
        <el-form-item label="真实姓名" prop="realName">
          <el-input v-model="userForm.realName" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="userForm.email" />
        </el-form-item>
        <el-form-item label="电话" prop="phoneNumber">
          <el-input v-model="userForm.phoneNumber" />
        </el-form-item>
        <el-form-item label="状态" prop="enabled">
          <el-select v-model="userForm.enabled" placeholder="请选择状态">
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitForm">确认</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="roleDialogVisible" title="分配角色" @closed="onRoleDialogClosed">
      <el-form ref="roleAssignFormRef" :model="roleForm" label-width="100px">
        <el-form-item label="用户名">
          <el-input v-model="roleForm.username" disabled />
        </el-form-item>
        <el-form-item label="角色分配" prop="roles">
          <el-select v-model="roleForm.roles" multiple placeholder="请选择角色" style="width: 100%">
            <el-option v-for="role in roleList" :key="role.id" :label="formatRoleLabel(role)" :value="role.id" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="roleDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitRoleForm">确认</el-button>
      </template>
    </el-dialog>

    <!-- 人员状态变更对话框 -->
    <el-dialog v-model="statusChangeDialogVisible" title="人员状态变更" @closed="onStatusChangeDialogClosed">
      <el-form ref="statusChangeFormRef" :model="statusChangeForm" :rules="statusChangeRules" label-width="100px">
        <el-form-item label="用户名">
          <el-input v-model="statusChangeForm.username" disabled />
        </el-form-item>
        <el-form-item label="当前状态">
          <el-tag :type="getStatusTagType(statusChangeForm.currentStatus)">
            {{ getStatusDisplayName(statusChangeForm.currentStatus) }}
          </el-tag>
        </el-form-item>
        <el-form-item label="新状态" prop="newStatus">
          <el-select v-model="statusChangeForm.newStatus" placeholder="请选择新状态">
            <el-option
              v-for="status in personnelStatusOptions"
              :key="status.value"
              :label="status.label"
              :value="status.value"
            />
          </el-select>
        </el-form-item>
        <el-form-item 
          v-if="statusChangeForm.newStatus === 'RESIGNED'" 
          label="离职原因" 
          prop="resignationReason"
        >
          <el-input
            v-model="statusChangeForm.resignationReason"
            type="textarea"
            :rows="3"
            placeholder="请输入离职原因"
            maxlength="500"
            show-word-limit
          />
        </el-form-item>
        <el-form-item 
          v-if="statusChangeForm.newStatus === 'RESIGNED'" 
          label="离职日期" 
          prop="resignationDate"
        >
          <el-date-picker
            v-model="statusChangeForm.resignationDate"
            type="date"
            placeholder="选择离职日期"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
          />
        </el-form-item>
        <el-form-item label="变更原因" prop="changeReason">
          <el-input
            v-model="statusChangeForm.changeReason"
            type="textarea"
            :rows="2"
            placeholder="请输入状态变更原因"
            maxlength="200"
            show-word-limit
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="statusChangeDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitStatusChangeForm" :loading="statusChangeLoading">确认变更</el-button>
      </template>
    </el-dialog>

    <!-- 状态历史查看对话框 -->
    <el-dialog v-model="statusHistoryDialogVisible" title="用户状态变更历史" width="800px">
      <div v-if="selectedUser" class="status-history-header">
        <el-descriptions :column="2" border>
          <el-descriptions-item label="用户名">{{ selectedUser.username }}</el-descriptions-item>
          <el-descriptions-item label="真实姓名">{{ selectedUser.realName }}</el-descriptions-item>
          <el-descriptions-item label="当前状态">
            <el-tag :type="getStatusTagType(selectedUser.personnelStatus)">
              {{ getStatusDisplayName(selectedUser.personnelStatus) }}
            </el-tag>
          </el-descriptions-item>
          <el-descriptions-item label="入职日期">{{ formatDate(selectedUser.hireDate) }}</el-descriptions-item>
        </el-descriptions>
      </div>
      
      <div class="status-history-content">
        <el-timeline v-if="statusHistory.length > 0">
          <el-timeline-item
            v-for="(record, index) in statusHistory"
            :key="record.id"
            :timestamp="formatDateTime(record.createdAt)"
            placement="top"
            :type="getTimelineType(record.newStatus)"
          >
            <el-card class="history-card">
              <div class="history-item">
                <div class="status-change">
                  <span class="from-status">
                    <el-tag v-if="record.oldStatus" :type="getStatusTagType(record.oldStatus)" size="small">
                      {{ getStatusDisplayName(record.oldStatus) }}
                    </el-tag>
                    <span v-else class="initial-status">初始状态</span>
                  </span>
                  <el-icon class="arrow-icon"><ArrowRight /></el-icon>
                  <span class="to-status">
                    <el-tag :type="getStatusTagType(record.newStatus)" size="small">
                      {{ getStatusDisplayName(record.newStatus) }}
                    </el-tag>
                  </span>
                </div>
                <div v-if="record.changeReason" class="change-reason">
                  <strong>变更原因：</strong>{{ record.changeReason }}
                </div>
                <div class="operator-info">
                  <strong>操作人：</strong>{{ record.operatorName || '系统' }}
                </div>
              </div>
            </el-card>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else description="暂无状态变更记录" />
      </div>
      
      <template #footer>
        <el-button @click="statusHistoryDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, nextTick, computed } from 'vue'
import api from '../utils/axios.js'
import { ElMessage, ElMessageBox } from 'element-plus'
import { Calendar, ArrowRight } from '@element-plus/icons-vue'
import PersonnelFilter from '../components/PersonnelFilter.vue'
import BaseTable from '@/components/BaseTable.vue'
import { buildUserPayload } from '@/utils/userPayload'
import { formatRoleLabel } from '@/utils/displayNames'

const userList = ref([])
const filteredUserList = ref([])
const roleList = ref([])
const dialogVisible = ref(false)
const roleDialogVisible = ref(false)
const statusChangeDialogVisible = ref(false)
const statusHistoryDialogVisible = ref(false)
const dialogTitle = ref('')
const isEdit = ref(false)
const userFormRef = ref(null)
const roleAssignFormRef = ref(null)
const statusChangeFormRef = ref(null)
const personnelFilterRef = ref(null)
const selectedUser = ref(null)
const statusHistory = ref([])
const statusChangeLoading = ref(false)

const columns = [
  { prop: 'username', label: '用户名', width: 120 },
  { prop: 'realName', label: '真实姓名', width: 120 },
  { prop: 'email', label: '邮箱', width: 180 },
  { prop: 'phoneNumber', label: '电话', width: 130 },
  { prop: 'personnelStatus', label: '人员状态', width: 120, slot: 'personnelStatus' },
  { prop: 'resignationInfo', label: '离职信息', width: 200, slot: 'resignationInfo' },
  { prop: 'enabled', label: '启用状态', width: 120, slot: 'enabled' },
  { prop: 'roles', label: '角色', width: 200, slot: 'roles' },
  { prop: 'action', label: '操作', width: 280, fixed: 'right', slot: 'action' }
]

// 筛选参数
const filterParams = ref({
  statuses: [],
  department: '',
  roleName: '',
  keyword: '',
  includeResigned: false
})

const userForm = ref({
  id: null,
  username: '',
  password: '',
  newPassword: '',
  realName: '',
  email: '',
  phoneNumber: '',
  enabled: 1
})

const roleForm = ref({
  id: '',
  username: '',
  roles: []
})

// 状态变更表单
const statusChangeForm = ref({
  userId: null,
  username: '',
  currentStatus: '',
  newStatus: '',
  resignationReason: '',
  resignationDate: '',
  changeReason: ''
})

// 人员状态选项
const personnelStatusOptions = [
  { label: '在职', value: 'ACTIVE' },
  { label: '试用期', value: 'PROBATION' },
  { label: '停职', value: 'SUSPENDED' },
  { label: '离职', value: 'RESIGNED' }
]

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: ['blur', 'change'] }],
  newPassword: [],
  realName: [{ required: true, message: '请输入真实姓名', trigger: 'blur' }],
  email: [
    { required: true, message: '请输入邮箱', trigger: 'blur' },
    { type: 'email', message: '请输入有效的邮箱地址', trigger: ['blur', 'change'] }
  ],
  phoneNumber: [{ required: true, message: '请输入电话', trigger: 'blur' }],
  enabled: [{ required: true, type: 'number', message: '请选择状态', trigger: 'change' }]
}

// 状态变更表单验证规则
const statusChangeRules = {
  newStatus: [{ required: true, message: '请选择新状态', trigger: 'change' }],
  resignationReason: [
    { 
      required: true, 
      message: '离职必须提供离职原因', 
      trigger: 'blur',
      validator: (rule, value, callback) => {
        if (statusChangeForm.value.newStatus === 'RESIGNED' && !value) {
          callback(new Error('离职必须提供离职原因'))
        } else {
          callback()
        }
      }
    }
  ],
  resignationDate: [
    {
      required: true,
      message: '请选择离职日期',
      trigger: 'change',
      validator: (rule, value, callback) => {
        if (statusChangeForm.value.newStatus === 'RESIGNED' && !value) {
          callback(new Error('请选择离职日期'))
        } else {
          callback()
        }
      }
    }
  ],
  changeReason: [{ required: true, message: '请输入变更原因', trigger: 'blur' }]
}

const fetchUsers = async () => {
  try {
    const response = await api.get('/api/users')
    console.log('获取到的用户数据:', response.data) // 添加日志
    userList.value = response.data.map((user) => {
      // 处理enabled字段，确保是数字类型
      let enabledValue = user.enabled
      if (typeof enabledValue === 'string') {
        enabledValue = parseInt(enabledValue, 10)
      } else if (typeof enabledValue === 'boolean') {
        enabledValue = enabledValue ? 1 : 0
      } else if (enabledValue === null || enabledValue === undefined) {
        enabledValue = 0 // 默认为禁用
      }

      console.log(`用户 ${user.username} 的enabled值:`, user.enabled, '->', enabledValue)

      return {
        ...user,
        enabled: enabledValue,
        statusLoading: false,
        // 确保人员状态字段存在
        personnelStatus: user.personnelStatus || 'ACTIVE',
        resignationDate: user.resignationDate || null,
        resignationReason: user.resignationReason || null
      }
    })
    console.log('处理后的用户列表:', userList.value) // 添加日志
    
    // 应用当前筛选条件
    applyFilter()
  } catch (error) {
    ElMessage.error('获取用户列表失败: ' + error.message)
  }
}

// 应用筛选条件
const applyFilter = () => {
  let filtered = [...userList.value]
  
  // 按状态筛选
  if (filterParams.value.statuses && filterParams.value.statuses.length > 0) {
    filtered = filtered.filter(user => 
      filterParams.value.statuses.includes(user.personnelStatus)
    )
  }
  
  // 按部门筛选
  if (filterParams.value.department) {
    filtered = filtered.filter(user => 
      user.department === filterParams.value.department
    )
  }
  
  // 按角色筛选
  if (filterParams.value.roleName) {
    filtered = filtered.filter(user => 
      user.roles && user.roles.some(role => role.name === filterParams.value.roleName)
    )
  }
  
  // 按关键词搜索
  if (filterParams.value.keyword) {
    const keyword = filterParams.value.keyword.toLowerCase()
    filtered = filtered.filter(user => 
      (user.realName && user.realName.toLowerCase().includes(keyword)) ||
      (user.username && user.username.toLowerCase().includes(keyword)) ||
      (user.employeeNumber && user.employeeNumber.toLowerCase().includes(keyword)) ||
      (user.department && user.department.toLowerCase().includes(keyword))
    )
  }
  
  // 是否包含离职人员
  if (!filterParams.value.includeResigned) {
    filtered = filtered.filter(user => user.personnelStatus !== 'RESIGNED')
  }
  
  filteredUserList.value = filtered
  
  // 更新筛选统计
  if (personnelFilterRef.value) {
    const stats = {
      total: filtered.length,
      active: filtered.filter(u => u.personnelStatus === 'ACTIVE').length,
      probation: filtered.filter(u => u.personnelStatus === 'PROBATION').length,
      resigned: filtered.filter(u => u.personnelStatus === 'RESIGNED').length
    }
    personnelFilterRef.value.updateFilterStats(stats)
  }
}

// 筛选相关方法
const handleFilterSearch = (searchParams) => {
  console.log('执行筛选搜索:', searchParams)
  applyFilter()
}

const handleFilterReset = () => {
  console.log('重置筛选条件')
  applyFilter()
}

const handleFilterChange = (filterData) => {
  console.log('筛选条件变更:', filterData)
  applyFilter()
}

// 表格选择相关
const handleSelectionChange = (selection) => {
  selectedUser.value = selection.length > 0 ? selection[0] : null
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

// 获取时间线类型
const getTimelineType = (status) => {
  const typeMap = {
    'ACTIVE': 'success',
    'PROBATION': 'warning',
    'SUSPENDED': 'info',
    'RESIGNED': 'danger'
  }
  return typeMap[status] || 'primary'
}

// 格式化日期
const formatDate = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleDateString('zh-CN')
}

// 格式化日期时间
const formatDateTime = (dateStr) => {
  if (!dateStr) return '-'
  return new Date(dateStr).toLocaleString('zh-CN')
}

// 截断文本
const truncateText = (text, maxLength) => {
  if (!text) return ''
  return text.length > maxLength ? text.substring(0, maxLength) + '...' : text
}

// 处理人员状态变更
const handleChangePersonnelStatus = async (user) => {
  statusChangeForm.value = {
    userId: user.id,
    username: user.username,
    currentStatus: user.personnelStatus,
    newStatus: '',
    resignationReason: '',
    resignationDate: '',
    changeReason: ''
  }
  statusChangeDialogVisible.value = true
  await nextTick()
  statusChangeFormRef.value?.clearValidate()
}

// 提交状态变更
const submitStatusChangeForm = async () => {
  if (!statusChangeFormRef.value) return
  
  await statusChangeFormRef.value.validate(async (valid) => {
    if (valid) {
      statusChangeLoading.value = true
      try {
        const payload = {
          personnelStatus: statusChangeForm.value.newStatus,
          changeReason: statusChangeForm.value.changeReason
        }
        
        // 如果是离职状态，添加离职相关信息
        if (statusChangeForm.value.newStatus === 'RESIGNED') {
          payload.resignationReason = statusChangeForm.value.resignationReason
          payload.resignationDate = statusChangeForm.value.resignationDate
        }
        
        await api.patch(`/api/users/${statusChangeForm.value.userId}/personnel-status`, payload)
        ElMessage.success('状态变更成功')
        statusChangeDialogVisible.value = false
        fetchUsers()
      } catch (error) {
        ElMessage.error('状态变更失败: ' + error.message)
      } finally {
        statusChangeLoading.value = false
      }
    }
  })
}

// 状态变更对话框关闭
const onStatusChangeDialogClosed = () => {
  statusChangeForm.value = {
    userId: null,
    username: '',
    currentStatus: '',
    newStatus: '',
    resignationReason: '',
    resignationDate: '',
    changeReason: ''
  }
}

// 查看状态历史
const handleViewStatusHistory = async () => {
  if (!selectedUser.value) {
    ElMessage.warning('请先选择一个用户')
    return
  }
  
  try {
    const response = await api.get(`/api/users/${selectedUser.value.id}/status-history`)
    statusHistory.value = response.data
    statusHistoryDialogVisible.value = true
  } catch (error) {
    ElMessage.error('获取状态历史失败: ' + error.message)
  }
}

const fetchRoles = async () => {
  try {
    const response = await api.get('/api/roles')
    roleList.value = response.data
  } catch (error) {
    ElMessage.error('获取角色列表失败: ' + error.message)
  }
}

const showAddDialog = async () => {
  isEdit.value = false
  dialogTitle.value = '添加用户'
  userForm.value = {
    id: null,
    username: '',
    password: '',
    newPassword: '',
    realName: '',
    email: '',
    phoneNumber: '',
    enabled: 1
  }
  dialogVisible.value = true
  await nextTick()
  userFormRef.value?.clearValidate()
}

const handleEdit = async (user) => {
  isEdit.value = true
  dialogTitle.value = '编辑用户'
  userForm.value.id = user.id
  userForm.value.username = Array.isArray(user.username) ? user.username[0] || '' : user.username || ''
  userForm.value.password = ''
  userForm.value.newPassword = ''
  userForm.value.realName = Array.isArray(user.realName) ? user.realName[0] || '' : user.realName || ''
  userForm.value.email = Array.isArray(user.email) ? user.email[0] || '' : user.email || ''
  userForm.value.phoneNumber = Array.isArray(user.phoneNumber) ? user.phoneNumber[0] || '' : user.phoneNumber || ''
  userForm.value.enabled = typeof user.enabled === 'string' ? parseInt(user.enabled, 10) : user.enabled
  dialogVisible.value = true
  await nextTick()
  userFormRef.value?.clearValidate()
}

const submitForm = async () => {
  if (!userFormRef.value) return
  await userFormRef.value.validate(async (valid) => {
    if (valid) {
      try {
        const payload = buildUserPayload(userForm.value, isEdit.value)
        if (isEdit.value) {
          await api.put(`/api/users/${payload.id}`, payload)
          ElMessage.success('更新成功')
        } else {
          await api.post('/api/users', payload)
          ElMessage.success('添加成功')
        }
        dialogVisible.value = false
        fetchUsers()
      } catch (error) {
        ElMessage.error('操作失败: ' + error.message)
      }
    }
  })
}

const onDialogClosed = () => {
  // Optional: Reset form fully when dialog closes if needed
  // userFormRef.value?.resetFields();
}

const handleDelete = async (user) => {
  try {
    await ElMessageBox.confirm(`确定要删除用户 "${user.username}" 吗?`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await api.delete(`/api/users/${user.id}`)
    ElMessage.success('删除成功')
    fetchUsers()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败: ' + error.message)
    }
  }
}

const confirmEnabledStatusChange = async (user) => {
  const newEnabledState = user.enabled === 1 ? 0 : 1
  const actionText = newEnabledState === 1 ? '启用' : '禁用'
  try {
    await ElMessageBox.confirm(`确定要${actionText}用户 ${user.username} 吗?`, '提示', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await updateUserEnabledStatus(user, newEnabledState)
    return false
  } catch (error) {
    return false
  }
}

const updateUserEnabledStatus = async (user, newEnabledState) => {
  user.statusLoading = true
  try {
    await api.patch(`/api/users/${user.id}/status`, { enabled: newEnabledState })
    user.enabled = newEnabledState
    ElMessage.success('启用状态更新成功')
  } catch (error) {
    ElMessage.error('启用状态更新失败: ' + error.message)
  } finally {
    user.statusLoading = false
  }
}

const handleAssignRoles = async (user) => {
  if (roleList.value.length === 0) {
    await fetchRoles()
  }
  roleForm.value = {
    id: user.id,
    username: user.username,
    roles: Array.isArray(user.roles) ? user.roles.map((role) => role.id) : []
  }
  roleDialogVisible.value = true
  await nextTick()
  roleAssignFormRef.value?.clearValidate()
}

const submitRoleForm = async () => {
  try {
    await api.put(`/api/users/${roleForm.value.id}/roles`, roleForm.value.roles)
    ElMessage.success('角色分配成功')
    roleDialogVisible.value = false
    fetchUsers()
  } catch (error) {
    ElMessage.error('角色分配失败: ' + error.message)
  }
}

const onRoleDialogClosed = () => {
  // Optional: Reset role assignment form if needed
}

onMounted(() => {
  fetchUsers()
  // Fetch roles initially or defer until assign roles clicked
  // fetchRoles()
})
</script>

<style scoped>
.user-management-container {
  padding: 0;
}

.resignation-info {
  font-size: 12px;
  color: #666;
}

.resignation-date {
  display: flex;
  align-items: center;
  gap: 4px;
  margin-bottom: 4px;
}

.resignation-reason {
  color: #999;
}

.reason-text {
  cursor: pointer;
  text-decoration: underline;
}

.no-resignation-info {
  color: #c0c4cc;
  font-style: italic;
}

.status-history-header {
  margin-bottom: 20px;
}

.status-history-content {
  max-height: 500px;
  overflow-y: auto;
}

.history-card {
  margin-bottom: 8px;
}

.history-item {
  padding: 8px 0;
}

.status-change {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.from-status,
.to-status {
  display: flex;
  align-items: center;
}

.initial-status {
  color: #909399;
  font-style: italic;
}

.arrow-icon {
  color: #409eff;
}

.change-reason,
.operator-info {
  font-size: 12px;
  color: #666;
  margin-bottom: 4px;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .action-section {
    flex-direction: column;
    align-items: stretch;
  }
  
  .resignation-info {
    font-size: 11px;
  }
  
  .status-change {
    flex-direction: column;
    gap: 4px;
    align-items: flex-start;
  }
}

/* 表格样式优化 */
:deep(.el-table .el-table__cell) {
  padding: 8px 0;
}

:deep(.el-table .resignation-info) {
  line-height: 1.4;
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

/* 表单样式 */
:deep(.el-form-item__label) {
  font-weight: 500;
}

:deep(.el-textarea__inner) {
  resize: vertical;
}
</style>
