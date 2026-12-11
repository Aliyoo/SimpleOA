<template>
  <div class="filter-card oa-filter-card">
    <el-form :model="filterForm" inline label-width="84px" class="filter-form-main">
      <el-form-item label="状态">
        <el-select
          v-model="filterForm.status"
          placeholder="选择状态"
          clearable
          multiple
          collapse-tags
          collapse-tags-tooltip
          style="width: 220px"
        >
          <el-option label="待项目经理审批" value="PENDING_MANAGER_APPROVAL" />
          <el-option label="待领导审批" value="PENDING_LEADER_APPROVAL" />
          <el-option label="待财务审查" value="PENDING_FINANCE_REVIEW" />
          <el-option label="已通过" value="APPROVED" />
          <el-option label="已拒绝" value="REJECTED" />
        </el-select>
      </el-form-item>

      <el-form-item label="申请人">
        <el-input
          v-model="filterForm.applicant"
          placeholder="申请人姓名"
          clearable
          style="width: 220px"
        >
          <template #prefix>
            <el-icon><User /></el-icon>
          </template>
        </el-input>
      </el-form-item>

      <el-form-item label="标题关键字">
        <el-input
          v-model="filterForm.keyword"
          placeholder="搜索标题"
          clearable
          style="width: 220px"
        >
          <template #prefix>
            <el-icon><Search /></el-icon>
          </template>
        </el-input>
      </el-form-item>

      <el-form-item class="oa-search-actions finance-filter-actions">
        <el-button type="primary" @click="handleSearch" :icon="Search">
          查询
        </el-button>
        <el-button @click="handleReset" :icon="RefreshLeft">
          重置
        </el-button>
        <el-button link type="primary" class="finance-filter-toggle-btn" @click="toggleAdvanced">
          {{ advancedVisible ? '收起条件' : '展开条件' }}
          <el-icon class="finance-filter-toggle-icon" :class="{ 'is-expanded': advancedVisible }">
            <ArrowDown />
          </el-icon>
        </el-button>
      </el-form-item>
    </el-form>

    <el-collapse-transition>
      <div v-show="advancedVisible" class="finance-filter-advanced">
        <el-form :model="filterForm" inline label-width="84px">
          <el-form-item label="提交时间">
            <el-date-picker
              v-model="filterForm.dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
              style="width: 280px"
            />
          </el-form-item>

          <el-form-item label="金额范围">
            <el-input-number
              v-model="filterForm.minAmount"
              placeholder="最小金额"
              :min="0"
              :precision="2"
              controls-position="right"
              style="width: 130px"
            />
            <span class="amount-separator">-</span>
            <el-input-number
              v-model="filterForm.maxAmount"
              placeholder="最大金额"
              :min="0"
              :precision="2"
              controls-position="right"
              style="width: 130px"
            />
          </el-form-item>

          <el-form-item label="关联项目">
            <el-select
              v-model="filterForm.projectId"
              placeholder="选择项目"
              clearable
              filterable
              style="width: 220px"
            >
              <el-option
                v-for="project in projects"
                :key="project.id"
                :label="project.name"
                :value="project.id"
              />
            </el-select>
          </el-form-item>
        </el-form>
      </div>
    </el-collapse-transition>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { Search, RefreshLeft, User, ArrowDown } from '@element-plus/icons-vue'
import axios from '@/utils/axios'

const filterForm = reactive({
  status: [],
  dateRange: null,
  minAmount: null,
  maxAmount: null,
  applicant: '',
  keyword: '',
  projectId: null
})

const projects = ref([])
const advancedVisible = ref(false)

const emit = defineEmits(['search', 'reset'])

// 加载项目列表
const loadProjects = async () => {
  try {
    // 修复：使用正确的API路径 /api/projects
    const response = await axios.get('/api/projects')
    // 后端直接返回数组，不是 { code, data } 格式
    projects.value = Array.isArray(response.data) ? response.data : (response.data.data || [])
  } catch (error) {
    console.error('加载项目列表失败:', error)
  }
}

// 处理查询
const handleSearch = () => {
  const params = { ...filterForm }

  // 处理日期范围
  if (filterForm.dateRange && filterForm.dateRange.length === 2) {
    params.startDate = filterForm.dateRange[0]
    params.endDate = filterForm.dateRange[1]
  }
  delete params.dateRange

  // 如果金额为空,设置为null
  if (!params.minAmount && params.minAmount !== 0) params.minAmount = null
  if (!params.maxAmount && params.maxAmount !== 0) params.maxAmount = null

  emit('search', params)
}

// 处理重置
const handleReset = () => {
  filterForm.status = []
  filterForm.dateRange = null
  filterForm.minAmount = null
  filterForm.maxAmount = null
  filterForm.applicant = ''
  filterForm.keyword = ''
  filterForm.projectId = null
  emit('reset')
}

const toggleAdvanced = () => {
  advancedVisible.value = !advancedVisible.value
}

onMounted(() => {
  loadProjects()
})
</script>

<style scoped>
.filter-card {
  margin-bottom: 0;
}

.filter-form-main {
  display: flex;
  flex-wrap: nowrap;
  align-items: center;
}

.finance-filter-actions {
  white-space: nowrap;
}

.finance-filter-toggle-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  margin-left: 4px;
}

.finance-filter-toggle-icon {
  transition: transform 0.2s ease;
}

.finance-filter-toggle-icon.is-expanded {
  transform: rotate(180deg);
}

.finance-filter-advanced {
  margin-top: 12px;
  padding-top: 12px;
  border-top: 1px dashed var(--oa-border-light);
}

.amount-separator {
  margin: 0 8px;
  color: var(--oa-text-secondary);
}

:deep(.el-input-number) {
  width: 100%;
}

@media (max-width: 1280px) {
  .filter-form-main {
    flex-wrap: wrap;
  }

  .finance-filter-actions {
    margin-left: 0;
  }
}
</style>
