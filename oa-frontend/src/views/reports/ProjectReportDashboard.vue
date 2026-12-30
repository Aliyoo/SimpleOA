<template>
  <div class="project-report-dashboard oa-page-container">
    <div class="oa-page-content">
      <!-- 搜索与控制区域 -->
      <div class="search-section oa-filter-card">
        <el-form :inline="true" label-width="80px">
          <el-form-item label="项目选择">
            <el-select v-model="selectedProjectId" placeholder="请选择项目" style="width: 240px">
              <el-option
                v-for="proj in projectList"
                :key="proj.id"
                :label="proj.name"
                :value="proj.id">
              </el-option>
            </el-select>
          </el-form-item>
          <el-form-item label="时间范围">
            <OaDateRangePicker
              v-model="dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              value-format="YYYY-MM-DD"
              style="width: 280px"
              :clearable="false"
            />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="fetchData" :disabled="!selectedProjectId || !dateRange">查询分析</el-button>
            <el-button
              type="success"
              :loading="exporting"
              :disabled="!selectedProjectId || !dateRange"
              @click="exportExcel"
            >
              导出 Excel
            </el-button>
          </el-form-item>
        </el-form>
      </div>

      <div v-if="loading" style="text-align: center; margin-top: 50px;">
        <el-icon class="is-loading" :size="48"><Loading /></el-icon>
        <p>数据加载中...</p>
      </div>

      <template v-else-if="hrReport && expenseReport">
        <!-- 概览卡片 -->
        <el-row :gutter="20" class="summary-cards">
          <el-col :xs="24" :sm="24" :md="12" :span="12" class="report-grid-col">
            <el-card class="summary-card hr-summary">
              <div class="card-title">总人力投入工时</div>
              <div class="card-value">{{ hrReport.totalHours?.toFixed(1) || 0 }} 小时</div>
              <div class="card-desc">
                估算人力成本: ￥{{ hrReport.totalEstimatedCost?.toFixed(2) || 0 }}
                <span v-if="hrReport.hourlyRate">（参考时薪 ￥{{ hrReport.hourlyRate }}/小时）</span>
              </div>
            </el-card>
          </el-col>
          <el-col :xs="24" :sm="24" :md="12" :span="12" class="report-grid-col">
            <el-card class="summary-card expense-summary">
              <div class="card-title">实际报单开销金额</div>
              <div class="card-value">￥{{ expenseReport.totalExpense?.toFixed(2) || 0 }}</div>
              <div class="card-desc">（已审批通过的分摊开销）</div>
            </el-card>
          </el-col>
        </el-row>

        <el-row :gutter="20" class="report-detail-row" style="margin-top: 20px;">
          <!-- 人力投入明细 -->
          <el-col :xs="24" :sm="24" :md="12" :span="12" class="report-grid-col">
            <el-card class="oa-section-card">
              <template #header>
                <div class="oa-section-header">
                  <h3 class="oa-section-title">各成员人力明细</h3>
                </div>
              </template>
              <el-table :data="formattedUserSummary" style="width: 100%" height="300">
                <el-table-column prop="username" label="姓名" min-width="120" />
                <el-table-column prop="hours" label="投入工时 (h)" width="120">
                  <template #default="{row}">
                    {{ row.hours?.toFixed(1) }}
                  </template>
                </el-table-column>
                <el-table-column prop="cost" label="估算成本 (元)" width="120">
                  <template #default="{row}">
                    {{ row.cost?.toFixed(2) }}
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </el-col>
          
          <!-- 费用开销分类明细 -->
          <el-col :xs="24" :sm="24" :md="12" :span="12" class="report-grid-col">
            <el-card class="oa-section-card">
              <template #header>
                <div class="oa-section-header">
                  <h3 class="oa-section-title">开销项目分类</h3>
                </div>
              </template>
              <el-table :data="formattedCategorySummary" style="width: 100%" height="300">
                <el-table-column prop="category" label="费用类别" min-width="120" />
                <el-table-column prop="amount" label="金额 (元)" width="180">
                  <template #default="{row}">
                    ￥{{ row.amount?.toFixed(2) }}
                  </template>
                </el-table-column>
              </el-table>
            </el-card>
          </el-col>
        </el-row>

      </template>
      <div v-else-if="!loading && (selectedProjectId || dateRange)" style="text-align: center; margin-top: 50px; color: #909399;">
        点击「查询分析」大盘将为您渲染项目相关的报表数据
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import api from '@/utils/axios'
import { ElMessage } from 'element-plus'
import { Loading } from '@element-plus/icons-vue'
import { formatRoleLabel } from '@/utils/displayNames'
import OaDateRangePicker from '@/components/OaDateRangePicker.vue'

const route = useRoute()
const projectList = ref([])
const selectedProjectId = ref(null)
const exporting = ref(false)

// 默认取最近这一个月
const end = new Date()
const start = new Date()
start.setMonth(start.getMonth() - 1)
const formatDate = (d) => `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`

const dateRange = ref([formatDate(start), formatDate(end)])

const loading = ref(false)
const hrReport = ref(null)
const expenseReport = ref(null)

const formattedUserSummary = computed(() => {
  if (!hrReport.value || !hrReport.value.userSummary) return []
  return Object.keys(hrReport.value.userSummary).map(key => {
    return {
      username: key,
      ...hrReport.value.userSummary[key]
    }
  })
})

const formattedCategorySummary = computed(() => {
  if (!expenseReport.value || !expenseReport.value.categorySummary) return []
  return Object.keys(expenseReport.value.categorySummary).map(key => {
    return {
      category: key,
      amount: expenseReport.value.categorySummary[key]
    }
  })
})

const fetchProjects = async () => {
  try {
    const res = await api.get('/api/projects')
    projectList.value = Array.isArray(res.data) ? res.data : []
    const queryProjectId = route?.query?.projectId ? Number(route.query.projectId) : null
    if (queryProjectId && projectList.value.some((p) => p.id === queryProjectId)) {
      selectedProjectId.value = queryProjectId
      await fetchData()
    } else if (projectList.value.length > 0) {
      selectedProjectId.value = projectList.value[0].id
    }
  } catch (err) {
    ElMessage.error('获取项目列表失败')
  }
}

const exportExcel = async () => {
  if (!selectedProjectId.value || !dateRange.value) {
    ElMessage.warning('请选择项目和日期区间')
    return
  }
  exporting.value = true
  try {
    const response = await api.get(
      `/api/reports/project/${selectedProjectId.value}/export?startDate=${dateRange.value[0]}&endDate=${dateRange.value[1]}`,
      { responseType: 'blob' }
    )
    const blob = new Blob([response.data], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
    })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    link.download = `项目人力与报销报表_${dateRange.value[0]}_${dateRange.value[1]}.xlsx`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
    ElMessage.success('报表导出成功')
  } catch (err) {
    ElMessage.error(err.response?.data?.message || '导出报表失败')
  } finally {
    exporting.value = false
  }
}

const fetchData = async () => {
  if (!selectedProjectId.value || !dateRange.value) {
    ElMessage.warning('请选择项目和日期区间')
    return
  }
  
  loading.value = true
  hrReport.value = null
  expenseReport.value = null

  try {
    const [hrRes, expenseRes] = await Promise.all([
      api.get(`/api/reports/project/${selectedProjectId.value}/hr-cost?startDate=${dateRange.value[0]}&endDate=${dateRange.value[1]}`),
      api.get(`/api/reports/project/${selectedProjectId.value}/expense?startDate=${dateRange.value[0]}&endDate=${dateRange.value[1]}`)
    ])
    
    hrReport.value = hrRes.data
    expenseReport.value = expenseRes.data
  } catch (err) {
    ElMessage.error(err.response?.data?.message || `报表拉取失败！你可能没有相关查询权限（需${formatRoleLabel('ROLE_ADMIN')}、${formatRoleLabel('ROLE_FINANCE')}或${formatRoleLabel('ROLE_MANAGER')}）。`)
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  fetchProjects()
})
</script>

<style scoped>
.search-section {
  padding: 20px;
  background: #fff;
  margin-bottom: 20px;
  border-radius: 8px;
}

.summary-cards {
  margin-bottom: 20px;
}

.summary-card {
  text-align: center;
  padding: 20px;
}
.hr-summary {
  border-top: 4px solid #409EFF;
}
.expense-summary {
  border-top: 4px solid #F56C6C;
}

.card-title {
  font-size: 16px;
  color: #606266;
  margin-bottom: 10px;
}
.card-value {
  font-size: 28px;
  font-weight: bold;
  color: #303133;
  margin-bottom: 10px;
}
.card-desc {
  font-size: 13px;
  color: #909399;
}

@media (max-width: 768px) {
  .search-section {
    padding: 12px;
    margin-bottom: 12px;
  }

  .report-grid-col {
    margin-bottom: 12px;
  }

  .summary-cards {
    margin-bottom: 8px;
  }

  .report-detail-row {
    margin-top: 8px !important;
  }

  .card-value {
    font-size: 22px;
    overflow-wrap: anywhere;
  }
}
</style>
