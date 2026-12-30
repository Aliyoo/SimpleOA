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
          <el-button v-if="budget.project?.id" type="primary" plain @click="goProjectReport">
            查看人力与报销报表
          </el-button>
          <el-button
            v-if="budget.id && canSubmitInitialApproval"
            type="success"
            plain
            @click="handleSubmitApproval('INITIAL')"
          >
            提交预算审核
          </el-button>
          <el-button
            v-if="budget.id && budget.approvalStatus === 'APPROVED'"
            type="warning"
            plain
            @click="handleSubmitApproval('CHANGE')"
          >
            发起变更审核
          </el-button>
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
            <div class="detail-tags">
              <el-tag size="small" type="info">v{{ budget.version || 1 }}</el-tag>
              <el-tag :type="getApprovalStatusType(budget.approvalStatus)" size="small">
                {{ getApprovalStatusText(budget.approvalStatus) }}
              </el-tag>
              <el-tag :type="getBudgetStatusType(budget.status)">
                {{ getBudgetStatusText(budget.status) }}
              </el-tag>
            </div>
          </div>

          <el-row :gutter="20">
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="info-item">
                <label>预算名称：</label>
                <span>{{ budget.name }}</span>
              </div>
            </el-col>
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="info-item">
                <label>所属项目：</label>
                <span>{{ budget.project?.name || 'N/A' }}</span>
              </div>
            </el-col>
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="info-item">
                <label>创建人：</label>
                <span>{{ budget.createdBy?.realName || budget.createdBy?.name || budget.createdBy?.username || 'N/A' }}</span>
              </div>
            </el-col>
          </el-row>

          <el-row :gutter="20">
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="info-item">
                <label>开始日期：</label>
                <span>{{ formatDate(budget.startDate) }}</span>
              </div>
            </el-col>
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="info-item">
                <label>结束日期：</label>
                <span>{{ formatDate(budget.endDate) }}</span>
              </div>
            </el-col>
            <el-col :xs="24" :sm="12" :md="8" :span="8">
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
            <el-col :xs="12" :sm="12" :md="6" :span="6">
              <div class="stat-item">
                <div class="stat-value">{{ formatCurrency(budget.totalAmount) }}</div>
                <div class="stat-label">总预算</div>
              </div>
            </el-col>
            <el-col :xs="12" :sm="12" :md="6" :span="6">
              <div class="stat-item">
                <div class="stat-value">{{ formatCurrency(budget.usedAmount || 0) }}</div>
                <div class="stat-label">已使用</div>
              </div>
            </el-col>
            <el-col :xs="12" :sm="12" :md="6" :span="6">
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
            <el-col :xs="12" :sm="12" :md="6" :span="6">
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

        <!-- 项目协同参考（只读，非阻塞加载） -->
        <el-card v-if="budget.project?.id" class="synergy-card">
          <template #header>
            <div class="card-header">
              <span>项目协同参考（只读）</span>
              <el-button size="small" type="primary" plain @click="goProjectReport">查看人力与报销报表</el-button>
            </div>
          </template>
          <el-row :gutter="20">
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="synergy-item">
                <div class="synergy-label">项目累计工时</div>
                <div class="synergy-value">
                  {{ projectRef.totalHours != null ? `${Number(projectRef.totalHours).toFixed(1)} 小时` : '-' }}
                </div>
              </div>
            </el-col>
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="synergy-item">
                <div class="synergy-label">已签合同总额</div>
                <div class="synergy-value">
                  {{ projectRef.signedContractAmount != null ? formatCurrency(projectRef.signedContractAmount) : '-' }}
                </div>
              </div>
            </el-col>
            <el-col :xs="24" :sm="12" :md="8" :span="8">
              <div class="synergy-item">
                <div class="synergy-label">累计有效回款额</div>
                <div class="synergy-value">
                  {{ projectRef.collectedAmount != null ? formatCurrency(projectRef.collectedAmount) : '-' }}
                </div>
              </div>
            </el-col>
          </el-row>
        </el-card>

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
              {{ formatCurrency(row.remainingAmount != null ? row.remainingAmount : row.amount) }}
            </template>
            <template #usage="{ row }">
              <el-progress
                :percentage="calculateItemUsagePercentage(row)"
                :status="getItemProgressStatus(row)"
                :show-text="false"
              />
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

        <!-- 版本变更留痕 -->
        <el-card class="revisions-card">
          <template #header>
            <div class="card-header">
              <span>版本变更留痕</span>
              <span class="synergy-label">当前版本 v{{ budget.version || 1 }}</span>
            </div>
          </template>
          <el-table :data="budgetRevisions" size="small" empty-text="暂无审批版本记录">
            <el-table-column label="版本" width="80">
              <template #default="{ row }">v{{ row.version }}</template>
            </el-table-column>
            <el-table-column label="类型" width="100">
              <template #default="{ row }">
                <el-tag :type="row.changeType === 'CHANGE' ? 'warning' : 'primary'" size="small">
                  {{ row.changeType === 'CHANGE' ? '预算变更' : '初次立项' }}
                </el-tag>
              </template>
            </el-table-column>
            <el-table-column label="原预算额" width="130" align="right">
              <template #default="{ row }">
                {{ row.previousTotalAmount != null ? formatCurrency(row.previousTotalAmount) : '-' }}
              </template>
            </el-table-column>
            <el-table-column label="本次总额" width="130" align="right">
              <template #default="{ row }">{{ formatCurrency(row.totalAmount) }}</template>
            </el-table-column>
            <el-table-column prop="changeReason" label="提交/变更说明" min-width="180" show-overflow-tooltip>
              <template #default="{ row }">{{ row.changeReason || '-' }}</template>
            </el-table-column>
            <el-table-column label="提交时间" width="170">
              <template #default="{ row }">{{ formatDateTime(row.createTime) }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </div>

      <div v-else class="no-data">
        <el-empty description="预算不存在或已被删除" />
      </div>

      <!-- 预算项目新增/编辑弹窗 -->
      <el-dialog
        v-model="itemDialogVisible"
        :title="editingItemId ? '编辑预算项目' : '添加预算项目'"
        width="520px"
        destroy-on-close
      >
        <el-form ref="itemFormRef" :model="itemForm" :rules="itemRules" label-width="96px">
          <el-form-item label="项目名称" prop="name">
            <el-input v-model="itemForm.name" placeholder="请输入预算项目名称" />
          </el-form-item>
          <el-form-item label="费用类别" prop="category">
            <el-select
              v-model="itemForm.category"
              filterable
              allow-create
              default-first-option
              placeholder="请选择或输入类别"
              style="width: 100%"
            >
              <el-option v-for="cat in itemCategories" :key="cat" :label="cat" :value="cat" />
            </el-select>
          </el-form-item>
          <el-form-item label="预算金额" prop="amount">
            <el-input-number v-model="itemForm.amount" :min="0.01" :precision="2" :controls="false" style="width: 100%" />
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="itemForm.status" style="width: 100%">
              <el-option label="活跃" value="活跃" />
              <el-option label="暂停" value="暂停" />
              <el-option label="已完成" value="已完成" />
            </el-select>
          </el-form-item>
          <el-form-item label="描述" prop="description">
            <el-input v-model="itemForm.description" type="textarea" :rows="3" placeholder="可选" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="itemDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="itemSubmitting" @click="submitItemForm">保存</el-button>
        </template>
      </el-dialog>

      <!-- 预算项目详情弹窗 -->
      <el-dialog v-model="itemDetailVisible" title="预算项目详情" width="520px">
        <el-descriptions v-if="activeItem" :column="2" border>
          <el-descriptions-item label="项目名称">{{ activeItem.name || '-' }}</el-descriptions-item>
          <el-descriptions-item label="费用类别">{{ activeItem.category || '-' }}</el-descriptions-item>
          <el-descriptions-item label="预算金额">{{ formatCurrency(activeItem.amount) }}</el-descriptions-item>
          <el-descriptions-item label="已使用">{{ formatCurrency(activeItem.usedAmount || 0) }}</el-descriptions-item>
          <el-descriptions-item label="剩余金额">
            {{ formatCurrency(activeItem.remainingAmount != null ? activeItem.remainingAmount : activeItem.amount) }}
          </el-descriptions-item>
          <el-descriptions-item label="状态">{{ activeItem.status || '-' }}</el-descriptions-item>
          <el-descriptions-item label="描述" :span="2">{{ activeItem.description || '-' }}</el-descriptions-item>
        </el-descriptions>
      </el-dialog>

      <!-- 支出新增/编辑弹窗 -->
      <el-dialog
        v-model="expenseDialogVisible"
        :title="editingExpenseId ? '编辑支出记录' : '添加支出记录'"
        width="540px"
        destroy-on-close
      >
        <el-form ref="expenseFormRef" :model="expenseForm" :rules="expenseRules" label-width="96px">
          <el-form-item label="支出日期" prop="expenseDate">
            <el-date-picker
              v-model="expenseForm.expenseDate"
              type="date"
              value-format="YYYY-MM-DD"
              format="YYYY-MM-DD"
              placeholder="选择支出日期"
              style="width: 100%"
            />
          </el-form-item>
          <el-form-item label="支出类型" prop="expenseType">
            <el-select
              v-model="expenseForm.expenseType"
              filterable
              allow-create
              default-first-option
              placeholder="请选择或输入类型"
              style="width: 100%"
            >
              <el-option v-for="cat in itemCategories" :key="cat" :label="cat" :value="cat" />
            </el-select>
          </el-form-item>
          <el-form-item label="支出金额" prop="amount">
            <el-input-number v-model="expenseForm.amount" :min="0.01" :precision="2" :controls="false" style="width: 100%" />
          </el-form-item>
          <el-form-item label="对应预算项" prop="budgetItemId">
            <el-select v-model="expenseForm.budgetItemId" clearable placeholder="可选" style="width: 100%">
              <el-option v-for="item in budgetItems" :key="item.id" :label="item.name" :value="item.id" />
            </el-select>
          </el-form-item>
          <el-form-item label="参考编号" prop="referenceNumber">
            <el-input v-model="expenseForm.referenceNumber" placeholder="可选，如报销单号/发票号" />
          </el-form-item>
          <el-form-item label="状态" prop="status">
            <el-select v-model="expenseForm.status" style="width: 100%">
              <el-option label="正常" value="正常" />
              <el-option label="待审核" value="待审核" />
              <el-option label="已驳回" value="已驳回" />
            </el-select>
          </el-form-item>
          <el-form-item label="支出说明" prop="description">
            <el-input v-model="expenseForm.description" type="textarea" :rows="3" placeholder="可选" />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="expenseDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="expenseSubmitting" @click="submitExpenseForm">保存</el-button>
        </template>
      </el-dialog>

      <!-- 支出详情弹窗 -->
      <el-dialog v-model="expenseDetailVisible" title="支出记录详情" width="520px">
        <el-descriptions v-if="activeExpense" :column="2" border>
          <el-descriptions-item label="支出日期">{{ formatDate(activeExpense.expenseDate) }}</el-descriptions-item>
          <el-descriptions-item label="支出类型">{{ activeExpense.expenseType || '-' }}</el-descriptions-item>
          <el-descriptions-item label="支出金额">{{ formatCurrency(activeExpense.amount) }}</el-descriptions-item>
          <el-descriptions-item label="对应项目">{{ activeExpense.budgetItem?.name || '-' }}</el-descriptions-item>
          <el-descriptions-item label="参考编号">{{ activeExpense.referenceNumber || '-' }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{ activeExpense.status || '正常' }}</el-descriptions-item>
          <el-descriptions-item label="记录人">
            {{
              activeExpense.recordedBy?.realName ||
              activeExpense.recordedBy?.name ||
              activeExpense.recordedBy?.username ||
              '-'
            }}
          </el-descriptions-item>
          <el-descriptions-item label="记录时间">{{ formatDateTime(activeExpense.recordTime) }}</el-descriptions-item>
          <el-descriptions-item label="支出说明" :span="2">{{ activeExpense.description || '-' }}</el-descriptions-item>
        </el-descriptions>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft } from '@element-plus/icons-vue'
import api from '@/utils/axios'
import BaseTable from '@/components/BaseTable.vue'
import { useUserStore } from '@/stores/user'
import { canViewProjectFinancials } from '@/utils/projectFinancials'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

const loading = ref(true)
const budget = ref({})
const budgetItems = ref([])
const budgetExpenses = ref([])
const budgetAlerts = ref([])
const budgetRevisions = ref([])

const projectRef = reactive({
  totalHours: null,
  signedContractAmount: null,
  collectedAmount: null
})

const itemCategories = ['税费', '分包费用', '实施成本', '差旅费', '设备采购', '其他']

const itemDialogVisible = ref(false)
const editingItemId = ref(null)
const itemSubmitting = ref(false)
const itemFormRef = ref(null)
const itemForm = reactive({
  name: '',
  category: '',
  amount: null,
  status: '活跃',
  description: ''
})
const itemRules = {
  name: [{ required: true, message: '请输入预算项目名称', trigger: 'blur' }],
  category: [{ required: true, message: '请选择或输入费用类别', trigger: 'change' }],
  amount: [
    {
      required: true,
      validator: (_rule, value, callback) => {
        if (value === null || value === undefined || Number(value) <= 0) {
          callback(new Error('预算金额必须大于0'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}
const itemDetailVisible = ref(false)
const activeItem = ref(null)

const expenseDialogVisible = ref(false)
const editingExpenseId = ref(null)
const expenseSubmitting = ref(false)
const expenseFormRef = ref(null)
const expenseForm = reactive({
  expenseDate: '',
  expenseType: '',
  amount: null,
  budgetItemId: null,
  referenceNumber: '',
  status: '正常',
  description: ''
})
const expenseRules = {
  expenseDate: [{ required: true, message: '请选择支出日期', trigger: 'change' }],
  expenseType: [{ required: true, message: '请选择或输入支出类型', trigger: 'change' }],
  amount: [
    {
      required: true,
      validator: (_rule, value, callback) => {
        if (value === null || value === undefined || Number(value) <= 0) {
          callback(new Error('支出金额必须大于0'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ]
}
const expenseDetailVisible = ref(false)
const activeExpense = ref(null)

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

const budgetId = computed(() => route.params.id)
const canSubmitInitialApproval = computed(
  () => budget.value?.approvalStatus === 'DRAFT' || budget.value?.approvalStatus === 'REJECTED'
)

const loadProjectSynergyReference = async (project) => {
  projectRef.totalHours = null
  projectRef.signedContractAmount = null
  projectRef.collectedAmount = null
  if (!project?.id) return

  const tasks = [
    api
      .get(`/api/projects/${project.id}/total-hours`)
      .then((res) => {
        projectRef.totalHours = res.data ?? 0
      })
      .catch(() => {
        projectRef.totalHours = null
      })
  ]

  if (canViewProjectFinancials(userStore.user, project)) {
    tasks.push(
      api
        .get(`/api/projects/${project.id}/contracts`)
        .then((res) => {
          const contracts = Array.isArray(res.data) ? res.data : []
          const signed = contracts.filter((c) => String(c.status || '').toUpperCase() === 'SIGNED')
          projectRef.signedContractAmount = signed.reduce((sum, c) => sum + Number(c.amount || 0), 0)
          projectRef.collectedAmount = signed.reduce((sum, c) => sum + Number(c.collectedAmount || 0), 0)
        })
        .catch(() => {
          projectRef.signedContractAmount = null
          projectRef.collectedAmount = null
        })
    )
  }

  await Promise.allSettled(tasks)
}

const loadBudgetDetail = async () => {
  loading.value = true
  try {
    const [budgetResponse, itemsResponse, expensesResponse, alertsResponse] = await Promise.all([
      api.get(`/api/budgets/${budgetId.value}`),
      api.get(`/api/budgets/${budgetId.value}/items`),
      api.get(`/api/budgets/${budgetId.value}/expenses`),
      api.get(`/api/budgets/${budgetId.value}/alerts`)
    ])

    budget.value = budgetResponse.data
    budgetItems.value = itemsResponse.data
    budgetExpenses.value = expensesResponse.data
    budgetAlerts.value = alertsResponse.data
    api
      .get(`/api/budgets/${budgetId.value}/revisions`)
      .then((res) => {
        budgetRevisions.value = Array.isArray(res.data) ? res.data : []
      })
      .catch(() => {
        budgetRevisions.value = []
      })
    loadProjectSynergyReference(budget.value?.project)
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
  router.push({ name: 'BudgetEdit', params: { id: budgetId.value } })
}

const handleSubmitApproval = async (changeType) => {
  try {
    const label = changeType === 'CHANGE' ? '发起预算变更审核' : '提交预算审核'
    const { value: reason } = await ElMessageBox.prompt('请输入审核说明（可选）', label, {
      confirmButtonText: '提交审核',
      cancelButtonText: '取消',
      inputPlaceholder: '请输入提交或变更原因'
    })
    await api.post(`/api/budgets/${budgetId.value}/submit-approval`, {
      changeType,
      reason: reason || ''
    })
    ElMessage.success('已提交至项目总监审核')
    await loadBudgetDetail()
  } catch (error) {
    if (error === 'cancel') return
    ElMessage.error('提交审核失败: ' + (error.response?.data?.message || error.message))
  }
}

const goProjectReport = () => {
  const projectId = budget.value?.project?.id
  if (!projectId) return
  router.push({ name: 'ProjectReportDashboard', query: { projectId } })
}

const handleDelete = async () => {
  try {
    await ElMessageBox.confirm(`确定要删除预算 "${budget.value.name}" 吗？删除后无法恢复！`, '确认删除', {
      confirmButtonText: '确定删除',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await api.delete(`/api/budgets/${budgetId.value}`)
    ElMessage.success('预算删除成功')
    router.push('/budget-management')
  } catch (error) {
    if (error === 'cancel') return
    ElMessage.error('删除预算失败')
    console.error('Error deleting budget:', error)
  }
}

const handleAddItem = () => {
  editingItemId.value = null
  itemForm.name = ''
  itemForm.category = ''
  itemForm.amount = null
  itemForm.status = '活跃'
  itemForm.description = ''
  itemDialogVisible.value = true
}

const handleItemDetail = (item) => {
  activeItem.value = item
  itemDetailVisible.value = true
}

const handleEditItem = (item) => {
  editingItemId.value = item.id
  itemForm.name = item.name || ''
  itemForm.category = item.category || ''
  itemForm.amount = item.amount ?? null
  itemForm.status = item.status || '活跃'
  itemForm.description = item.description || ''
  itemDialogVisible.value = true
}

const submitItemForm = async () => {
  if (!itemFormRef.value) return
  try {
    await itemFormRef.value.validate()
  } catch {
    return
  }
  itemSubmitting.value = true
  try {
    const payload = {
      name: itemForm.name.trim(),
      category: itemForm.category,
      amount: itemForm.amount,
      status: itemForm.status,
      description: itemForm.description,
      budget: { id: Number(budgetId.value) }
    }
    if (editingItemId.value) {
      await api.put(`/api/budgets/items/${editingItemId.value}`, payload)
      ElMessage.success('预算项目更新成功')
    } else {
      await api.post(`/api/budgets/${budgetId.value}/items`, payload)
      ElMessage.success('预算项目添加成功')
    }
    itemDialogVisible.value = false
    await loadBudgetDetail()
  } catch (error) {
    ElMessage.error('保存预算项目失败: ' + (error.response?.data?.message || error.message))
  } finally {
    itemSubmitting.value = false
  }
}

const handleDeleteItem = async (item) => {
  try {
    await ElMessageBox.confirm(`确定要删除预算项目 "${item.name}" 吗？`, '确认删除', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await api.delete(`/api/budgets/items/${item.id}`)
    ElMessage.success('删除成功')
    await loadBudgetDetail()
  } catch (error) {
    if (error === 'cancel') return
    ElMessage.error('删除失败')
    console.error('Error deleting budget item:', error)
  }
}

const handleAddExpense = () => {
  editingExpenseId.value = null
  expenseForm.expenseDate = new Date().toISOString().slice(0, 10)
  expenseForm.expenseType = ''
  expenseForm.amount = null
  expenseForm.budgetItemId = null
  expenseForm.referenceNumber = ''
  expenseForm.status = '正常'
  expenseForm.description = ''
  expenseDialogVisible.value = true
}

const handleExpenseDetail = (expense) => {
  activeExpense.value = expense
  expenseDetailVisible.value = true
}

const handleEditExpense = (expense) => {
  editingExpenseId.value = expense.id
  expenseForm.expenseDate = expense.expenseDate ? String(expense.expenseDate).slice(0, 10) : ''
  expenseForm.expenseType = expense.expenseType || ''
  expenseForm.amount = expense.amount ?? null
  expenseForm.budgetItemId = expense.budgetItem?.id || null
  expenseForm.referenceNumber = expense.referenceNumber || ''
  expenseForm.status = expense.status || '正常'
  expenseForm.description = expense.description || ''
  expenseDialogVisible.value = true
}

const submitExpenseForm = async () => {
  if (!expenseFormRef.value) return
  try {
    await expenseFormRef.value.validate()
  } catch {
    return
  }
  expenseSubmitting.value = true
  try {
    const payload = {
      budgetId: Number(budgetId.value),
      budgetItemId: expenseForm.budgetItemId || null,
      expenseDate: expenseForm.expenseDate,
      expenseType: expenseForm.expenseType,
      amount: expenseForm.amount,
      referenceNumber: expenseForm.referenceNumber,
      status: expenseForm.status,
      description: expenseForm.description,
      recordedBy: userStore.user?.id || null
    }
    if (editingExpenseId.value) {
      await api.put(`/api/budgets/expenses/${editingExpenseId.value}`, payload)
      ElMessage.success('支出记录更新成功')
    } else {
      await api.post('/api/budgets/expenses', payload)
      ElMessage.success('支出记录添加成功')
    }
    expenseDialogVisible.value = false
    await loadBudgetDetail()
  } catch (error) {
    ElMessage.error('保存支出记录失败: ' + (error.response?.data?.message || error.message))
  } finally {
    expenseSubmitting.value = false
  }
}

const handleDeleteExpense = async (expense) => {
  try {
    await ElMessageBox.confirm('确定要删除这条支出记录吗？', '确认删除', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    await api.delete(`/api/budgets/expenses/${expense.id}`)
    ElMessage.success('删除成功')
    await loadBudgetDetail()
  } catch (error) {
    if (error === 'cancel') return
    ElMessage.error('删除失败')
    console.error('Error deleting budget expense:', error)
  }
}

const handleResolveAlert = async (alert) => {
  try {
    const { value } = await ElMessageBox.prompt('请输入解决方案', '标记预警为已解决', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputValidator: (input) => {
        if (!input || !String(input).trim()) {
          return '请输入解决方案'
        }
        return true
      }
    })

    const currentUserId = userStore.user?.id
    if (!currentUserId) {
      ElMessage.error('无法识别当前登录用户')
      return
    }

    await api.post(`/api/budgets/alerts/${alert.id}/resolve`, null, {
      params: {
        resolution: value,
        resolvedById: currentUserId
      }
    })

    ElMessage.success('预警已标记为解决')
    await loadBudgetDetail()
  } catch (error) {
    if (error === 'cancel') return
    ElMessage.error('操作失败')
    console.error('Error resolving alert:', error)
  }
}

const formatDate = (date) => {
  if (!date) return 'N/A'
  return new Date(date).toLocaleDateString('zh-CN')
}

const formatDateTime = (dateTime) => {
  if (!dateTime) return 'N/A'
  return new Date(dateTime).toLocaleString('zh-CN')
}

const formatCurrency = (value) => {
  return value != null ? `¥${Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2 })}` : '¥0.00'
}

const calculateUsagePercentage = (target) => {
  if (!target.totalAmount || target.totalAmount === 0) return 0
  const usedAmount = target.usedAmount != null ? target.usedAmount : target.totalAmount - (target.remainingAmount || 0)
  return Math.round((usedAmount / target.totalAmount) * 100)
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

const getBudgetStatusText = (status) => status || '未知状态'

const getApprovalStatusType = (status) => {
  const statusMap = {
    DRAFT: 'info',
    PENDING_DIRECTOR_APPROVAL: 'warning',
    PENDING_VP_APPROVAL: 'warning',
    APPROVED: 'success',
    REJECTED: 'danger'
  }
  return statusMap[status] || 'success'
}

const getApprovalStatusText = (status) => {
  const statusMap = {
    DRAFT: '草稿待提交',
    PENDING_DIRECTOR_APPROVAL: '待总监审核',
    PENDING_VP_APPROVAL: '待副总审核',
    APPROVED: '审批通过',
    REJECTED: '已拒绝'
  }
  return statusMap[status] || '审批通过'
}

const getProgressStatus = (target) => {
  const percentage = calculateUsagePercentage(target)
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

onMounted(() => {
  loadBudgetDetail()
})
</script>

<style scoped>
.budget-detail-container {
  padding: 0;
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

.detail-tags {
  display: flex;
  align-items: center;
  gap: 8px;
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

.synergy-item {
  text-align: center;
  padding: 8px 0;
}

.synergy-label {
  font-size: 13px;
  color: #909399;
  margin-bottom: 6px;
}

.synergy-value {
  font-size: 18px;
  font-weight: 600;
  color: #303133;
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

@media (max-width: 768px) {
  .detail-tags {
    display: flex;
    flex-wrap: wrap;
    gap: 6px;
  }

  .card-header {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
  }

  .stat-item {
    padding: 12px 4px;
  }

  .stat-value {
    font-size: 1.4em;
    overflow-wrap: anywhere;
  }

  .synergy-item {
    padding: 10px 4px;
  }
}
</style>
