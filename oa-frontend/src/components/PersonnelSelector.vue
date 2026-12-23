<template>
  <div class="personnel-selector" @input="handleSelectInput" @keydown.esc.capture="handleSearchEscape">
    <!-- 搜索框 -->
    <div v-if="showSearch" class="search-container">
      <el-input
        v-model="searchKeyword"
        placeholder="搜索姓名、工号或部门"
        :prefix-icon="Search"
        clearable
        @input="handleSearch"
        class="search-input"
      />
    </div>

    <!-- 状态筛选器 -->
    <div v-if="showStatusFilter" class="filter-container">
      <el-select
        v-model="selectedStatuses"
        multiple
        placeholder="筛选人员状态"
        collapse-tags
        collapse-tags-tooltip
        @change="handleStatusFilter"
        class="status-filter"
      >
        <el-option
          v-for="status in statusOptions"
          :key="status.value"
          :label="status.label"
          :value="status.value"
        />
      </el-select>
    </div>

    <!-- 人员选择器 -->
    <el-select
      v-model="selectedValue"
      :multiple="multiple"
      :placeholder="placeholder"
      :loading="loading"
      :disabled="disabled"
      :clearable="clearable"
      :collapse-tags="multiple && collapseTags"
      :collapse-tags-tooltip="multiple && collapseTagsTooltip"
      :filterable="filterable"
      :filter-method="filterMethod"
      @change="handleSelectionChange"
      @visible-change="handleVisibleChange"
      class="personnel-select"
    >
      <el-option
        v-for="user in filteredUsers"
        :key="user.id"
        :label="formatUserLabel(user)"
        :value="user.id"
        :disabled="isUserDisabled(user)"
      >
        <div class="user-option">
          <div class="user-info">
            <span class="user-name">{{ user.realName || user.username }}</span>
            <span v-if="showEmployeeNumber && user.employeeNumber" class="employee-number">
              ({{ user.employeeNumber }})
            </span>
            <span v-if="showDepartment && user.department" class="department">
              - {{ user.department }}
            </span>
          </div>
          <div class="user-status">
            <el-tag
              :type="getStatusTagType(user.personnelStatus)"
              size="small"
              class="status-tag"
            >
              {{ getStatusDisplayName(user.personnelStatus) }}
            </el-tag>
          </div>
        </div>
      </el-option>
    </el-select>

    <!-- 已选择人员显示 -->
    <div v-if="showSelectedInfo && selectedUsers.length > 0" class="selected-info">
      <div class="selected-header">
        <span>已选择 {{ selectedUsers.length }} 人</span>
        <el-button v-if="multiple && !disabled" type="text" size="small" @click="clearSelection">
          清空
        </el-button>
      </div>
      <div class="selected-users">
        <el-tag
          v-for="user in selectedUsers"
          :key="user.id"
          :type="getStatusTagType(user.personnelStatus)"
          :closable="!disabled"
          @close="removeUser(user.id)"
          class="selected-user-tag"
        >
          {{ user.realName || user.username }}
          <span v-if="user.personnelStatus !== 'ACTIVE'" class="status-indicator">
            ({{ getStatusDisplayName(user.personnelStatus) }})
          </span>
        </el-tag>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { Search } from '@element-plus/icons-vue'
import api from '../utils/axios.js'
import { ElMessage } from 'element-plus'

// ==================== Props ====================
const props = defineProps({
  // 绑定值
  modelValue: {
    type: [Number, Array],
    default: null
  },

  // 是否多选
  multiple: {
    type: Boolean,
    default: false
  },

  // 占位符
  placeholder: {
    type: String,
    default: '请选择人员'
  },

  // 是否禁用
  disabled: {
    type: Boolean,
    default: false
  },

  // 是否可清空
  clearable: {
    type: Boolean,
    default: true
  },

  // 多选时是否折叠标签
  collapseTags: {
    type: Boolean,
    default: true
  },

  // 折叠标签时是否显示提示
  collapseTagsTooltip: {
    type: Boolean,
    default: true
  },

  // 是否可搜索
  filterable: {
    type: Boolean,
    default: true
  },

  // 是否显示搜索框
  showSearch: {
    type: Boolean,
    default: true
  },

  // 是否显示状态筛选器
  showStatusFilter: {
    type: Boolean,
    default: true
  },

  // 是否显示工号
  showEmployeeNumber: {
    type: Boolean,
    default: true
  },

  // 是否显示部门
  showDepartment: {
    type: Boolean,
    default: true
  },

  // 是否显示已选择信息
  showSelectedInfo: {
    type: Boolean,
    default: false
  },

  // 包含的人员状态（默认只包含活跃和试用期）
  includeStatuses: {
    type: Array,
    default: () => ['ACTIVE', 'PROBATION']
  },

  // 是否包含离职人员
  includeResigned: {
    type: Boolean,
    default: false
  },

  // 排除的用户ID列表
  excludeUserIds: {
    type: Array,
    default: () => []
  },

  // 自定义筛选函数
  customFilter: {
    type: Function,
    default: null
  }
})

// ==================== Emits ====================
const emit = defineEmits([
  'update:modelValue',
  'change',
  'selection-change',
  'search',
  'filter-change'
])

// ==================== Reactive State ====================
const loading = ref(false)
const allUsers = ref([])
const additionalUsers = ref([]) // 存储不在 allUsers 中但已被选中的用户（如离职用户）
const searchKeyword = ref('')
const selectedStatuses = ref([])
const selectedValue = ref(props.multiple ? [] : null)

// 状态选项
const statusOptions = [
  { label: '在职', value: 'ACTIVE' },
  { label: '试用期', value: 'PROBATION' },
  { label: '停职', value: 'SUSPENDED' },
  { label: '离职', value: 'RESIGNED' }
]

// ==================== Computed ====================
const filteredUsers = computed(() => {
  let users = allUsers.value

  // 辅助函数：获取用户的有效状态（将 null/undefined 视为 ACTIVE）
  const getEffectiveStatus = (user) => {
    return user.personnelStatus || 'ACTIVE'
  }

  // 按状态筛选
  if (selectedStatuses.value.length > 0) {
    users = users.filter(user => selectedStatuses.value.includes(getEffectiveStatus(user)))
  } else {
    // 使用默认包含状态
    const includeStatusList = props.includeResigned 
      ? [...props.includeStatuses, 'RESIGNED']
      : props.includeStatuses
    users = users.filter(user => includeStatusList.includes(getEffectiveStatus(user)))
  }

  // 排除指定用户
  if (props.excludeUserIds.length > 0) {
    users = users.filter(user => !props.excludeUserIds.includes(user.id))
  }

  // 搜索筛选
  if (searchKeyword.value) {
    const keyword = searchKeyword.value.toLowerCase()
    users = users.filter(user => {
      const name = (user.realName || user.username || '').toLowerCase()
      const employeeNumber = (user.employeeNumber || '').toLowerCase()
      const department = (user.department || '').toLowerCase()
      return name.includes(keyword) || 
             employeeNumber.includes(keyword) || 
             department.includes(keyword)
    })
  }

  // 自定义筛选
  if (props.customFilter) {
    users = users.filter(props.customFilter)
  }

  return users
})

const selectedUsers = computed(() => {
  // 合并 allUsers 和 additionalUsers 以确保能找到所有已选用户
  const allAvailableUsers = [...allUsers.value, ...additionalUsers.value]
  
  if (!props.multiple) {
    const user = allAvailableUsers.find(u => u.id === selectedValue.value)
    return user ? [user] : []
  }
  return allAvailableUsers.filter(u => selectedValue.value.includes(u.id))
})

// ==================== Watchers ====================
watch(() => props.modelValue, (newVal) => {
  selectedValue.value = newVal
  const hasValue = props.multiple
    ? Array.isArray(newVal) && newVal.length > 0
    : newVal !== null && newVal !== undefined
  if (hasValue && allUsers.value.length === 0) {
    fetchUsers()
  }
}, { immediate: true })

watch(selectedValue, (newVal) => {
  emit('update:modelValue', newVal)
  emit('change', newVal)
  emit('selection-change', selectedUsers.value)
})

watch(() => props.includeStatuses, () => {
  fetchUsers()
}, { deep: true })

watch(() => props.includeResigned, () => {
  fetchUsers()
})

// ==================== Methods ====================

/**
 * 获取用户列表
 */
async function fetchUsers() {
  loading.value = true
  try {
    // 构建查询参数
    const params = new URLSearchParams()
    
    // 添加状态参数
    const includeStatusList = props.includeResigned 
      ? [...props.includeStatuses, 'RESIGNED']
      : props.includeStatuses
    
    includeStatusList.forEach(status => {
      params.append('statuses', status)
    })

    const response = await api.get(`/api/users/assignable?${params.toString()}`)
    allUsers.value = response.data || []
    
    // 加载用户后，检查并获取缺失的已选用户
    await fetchMissingUsers()
  } catch (error) {
    console.error('获取用户列表失败:', error)
    ElMessage.error('获取用户列表失败: ' + error.message)
    allUsers.value = []
  } finally {
    loading.value = false
  }
}

/**
 * 获取不在 allUsers 中的已选用户信息
 * 用于处理离职用户或其他非活跃状态用户的显示
 */
async function fetchMissingUsers() {
  const selectedIds = props.multiple 
    ? (selectedValue.value || []) 
    : (selectedValue.value ? [selectedValue.value] : [])
  
  if (selectedIds.length === 0) return
  
  // 找出不在 allUsers 中的用户ID
  const existingIds = new Set(allUsers.value.map(u => u.id))
  const missingIds = selectedIds.filter(id => !existingIds.has(id))
  
  if (missingIds.length === 0) {
    additionalUsers.value = []
    return
  }
  
  try {
    // 批量获取缺失用户的信息
    const promises = missingIds.map(id => api.get(`/api/users/${id}`))
    const responses = await Promise.all(promises)
    additionalUsers.value = responses.map(res => res.data).filter(Boolean)
  } catch (error) {
    console.error('获取缺失用户信息失败:', error)
    additionalUsers.value = []
  }
}

/**
 * 处理搜索
 */
function handleSearch(keyword) {
  emit('search', keyword)
}

/**
 * 处理状态筛选
 */
function handleStatusFilter(statuses) {
  emit('filter-change', { statuses })
}

/**
 * 处理选择变更
 */
function handleSelectionChange(value) {
  // 已在watcher中处理
}

/**
 * 处理下拉框显示状态变更
 */
function handleVisibleChange(visible) {
  if (visible && allUsers.value.length === 0) {
    fetchUsers()
  }
  if (!visible && !props.showSearch) {
    searchKeyword.value = ''
  }
}

/**
 * 格式化用户标签
 */
function formatUserLabel(user) {
  let label = user.realName || user.username
  if (props.showEmployeeNumber && user.employeeNumber) {
    label += ` (${user.employeeNumber})`
  }
  if (props.showDepartment && user.department) {
    label += ` - ${user.department}`
  }
  return label
}

/**
 * 判断用户是否禁用
 */
function isUserDisabled(user) {
  // 可以根据业务需求添加禁用逻辑
  return false
}

/**
 * 获取状态标签类型
 */
function getStatusTagType(status) {
  const typeMap = {
    'ACTIVE': 'success',
    'PROBATION': 'warning',
    'SUSPENDED': 'danger',
    'RESIGNED': 'info'
  }
  // 将 null/undefined 视为 ACTIVE
  return typeMap[status || 'ACTIVE'] || 'success'
}

/**
 * 获取状态显示名称
 */
function getStatusDisplayName(status) {
  const nameMap = {
    'ACTIVE': '在职',
    'PROBATION': '试用期',
    'SUSPENDED': '停职',
    'RESIGNED': '离职'
  }
  // 将 null/undefined 视为 ACTIVE
  return nameMap[status || 'ACTIVE'] || '在职'
}

/**
 * 自定义筛选方法。隐藏外部搜索框时以原生 input/Esc 事件同步关键词，
 * 避免 el-select 在 Esc 后因 previousQuery 缓存跳过回调。
 */
function filterMethod() {
  return true
}

function handleSelectInput(event) {
  if (!props.showSearch && event.target instanceof HTMLInputElement) {
    searchKeyword.value = event.target.value
  }
}

function handleSearchEscape(event) {
  if (!props.showSearch) {
    searchKeyword.value = ''
    event.target?.blur?.()
  }
}

/**
 * 移除用户
 */
function removeUser(userId) {
  if (props.disabled) {
    return
  }
  if (props.multiple) {
    const newValue = selectedValue.value.filter(id => id !== userId)
    selectedValue.value = newValue
  }
}

/**
 * 清空选择
 */
function clearSelection() {
  selectedValue.value = props.multiple ? [] : null
}

/**
 * 刷新用户列表
 */
function refresh() {
  fetchUsers()
}

/**
 * 获取选中的用户对象
 */
function getSelectedUsers() {
  return selectedUsers.value
}

// ==================== Lifecycle ====================
onMounted(async () => {
  // 初始化状态筛选器
  if (props.includeStatuses.length > 0) {
    selectedStatuses.value = [...props.includeStatuses]
  }
  
  // 如果有初始值，立即加载用户列表
  const hasInitialValue = props.multiple 
    ? (Array.isArray(props.modelValue) && props.modelValue.length > 0)
    : (props.modelValue !== null && props.modelValue !== undefined)
  
  if (hasInitialValue) {
    await fetchUsers()
  }
})

// ==================== Expose ====================
defineExpose({
  refresh,
  getSelectedUsers,
  clearSelection
})
</script>

<style scoped>
.personnel-selector {
  width: 100%;
}

.search-container {
  margin-bottom: 8px;
}

.search-input {
  width: 100%;
}

.filter-container {
  margin-bottom: 8px;
}

.status-filter {
  width: 100%;
}

.personnel-select {
  width: 100%;
}

.user-option {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
}

.user-info {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 4px;
}

.user-name {
  font-weight: 500;
}

.employee-number {
  color: #909399;
  font-size: 12px;
}

.department {
  color: #606266;
  font-size: 12px;
}

.user-status {
  flex-shrink: 0;
}

.status-tag {
  font-size: 10px;
  height: 18px;
  line-height: 16px;
}

.selected-info {
  margin-top: 10px;
  padding: 12px;
  background: linear-gradient(135deg, #f8fafc 0%, #f1f5f9 100%);
  border-radius: 8px;
  border: 1px solid #e2e8f0;
}

.selected-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
  font-size: 13px;
  font-weight: 500;
  color: #475569;
}

.selected-header span:first-child::before {
  content: '✓';
  margin-right: 6px;
  color: #10b981;
  font-weight: bold;
}

.selected-users {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.selected-user-tag {
  margin: 0;
  border-radius: 6px;
  font-size: 12px;
  padding: 4px 10px;
  transition: all 0.2s ease;
}

.selected-user-tag:hover {
  transform: translateY(-1px);
  box-shadow: 0 2px 4px rgba(0, 0, 0, 0.1);
}

.status-indicator {
  font-size: 10px;
  opacity: 0.75;
  margin-left: 2px;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .user-option {
    flex-direction: column;
    align-items: flex-start;
    gap: 4px;
  }
  
  .user-status {
    align-self: flex-end;
  }
  
  .selected-info {
    padding: 10px;
  }
  
  .selected-users {
    gap: 4px;
  }
}
</style>
