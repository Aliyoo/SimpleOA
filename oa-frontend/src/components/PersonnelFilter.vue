<template>
  <div class="personnel-filter">
    <!-- 快捷预设 -->
    <div v-if="showPresets" class="preset-container">
      <div class="preset-label">快捷筛选：</div>
      <div class="preset-buttons">
        <el-button
          v-for="preset in presets"
          :key="preset.key"
          :type="activePreset === preset.key ? 'primary' : 'default'"
          size="small"
          @click="applyPreset(preset)"
        >
          {{ preset.label }}
        </el-button>
      </div>
    </div>

    <!-- 筛选表单 -->
    <el-form
      ref="filterFormRef"
      :model="filterForm"
      :inline="inline"
      :label-width="labelWidth"
      class="filter-form"
    >
      <!-- 人员状态 -->
      <el-form-item label="人员状态" prop="statuses">
        <el-select
          v-model="filterForm.statuses"
          multiple
          placeholder="选择状态"
          :collapse-tags="collapseTags"
          :collapse-tags-tooltip="collapseTagsTooltip"
          clearable
          @change="handleFilterChange"
          class="filter-select"
        >
          <el-option
            v-for="status in statusOptions"
            :key="status.value"
            :label="status.label"
            :value="status.value"
          />
        </el-select>
      </el-form-item>

      <!-- 部门 -->
      <el-form-item v-if="showDepartment" label="部门" prop="department">
        <el-select
          v-model="filterForm.department"
          placeholder="选择部门"
          clearable
          filterable
          @change="handleFilterChange"
          class="filter-select"
        >
          <el-option
            v-for="dept in departmentOptions"
            :key="dept.value"
            :label="dept.label"
            :value="dept.value"
          />
        </el-select>
      </el-form-item>

      <!-- 角色 -->
      <el-form-item v-if="showRole" label="角色" prop="roleName">
        <el-select
          v-model="filterForm.roleName"
          placeholder="选择角色"
          clearable
          filterable
          @change="handleFilterChange"
          class="filter-select"
        >
          <el-option
            v-for="role in roleOptions"
            :key="role.value"
            :label="role.label"
            :value="role.value"
          />
        </el-select>
      </el-form-item>

      <!-- 入职日期范围 -->
      <el-form-item v-if="showHireDate" label="入职日期" prop="hireDateRange">
        <el-date-picker
          v-model="filterForm.hireDateRange"
          type="daterange"
          range-separator="至"
          start-placeholder="开始日期"
          end-placeholder="结束日期"
          format="YYYY-MM-DD"
          value-format="YYYY-MM-DD"
          @change="handleDateRangeChange"
          class="date-range-picker"
        />
      </el-form-item>

      <!-- 关键词搜索 -->
      <el-form-item v-if="showKeyword" label="关键词" prop="keyword">
        <el-input
          v-model="filterForm.keyword"
          placeholder="姓名、工号、部门"
          :prefix-icon="Search"
          clearable
          @input="handleKeywordChange"
          @clear="handleFilterChange"
          class="keyword-input"
        />
      </el-form-item>

      <!-- 包含离职人员 -->
      <el-form-item v-if="showIncludeResigned" label="包含离职" prop="includeResigned">
        <el-switch
          v-model="filterForm.includeResigned"
          active-text="是"
          inactive-text="否"
          @change="handleFilterChange"
        />
      </el-form-item>

      <!-- 操作按钮 -->
      <el-form-item v-if="showActions" class="action-buttons">
        <el-button type="primary" @click="handleSearch" :loading="searching">
          <el-icon><Search /></el-icon>
          搜索
        </el-button>
        <el-button @click="handleReset">
          <el-icon><Refresh /></el-icon>
          重置
        </el-button>
        <el-button v-if="showExport" @click="handleExport" :loading="exporting">
          <el-icon><Download /></el-icon>
          导出
        </el-button>
      </el-form-item>
    </el-form>

    <!-- 筛选结果统计 -->
    <div v-if="showStats && filterStats" class="filter-stats">
      <el-descriptions :column="4" size="small" border>
        <el-descriptions-item label="总人数">{{ filterStats.total }}</el-descriptions-item>
        <el-descriptions-item label="在职">{{ filterStats.active }}</el-descriptions-item>
        <el-descriptions-item label="试用期">{{ filterStats.probation }}</el-descriptions-item>
        <el-descriptions-item label="离职">{{ filterStats.resigned }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <!-- 活跃筛选条件显示 -->
    <div v-if="showActiveFilters && activeFilters.length > 0" class="active-filters">
      <div class="active-filters-label">当前筛选条件：</div>
      <div class="active-filters-tags">
        <el-tag
          v-for="filter in activeFilters"
          :key="filter.key"
          closable
          @close="removeFilter(filter.key)"
          class="filter-tag"
        >
          {{ filter.label }}
        </el-tag>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { Search, Refresh, Download } from '@element-plus/icons-vue'
import api from '../utils/axios.js'
import { ElMessage } from 'element-plus'
import { formatRoleLabel, toRoleOption } from '../utils/displayNames'

// ==================== Props ====================
const props = defineProps({
  // 绑定的筛选条件
  modelValue: {
    type: Object,
    default: () => ({})
  },

  // 是否内联显示
  inline: {
    type: Boolean,
    default: true
  },

  // 标签宽度
  labelWidth: {
    type: String,
    default: '80px'
  },

  // 多选标签是否折叠
  collapseTags: {
    type: Boolean,
    default: true
  },

  // 折叠标签提示
  collapseTagsTooltip: {
    type: Boolean,
    default: true
  },

  // 显示控制
  showPresets: {
    type: Boolean,
    default: true
  },

  showDepartment: {
    type: Boolean,
    default: true
  },

  showRole: {
    type: Boolean,
    default: true
  },

  showHireDate: {
    type: Boolean,
    default: true
  },

  showKeyword: {
    type: Boolean,
    default: true
  },

  showIncludeResigned: {
    type: Boolean,
    default: true
  },

  showActions: {
    type: Boolean,
    default: true
  },

  showExport: {
    type: Boolean,
    default: false
  },

  showStats: {
    type: Boolean,
    default: false
  },

  showActiveFilters: {
    type: Boolean,
    default: true
  },

  // 自动搜索（输入时自动触发）
  autoSearch: {
    type: Boolean,
    default: true
  },

  // 搜索防抖延迟（毫秒）
  searchDelay: {
    type: Number,
    default: 500
  }
})

// ==================== Emits ====================
const emit = defineEmits([
  'update:modelValue',
  'search',
  'reset',
  'export',
  'filter-change',
  'preset-change'
])

// ==================== Reactive State ====================
const filterFormRef = ref(null)
const searching = ref(false)
const exporting = ref(false)
const activePreset = ref('')
const searchTimer = ref(null)

const filterForm = ref({
  statuses: [],
  department: '',
  roleName: '',
  hireDateRange: null,
  keyword: '',
  includeResigned: false
})

const filterStats = ref(null)
const departmentOptions = ref([])
const roleOptions = ref([])

// 状态选项
const statusOptions = [
  { label: '在职', value: 'ACTIVE' },
  { label: '试用期', value: 'PROBATION' },
  { label: '停职', value: 'SUSPENDED' },
  { label: '离职', value: 'RESIGNED' }
]

// 快捷预设
const presets = [
  {
    key: 'all-active',
    label: '全部在职人员',
    filter: {
      statuses: ['ACTIVE', 'PROBATION'],
      department: '',
      roleName: '',
      hireDateRange: null,
      keyword: '',
      includeResigned: false
    }
  },
  {
    key: 'active-only',
    label: '仅在职',
    filter: {
      statuses: ['ACTIVE'],
      department: '',
      roleName: '',
      hireDateRange: null,
      keyword: '',
      includeResigned: false
    }
  },
  {
    key: 'probation-only',
    label: '仅试用期',
    filter: {
      statuses: ['PROBATION'],
      department: '',
      roleName: '',
      hireDateRange: null,
      keyword: '',
      includeResigned: false
    }
  },
  {
    key: 'all-including-resigned',
    label: '包含离职人员',
    filter: {
      statuses: ['ACTIVE', 'PROBATION', 'RESIGNED'],
      department: '',
      roleName: '',
      hireDateRange: null,
      keyword: '',
      includeResigned: true
    }
  }
]

// ==================== Computed ====================
const activeFilters = computed(() => {
  const filters = []
  
  if (filterForm.value.statuses.length > 0) {
    const statusLabels = filterForm.value.statuses.map(status => 
      statusOptions.find(opt => opt.value === status)?.label || status
    ).join('、')
    filters.push({
      key: 'statuses',
      label: `状态: ${statusLabels}`
    })
  }
  
  if (filterForm.value.department) {
    filters.push({
      key: 'department',
      label: `部门: ${filterForm.value.department}`
    })
  }
  
  if (filterForm.value.roleName) {
    const roleLabel = roleOptions.value.find((role) => role.value === filterForm.value.roleName)?.label ||
      formatRoleLabel(filterForm.value.roleName)
    filters.push({
      key: 'roleName',
      label: `角色: ${roleLabel}`
    })
  }
  
  if (filterForm.value.hireDateRange && filterForm.value.hireDateRange.length === 2) {
    filters.push({
      key: 'hireDateRange',
      label: `入职日期: ${filterForm.value.hireDateRange[0]} 至 ${filterForm.value.hireDateRange[1]}`
    })
  }
  
  if (filterForm.value.keyword) {
    filters.push({
      key: 'keyword',
      label: `关键词: ${filterForm.value.keyword}`
    })
  }
  
  if (filterForm.value.includeResigned) {
    filters.push({
      key: 'includeResigned',
      label: '包含离职人员'
    })
  }
  
  return filters
})

// ==================== Watchers ====================
watch(() => props.modelValue, (newVal) => {
  if (newVal) {
    Object.assign(filterForm.value, newVal)
  }
}, { immediate: true, deep: true })

watch(filterForm, (newVal) => {
  emit('update:modelValue', { ...newVal })
}, { deep: true })

// ==================== Methods ====================

/**
 * 获取部门选项
 */
async function fetchDepartmentOptions() {
  try {
    // 这里应该调用实际的API获取部门列表
    // 暂时使用模拟数据
    departmentOptions.value = [
      { label: '技术部', value: '技术部' },
      { label: '产品部', value: '产品部' },
      { label: '运营部', value: '运营部' },
      { label: '市场部', value: '市场部' },
      { label: '人事部', value: '人事部' },
      { label: '财务部', value: '财务部' }
    ]
  } catch (error) {
    console.error('获取部门列表失败:', error)
  }
}

/**
 * 获取角色选项
 */
async function fetchRoleOptions() {
  try {
    const response = await api.get('/api/roles')
    roleOptions.value = response.data.map(toRoleOption)
  } catch (error) {
    console.error('获取角色列表失败:', error)
    ElMessage.error('获取角色列表失败: ' + error.message)
  }
}

/**
 * 应用预设筛选条件
 */
function applyPreset(preset) {
  activePreset.value = preset.key
  Object.assign(filterForm.value, preset.filter)
  emit('preset-change', preset)
  
  if (props.autoSearch) {
    handleSearch()
  }
}

/**
 * 处理筛选条件变更
 */
function handleFilterChange() {
  // 清除预设状态
  activePreset.value = ''
  
  emit('filter-change', { ...filterForm.value })
  
  if (props.autoSearch) {
    // 防抖搜索
    if (searchTimer.value) {
      clearTimeout(searchTimer.value)
    }
    searchTimer.value = setTimeout(() => {
      handleSearch()
    }, props.searchDelay)
  }
}

/**
 * 处理日期范围变更
 */
function handleDateRangeChange(dateRange) {
  filterForm.value.hireDateRange = dateRange
  handleFilterChange()
}

/**
 * 处理关键词变更
 */
function handleKeywordChange(keyword) {
  filterForm.value.keyword = keyword
  handleFilterChange()
}

/**
 * 执行搜索
 */
function handleSearch() {
  searching.value = true
  
  // 构建搜索参数
  const searchParams = {
    ...filterForm.value,
    hireDateFrom: filterForm.value.hireDateRange?.[0] || null,
    hireDateTo: filterForm.value.hireDateRange?.[1] || null
  }
  
  // 移除hireDateRange，使用hireDateFrom和hireDateTo
  delete searchParams.hireDateRange
  
  emit('search', searchParams)
  
  // 模拟搜索延迟
  setTimeout(() => {
    searching.value = false
  }, 500)
}

/**
 * 重置筛选条件
 */
function handleReset() {
  activePreset.value = ''
  filterForm.value = {
    statuses: [],
    department: '',
    roleName: '',
    hireDateRange: null,
    keyword: '',
    includeResigned: false
  }
  
  filterStats.value = null
  
  emit('reset')
  
  if (props.autoSearch) {
    handleSearch()
  }
}

/**
 * 导出数据
 */
function handleExport() {
  exporting.value = true
  
  const exportParams = {
    ...filterForm.value,
    hireDateFrom: filterForm.value.hireDateRange?.[0] || null,
    hireDateTo: filterForm.value.hireDateRange?.[1] || null
  }
  
  delete exportParams.hireDateRange
  
  emit('export', exportParams)
  
  // 模拟导出延迟
  setTimeout(() => {
    exporting.value = false
  }, 2000)
}

/**
 * 移除单个筛选条件
 */
function removeFilter(filterKey) {
  switch (filterKey) {
    case 'statuses':
      filterForm.value.statuses = []
      break
    case 'department':
      filterForm.value.department = ''
      break
    case 'roleName':
      filterForm.value.roleName = ''
      break
    case 'hireDateRange':
      filterForm.value.hireDateRange = null
      break
    case 'keyword':
      filterForm.value.keyword = ''
      break
    case 'includeResigned':
      filterForm.value.includeResigned = false
      break
  }
  
  handleFilterChange()
}

/**
 * 更新筛选统计
 */
function updateFilterStats(stats) {
  filterStats.value = stats
}

/**
 * 获取当前筛选条件
 */
function getFilterParams() {
  return {
    ...filterForm.value,
    hireDateFrom: filterForm.value.hireDateRange?.[0] || null,
    hireDateTo: filterForm.value.hireDateRange?.[1] || null
  }
}

/**
 * 设置筛选条件
 */
function setFilterParams(params) {
  Object.assign(filterForm.value, params)
  
  // 处理日期范围
  if (params.hireDateFrom && params.hireDateTo) {
    filterForm.value.hireDateRange = [params.hireDateFrom, params.hireDateTo]
  }
}

// ==================== Lifecycle ====================
onMounted(() => {
  fetchDepartmentOptions()
  fetchRoleOptions()
  
  // 应用默认预设
  if (props.showPresets && presets.length > 0) {
    applyPreset(presets[0])
  }
})

// ==================== Expose ====================
defineExpose({
  handleSearch,
  handleReset,
  updateFilterStats,
  getFilterParams,
  setFilterParams,
  applyPreset
})
</script>

<style scoped>
.personnel-filter {
  width: 100%;
}

.preset-container {
  margin-bottom: 16px;
  padding: 12px;
  background-color: #f8f9fa;
  border-radius: 6px;
  border: 1px solid #e9ecef;
}

.preset-label {
  font-size: 14px;
  font-weight: 500;
  color: #495057;
  margin-bottom: 8px;
}

.preset-buttons {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.filter-form {
  width: 100%;
}

.filter-select {
  min-width: 150px;
}

.date-range-picker {
  width: 240px;
}

.keyword-input {
  min-width: 200px;
}

.action-buttons {
  margin-left: auto;
}

.filter-stats {
  margin-top: 16px;
}

.active-filters {
  margin-top: 12px;
  padding: 8px 0;
}

.active-filters-label {
  font-size: 12px;
  color: #6c757d;
  margin-bottom: 6px;
}

.active-filters-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.filter-tag {
  margin: 0;
}

/* 响应式设计 */
@media (max-width: 1200px) {
  .filter-form {
    display: block;
  }
  
  .filter-form :deep(.el-form-item) {
    display: block;
    margin-bottom: 12px;
  }
  
  .filter-select,
  .date-range-picker,
  .keyword-input {
    width: 100%;
  }
}

@media (max-width: 768px) {
  .preset-buttons {
    flex-direction: column;
  }
  
  .preset-buttons .el-button {
    width: 100%;
  }
  
  .active-filters-tags {
    flex-direction: column;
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

/* 按钮组样式 */
.action-buttons :deep(.el-form-item__content) {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

/* 统计信息样式 */
:deep(.el-descriptions__label) {
  font-weight: 500;
}

:deep(.el-descriptions__content) {
  font-weight: 600;
  color: #495057;
}
</style>
