<template>
  <div class="budget-detail-container oa-page-container">
    <div class="oa-page-content">
      <div class="oa-page-toolbar">
        <div class="oa-page-toolbar-left">
          <el-button @click="handleBack">
            <el-icon><ArrowLeft /></el-icon>
            返回
          </el-button>
        </div>
        <div class="oa-page-toolbar-right">
          <el-button @click="handleEdit">编辑预算</el-button>
          <el-button type="danger" @click="handleDelete">删除预算</el-button>
        </div>
      </div>

      <div v-if="loading" class="loading-container">
        <el-skeleton :rows="5" animated />
      </div>

      <div v-else-if="budget.id" class="detail-content">
      <!-- 基本信息 -->
      <div class="info-card oa-section-card">
        <div class="oa-section-header">
          <h3 class="oa-section-title">基本信息</h3>
          <el-tag :type="getBudgetStatusType(budget.status)">
            {{ getBudgetStatusText(budget.status) }}
          </el-tag>
        </div>

        <el-row :gutter="20">
          <el-col :span="8">
            <div class="info-item">
              <label>预算名称：</label>
              <span>{{ budget.name }}</span>
            </div>
          </el-col>
          <el-col :span="8">
            <div class="info-item">
              <label>所属项目：</label>
              <span>{{ budget.project?.name || 'N/A' }}</span>
            </div>
          </el-col>
          <el-col :span="8">
            <div class="info-item">
              <label>创建人：</label>
              <span>{{ budget.createdBy?.name || 'N/A' }}</span>
            </div>
          </el-col>
        </el-row>

        <el-row :gutter="20">
          <el-col :span="8">
            <div class="info-item">
              <label>开始日期：</label>
              <span>{{ formatDate(budget.startDate) }}</span>
            </div>
          </el-col>
          <el-col :span="8">
            <div class="info-item">
              <label>结束日期：</label>
              <span>{{ formatDate(budget.endDate) }}</span>
            </div>
          </el-col>
          <el-col :span="8">
            <div class="info-item">
              <label>创建时间：</label>
              <span>{{ formatDateTime(budget.createTime) }}</span>
            </div>
          </el-col>
        </el-row>

        <el-row v-if="budget.description">
          <el-col :span="24">
            <div class="info-item">
              <label>预算描述：</label>
              <p class="description">{{ budget.description }}</p>
            </div>
          </el-col>
        </el-row>
      </div>

      <!-- 预算统计 -->
      <div class="stats-card oa-section-card">
        <div class="oa-section-header">
          <h3 class="oa-section-title">预算统计</h3>
        </div>

        <el-row :gutter="20">
          <el-col :span="6">
            <div class="stat-item">
              <div class="stat-value">{{ formatCurrency(budget.totalAmount) }}</div>
              <div class="stat-label">总预算</div>
            </div>
          </el-col>
          <el-col :span="6">
            <div class="stat-item">
              <div class="stat-value">{{ formatCurrency(budget.usedAmount || 0) }}</div>
              <div class="stat-label">已使用</div>
            </div>
          </el-col>
          <el-col :span="6">
            <div class="stat-item">
              <div class="stat-value">
                {{
                  formatCurrency(
                    budget.remainingAmount != null
                      ? budget.remainingAmount
                      : budget.totalAmount - (budget.usedAmount || 0)
                  )
                }}
              </div>
              <div class="stat-label">剩余金额</div>
            </div>
          </el-col>
          <el-col :span="6">
            <div class="stat-item">
              <div class="stat-value">{{ calculateUsagePercentage(budget) }}%</div>
              <div class="stat-label">使用率</div>
            </div>
          </el-col>
        </el-row>

        <div class="usage-progress">
          <el-progress
            :percentage="calculateUsagePercentage(budget)"
            :status="getProgressStatus(budget)"
            :stroke-width="20"
          />
        </div>
      </div>

      <!-- 预算项目 -->
      <el-card class="items-card">
        <template #header>
          <div class="card-header">
            <span>预算项目</span>
            <el-button type="primary" size="small" @click="handleAddItem"> 添加项目 </el-button>
          </div>
        </template>

        <BaseTable :data="budgetItems" :columns="itemColumns" :show-pagination="false">
          <template #amount="{ row }">
            {{ formatCurrency(row.amount) }}
          </template>
          <template #usedAmount="{ row }">
            {{ formatCurrency(row.usedAmount || 0) }}
          </template>
          <template #remainingAmount="{ row }">
            {{ formatCurrency(row.remainingAmount || row.amount) }}
          </template>
          <template #usage="{ row }">
            <el-progress :percentage="calculateItemUsagePercentage(row)" :status="getItemProgressStatus(row)" :show-text="false" />
            <div class="progress-text">{{ calculateItemUsagePercentage(row) }}%</div>
          </template>
          <template #status="{ row }">
            <el-tag :type="getItemStatusType(row.status)">
              {{ row.status }}
            </el-tag>
          </template>
          <template #action="{ row }">
            <el-button size="small" @click="handleItemDetail(row)">详情</el-button>
            <el-button size="small" type="primary" @click="handleEditItem(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="handleDeleteItem(row)">删除</el-button>
          </template>
        </BaseTable>
      </el-card>

      <!-- 支出记录 -->
      <el-card class="expenses-card">
        <template #header>
          <div class="card-header">
            <span>支出记录</span>
            <el-button type="primary" size="small" @click="handleAddExpense"> 添加支出 </el-button>
          </div>
        </template>

        <BaseTable :data="budgetExpenses" :columns="expenseColumns" :show-pagination="false">
          <template #expenseDate="{ row }">
            {{ formatDate(row.expenseDate) }}
          </template>
          <template #amount="{ row }">
            {{ formatCurrency(row.amount) }}
          </template>
          <template #status="{ row }">
            <el-tag :type="getExpenseStatusType(row.status)">
              {{ row.status || '正常' }}
            </el-tag>
          </template>
          <template #action="{ row }">
            <el-button size="small" @click="handleExpenseDetail(row)">详情</el-button>
            <el-button size="small" type="primary" @click="handleEditExpense(row)">编辑</el-button>
            <el-button size="small" type="danger" @click="handleDeleteExpense(row)">删除</el-button>
          </template>
        </BaseTable>
      </el-card>

      <!-- 预警记录 -->
      <el-card v-if="budgetAlerts.length > 0" class="alerts-card">
        <template #header>
          <span>预警记录</span>
        </template>

        <BaseTable :data="budgetAlerts" :columns="alertColumns" :show-pagination="false">
          <template #alertDate="{ row }">
            {{ formatDateTime(row.alertDate) }}
          </template>
          <template #alertLevel="{ row }">
            <el-tag :type="getAlertLevelType(row.alertLevel)">
              {{ row.alertLevel }}
            </el-tag>
          </template>
          <template #status="{ row }">
            <el-tag :type="getAlertStatusType(row.status)">
              {{ row.status || '未处理' }}
            </el-tag>
          </template>
          <template #action="{ row }">
            <el-button v-if="row.status !== '已解决'" size="small" type="success" @click="handleResolveAlert(row)">
              标记解决
            </el-button>
          </template>
        </BaseTable>
      </el-card>
      </div>

      <div v-else class="no-data">
        <el-empty description="预算不存在或已被删除" />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import axios from 'axios'
import BaseTable from '@/components/BaseTable.vue'

const router = useRouter()
const route = useRoute()

// 响应式数据
const loading = ref(true)
const budget = ref({})
const budgetItems = ref([])
const budgetExpenses = ref([])
const budgetAlerts = ref([])

const itemColumns = [
  { prop: 'name', label: '项目名称', width: 180 },
  { prop: 'category', label: '类别', width: 120 },
  { prop: 'amount', label: '金额', width: 120, slot: 'amount' },
  { prop: 'usedAmount', label: '已使用', width: 120, slot: 'usedAmount' },
  { prop: 'remainingAmount', label: '剩余', width: 120, slot: 'remainingAmount' },
  { prop: 'usage', label: '使用率', width: 120, slot: 'usage' },
  { prop: 'status', label: '状态', width: 100, slot: 'status' },
  { prop: 'action', label: '操作', width: 200, slot: 'action' }
]

const expenseColumns = [
  { prop: 'expenseDate', label: '支出日期', width: 120, slot: 'expenseDate' },
  { prop: 'expenseType', label: '支出类型', width: 120 },
  { prop: 'amount', label: '金额', width: 120, slot: 'amount' },
  { prop: 'budgetItem.name', label: '对应项目', width: 150 },
  { prop: 'referenceNumber', label: '参考编号', width: 150 },
  { prop: 'recordedBy.name', label: '记录人', width: 120 },
  { prop: 'status', label: '状态', width: 100, slot: 'status' },
  { prop: 'action', label: '操作', width: 200, slot: 'action' }
]

const alertColumns = [
  { prop: 'alertDate', label: '预警时间', width: 160, slot: 'alertDate' },
  { prop: 'alertType', label: '预警类型', width: 120 },
  { prop: 'alertLevel', label: '预警级别', width: 100, slot: 'alertLevel' },
  { prop: 'message', label: '预警信息', minWidth: 200 },
  { prop: 'status', label: '状态', width: 100, slot: 'status' },
  { prop: 'action', label: '操作', width: 120, slot: 'action' }
]

// 计算属性
const budgetId = computed(() => route.params.id)

// 方法
const loadBudgetDetail = async () => {
  loading.value = true
  try {
    // 并行加载所有相关数据
    const [budgetResponse, itemsResponse, expensesResponse, alertsResponse] = await Promise.all([
      axios.get(`/api/budgets/${budgetId.value}`),
      axios.get(`/api/budgets/${budgetId.value}/items`),
      axios.get(`/api/budgets/${budgetId.value}/expenses`), // 使用预算级别接口而非项目级接口
      axios.get(`/api/budgets/${budgetId.value}/alerts`)
    ])

    budget.value = budgetResponse.data
    budgetItems.value = itemsResponse.data
    budgetExpenses.value = expensesResponse.data
    budgetAlerts.value = alertsResponse.data
  } catch (error) {
    ElMessage.error('加载预算详情失败')
    console.error('Error loading budget detail:', error)
  } finally {
    loading.value = false
  }
}

const handleBack = () => {
  router.push('/budget-management')
}

const handleEdit = () => {
  router.push(`/budget-form/${budgetId.value}`)
}

const handleDelete = async () => {
  try {
    await ElMessageBox.confirm(`确定要删除预算 "${budget.value.name}" 吗？删除后无法恢复！`, '确认删除', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await axios.delete(`/api/budgets/${budgetId.value}`)
    ElMessage.success('预算删除成功')
    router.push('/budget-management')
  } catch (error) {
    if (error === 'cancel') return

    ElMessage.error('删除预算失败')
    console.error('Error deleting budget:', error)
  }
}

const handleAddItem = () => {
  // TODO: 跳转到添加预算项目页面
  ElMessage.info('添加项目功能待实现')
}

const handleItemDetail = (item) => {
  // TODO: 显示项目详情
  ElMessage.info('项目详情功能待实现')
}

const handleEditItem = (item) => {
  // TODO: 编辑预算项目
  ElMessage.info('编辑项目功能待实现')
}

const handleDeleteItem = async (item) => {
  try {
    await ElMessageBox.confirm(`确定要删除预算项目 "${item.name}" 吗？`, '确认删除', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await axios.delete(`/api/budgets/items/${item.id}`)
    ElMessage.success('删除成功')

    // 重新加载数据
    await loadBudgetDetail()
  } catch (error) {
    if (error === 'cancel') return

    ElMessage.error('删除失败')
    console.error('Error deleting budget item:', error)
  }
}

const handleAddExpense = () => {
  // TODO: 添加支出记录
  ElMessage.info('添加支出功能待实现')
}

const handleExpenseDetail = (expense) => {
  // TODO: 支出详情
  ElMessage.info('支出详情功能待实现')
}

const handleEditExpense = (expense) => {
  // TODO: 编辑支出
  ElMessage.info('编辑支出功能待实现')
}

const handleDeleteExpense = async (expense) => {
  try {
    await ElMessageBox.confirm('确定要删除这条支出记录吗？', '确认删除', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await axios.delete(`/api/budgets/expenses/${expense.id}`)
    ElMessage.success('删除成功')

    // 重新加载数据
    await loadBudgetDetail()
  } catch (error) {
    if (error === 'cancel') return

    ElMessage.error('删除失败')
    console.error('Error deleting budget expense:', error)
  }
}

const handleResolveAlert = async (alert) => {
  try {
    await ElMessageBox.prompt('请输入解决方案', '标记预警为已解决', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputValidator: (value) => {
        if (!value) {
          return '请输入解决方案'
        }
        return true
      }
    })

    // TODO: 获取当前用户ID
    const currentUserId = 1 // 临时硬编码，实际应从用户状态获取

    await axios.post(`/api/budgets/alerts/${alert.id}/resolve`, null, {
      params: {
        resolution: value,
        resolvedById: currentUserId
      }
    })

    ElMessage.success('预警已标记为解决')

    // 重新加载数据
    await loadBudgetDetail()
  } catch (error) {
    if (error === 'cancel') return

    ElMessage.error('操作失败')
    console.error('Error resolving alert:', error)
  }
}

// 工具方法
const formatDate = (date) => {
  if (!date) return 'N/A'
  return new Date(date).toLocaleDateString('zh-CN')
}

const formatDateTime = (dateTime) => {
  if (!dateTime) return 'N/A'
  return new Date(dateTime).toLocaleString('zh-CN')
}

const formatCurrency = (value) => {
  return value ? `¥${Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}` : '¥0.00'
}

const calculateUsagePercentage = (budget) => {
  if (!budget.totalAmount || budget.totalAmount === 0) return 0
  // 优先使用后端返回的 usedAmount，若没有则本地计算
  const usedAmount = budget.usedAmount != null ? budget.usedAmount : budget.totalAmount - (budget.remainingAmount || 0)
  return Math.round((usedAmount / budget.totalAmount) * 100)
}

const calculateItemUsagePercentage = (item) => {
  if (!item.amount || item.amount === 0) return 0
  const usedAmount = item.usedAmount || 0
  return Math.round((usedAmount / item.amount) * 100)
}

const getBudgetStatusType = (status) => {
  const statusMap = {
    活跃: 'success',
    暂停: 'warning',
    已完成: 'info',
    已取消: 'danger'
  }
  return statusMap[status] || 'default'
}

const getBudgetStatusText = (status) => {
  return status || '未知状态'
}

const getProgressStatus = (budget) => {
  const percentage = calculateUsagePercentage(budget)
  if (percentage >= 90) return 'exception'
  if (percentage >= 75) return 'warning'
  return 'success'
}

const getItemProgressStatus = (item) => {
  const percentage = calculateItemUsagePercentage(item)
  if (percentage >= 90) return 'exception'
  if (percentage >= 75) return 'warning'
  return 'success'
}

const getItemStatusType = (status) => {
  const statusMap = {
    活跃: 'success',
    暂停: 'warning',
    已完成: 'info'
  }
  return statusMap[status] || 'default'
}

const getExpenseStatusType = (status) => {
  const statusMap = {
    正常: 'success',
    待审核: 'warning',
    已驳回: 'danger'
  }
  return statusMap[status] || 'success'
}

const getAlertLevelType = (level) => {
  const levelMap = {
    低: 'info',
    中: 'warning',
    高: 'danger'
  }
  return levelMap[level] || 'default'
}

const getAlertStatusType = (status) => {
  const statusMap = {
    未处理: 'warning',
    处理中: 'primary',
    已解决: 'success'
  }
  return statusMap[status] || 'warning'
}

// 生命周期
onMounted(() => {
  loadBudgetDetail()
})
</script>

<style scoped>
.budget-detail-container {
  padding: 0;
}

.detail-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 15px;
}

.header-left h2 {
  margin: 0;
  color: #333;
}

.header-right {
  display: flex;
  gap: 10px;
}

.loading-container {
  margin: 20px 0;
}

.detail-content {
  display: flex;
  flex-direction: column;
  gap: 20px;
}

.card-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.info-card .info-item {
  margin-bottom: 15px;
}

.info-item label {
  font-weight: 600;
  color: #666;
  margin-right: 10px;
}

.description {
  margin: 10px 0;
  line-height: 1.6;
  color: #666;
}

.stats-card {
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  color: white;
}

.stats-card :deep(.el-card__header) {
  background: rgba(255, 255, 255, 0.1);
  border-bottom: 1px solid rgba(255, 255, 255, 0.2);
}

.stats-card :deep(.el-card__body) {
  background: transparent;
}

.stat-item {
  text-align: center;
  padding: 20px 0;
}

.stat-value {
  font-size: 2em;
  font-weight: bold;
  margin-bottom: 5px;
}

.stat-label {
  opacity: 0.8;
  font-size: 0.9em;
}

.usage-progress {
  margin-top: 20px;
}

.progress-text {
  text-align: center;
  font-size: 12px;
  color: #666;
  margin-top: 5px;
}

.no-data {
  padding: 50px 0;
  text-align: center;
}
</style>
