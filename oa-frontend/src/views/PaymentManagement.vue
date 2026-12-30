<template>
  <div class="payment-management-container oa-page-container">
    <div class="oa-page-content">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <el-tab-pane label="回款台账" name="ledger">
          <div class="oa-filter-card collection-filter">
            <el-select
              v-model="filters.projectId"
              placeholder="全部项目"
              clearable
              filterable
              class="collection-filter__item"
              @change="handleFilterProjectChange"
            >
              <el-option v-for="project in projectList" :key="project.id" :label="project.name" :value="project.id" />
            </el-select>

            <el-select
              v-model="filters.contractId"
              placeholder="全部合同"
              clearable
              filterable
              :disabled="!filters.projectId"
              class="collection-filter__item"
            >
              <el-option
                v-for="contract in filterContractList"
                :key="contract.id"
                :label="`${contract.name}（${formatMoney(contract.amount)}）`"
                :value="contract.id"
              />
            </el-select>

            <el-select v-model="filters.status" class="collection-filter__status">
              <el-option label="全部状态" value="ALL" />
              <el-option label="有效回款" value="ACTIVE" />
              <el-option label="已作废" value="VOID" />
            </el-select>

            <OaDateRangePicker
              v-model="filters.dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
              class="collection-filter__date"
            />

            <el-button type="primary" plain @click="fetchCollections">查询</el-button>
            <el-button @click="resetFilters">重置</el-button>
            <el-button v-if="canWriteCollections" type="primary" @click="openCreateDialog">新增回款</el-button>
          </div>

          <div class="oa-table-card">
            <el-table v-loading="ledgerLoading" :data="collectionList" row-key="id" empty-text="暂无回款记录">
              <el-table-column prop="projectName" label="项目" min-width="140" show-overflow-tooltip />
              <el-table-column label="关联合同" min-width="170" show-overflow-tooltip>
                <template #default="{ row }">
                  <span v-if="row.contractName">{{ row.contractName }}</span>
                  <el-tag v-else type="warning" size="small">历史未关联</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="contractClientName" label="合同甲方" min-width="140" show-overflow-tooltip>
                <template #default="{ row }">{{ row.contractClientName || '-' }}</template>
              </el-table-column>
              <el-table-column label="回款金额" width="130" align="right">
                <template #default="{ row }">
                  <span :class="{ 'collection-amount--void': row.voided }">{{ formatMoney(row.amount) }}</span>
                  <el-tag v-if="row.overCollected && !row.voided" type="warning" size="small" class="collection-tag">
                    超额
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="collectionDate" label="回款日期" width="115" />
              <el-table-column label="方式" width="95">
                <template #default="{ row }">{{ formatMethod(row.collectionMethod) }}</template>
              </el-table-column>
              <el-table-column prop="paymentReference" label="流水号/凭证" min-width="130" show-overflow-tooltip>
                <template #default="{ row }">{{ row.paymentReference || '-' }}</template>
              </el-table-column>
              <el-table-column label="状态" width="90">
                <template #default="{ row }">
                  <el-tag :type="row.voided ? 'info' : 'success'" size="small">
                    {{ row.voided ? '已作废' : '有效' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="recordedByName" label="登记人" width="100">
                <template #default="{ row }">{{ row.recordedByName || '-' }}</template>
              </el-table-column>
              <el-table-column label="备注/作废原因" min-width="170" show-overflow-tooltip>
                <template #default="{ row }">
                  <span v-if="row.voided" class="collection-void-reason">
                    作废：{{ row.voidReason || '-' }}
                  </span>
                  <span v-else>{{ row.remarks || '-' }}</span>
                </template>
              </el-table-column>
              <el-table-column v-if="canWriteCollections" label="操作" width="120" fixed="right">
                <template #default="{ row }">
                  <template v-if="!row.voided">
                    <el-button link type="primary" size="small" @click="openEditDialog(row)">编辑</el-button>
                    <el-button link type="danger" size="small" @click="openVoidDialog(row)">作废</el-button>
                  </template>
                  <span v-else class="collection-readonly">已作废</span>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-tab-pane>

        <el-tab-pane label="月度看板" name="statistics">
          <div class="statistics-container">
            <div class="oa-filter-card collection-filter">
              <OaDateRangePicker
                v-model="statisticsDateRange"
                type="monthrange"
                range-separator="至"
                start-placeholder="开始月份"
                end-placeholder="结束月份"
                format="YYYY-MM"
                value-format="YYYY-MM"
                @change="fetchStatisticsData"
              />
              <el-button type="primary" plain @click="fetchStatisticsData">刷新看板</el-button>
            </div>

            <div class="collection-summary-grid">
              <div class="oa-section-card collection-summary-card">
                <div class="collection-summary-label">本时段有效回款总额</div>
                <div class="collection-summary-value">{{ formatMoney(dashboardSummary.totalAmount) }}</div>
              </div>
              <div class="oa-section-card collection-summary-card">
                <div class="collection-summary-label">有效回款笔数</div>
                <div class="collection-summary-value">{{ dashboardSummary.collectionCount || 0 }}</div>
              </div>
              <div class="oa-section-card collection-summary-card">
                <div class="collection-summary-label">涉及项目数</div>
                <div class="collection-summary-value">{{ dashboardSummary.projectCount || 0 }}</div>
              </div>
            </div>

            <div class="oa-table-card">
              <BaseTable :data="statisticsData" :columns="statisticsColumns" :show-pagination="false" />
            </div>

            <div class="chart-container oa-section-card">
              <div class="oa-section-header">
                <h3 class="oa-section-title">项目有效回款分布</h3>
              </div>
              <el-empty v-if="!statisticsData.length" description="暂无有效回款数据" />
              <div v-else id="paymentStatisticsChart" style="width: 100%; height: 360px"></div>
            </div>
          </div>
        </el-tab-pane>

        <el-tab-pane label="计划回款提醒" name="reminder">
          <div class="oa-table-card">
            <el-table v-loading="reminderLoading" :data="reminderList" row-key="termId" empty-text="暂无计划回款提醒">
              <el-table-column prop="projectName" label="项目" min-width="140" show-overflow-tooltip />
              <el-table-column prop="contractName" label="合同" min-width="150" show-overflow-tooltip />
              <el-table-column prop="termName" label="付款期数" min-width="120" show-overflow-tooltip />
              <el-table-column label="计划金额" width="120" align="right">
                <template #default="{ row }">{{ formatMoney(row.plannedAmount) }}</template>
              </el-table-column>
              <el-table-column prop="plannedDate" label="计划收款日" width="115" />
              <el-table-column label="合同累计已回" width="130" align="right">
                <template #default="{ row }">{{ formatMoney(row.contractCollectedAmount) }}</template>
              </el-table-column>
              <el-table-column prop="daysLeft" label="剩余天数" width="95" align="center" />
              <el-table-column label="状态" width="95">
                <template #default="{ row }">
                  <el-tag :type="getStatusTagType(row.status)" size="small">{{ row.status }}</el-tag>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-tab-pane>

        <el-tab-pane label="回款统计报表" name="report">
          <div class="oa-filter-card collection-filter">
            <el-select
              v-model="reportFilters.projectIds"
              placeholder="全部项目"
              multiple
              collapse-tags
              filterable
              clearable
              class="collection-filter__projects"
            >
              <el-option v-for="project in projectList" :key="project.id" :label="project.name" :value="project.id" />
            </el-select>

            <OaDateRangePicker
              v-model="reportFilters.dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
              class="collection-filter__date"
            />

            <el-button type="primary" plain @click="fetchReport">查询报表</el-button>
            <el-button type="success" :loading="reportExporting" @click="exportReport">导出 Excel</el-button>
          </div>

          <div class="collection-summary-grid collection-summary-grid--four">
            <div class="oa-section-card collection-summary-card">
              <div class="collection-summary-label">已签合同总额</div>
              <div class="collection-summary-value">{{ formatMoney(reportSummary.totalContractAmount) }}</div>
            </div>
            <div class="oa-section-card collection-summary-card">
              <div class="collection-summary-label">总共回款额</div>
              <div class="collection-summary-value">{{ formatMoney(reportSummary.totalCollectedAmount) }}</div>
            </div>
            <div class="oa-section-card collection-summary-card">
              <div class="collection-summary-label">待回款额</div>
              <div
                class="collection-summary-value"
                :class="{ 'collection-summary-value--warning': reportSummary.totalPendingAmount < -1e-6 }"
              >
                {{ formatMoney(reportSummary.totalPendingAmount) }}
              </div>
            </div>
            <div class="oa-section-card collection-summary-card">
              <div class="collection-summary-label">本时段回款额</div>
              <div class="collection-summary-value">{{ formatMoney(reportSummary.totalPeriodCollectedAmount) }}</div>
            </div>
          </div>

          <div class="oa-table-card">
            <el-table v-loading="reportLoading" :data="reportRows" row-key="contractId" empty-text="暂无已签合同回款数据">
              <el-table-column prop="projectName" label="项目名称" min-width="140" show-overflow-tooltip />
              <el-table-column prop="projectManagerName" label="项目经理" width="100">
                <template #default="{ row }">{{ row.projectManagerName || '-' }}</template>
              </el-table-column>
              <el-table-column prop="contractName" label="合同名称" min-width="160" show-overflow-tooltip />
              <el-table-column prop="clientName" label="合同甲方" min-width="150" show-overflow-tooltip />
              <el-table-column prop="signDate" label="签订日期" width="110">
                <template #default="{ row }">{{ row.signDate || '-' }}</template>
              </el-table-column>
              <el-table-column label="合同额" width="130" align="right">
                <template #default="{ row }">{{ formatMoney(row.contractAmount) }}</template>
              </el-table-column>
              <el-table-column label="总共回款额" width="130" align="right">
                <template #default="{ row }">{{ formatMoney(row.totalCollectedAmount) }}</template>
              </el-table-column>
              <el-table-column label="待回款额" width="160" align="right">
                <template #default="{ row }">
                  <div class="collection-report__pending">
                    <span :class="{ 'collection-summary-value--warning': row.overCollected }">
                      {{ formatMoney(row.pendingAmount) }}
                    </span>
                    <el-tag v-if="row.overCollected" type="warning" size="small" class="collection-tag">
                      超额 {{ formatMoney(row.overCollectedAmount) }}
                    </el-tag>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="本时段内回款额" width="140" align="right">
                <template #default="{ row }">{{ formatMoney(row.periodCollectedAmount) }}</template>
              </el-table-column>
            </el-table>
          </div>
        </el-tab-pane>
      </el-tabs>

      <el-dialog
        v-model="collectionDialogVisible"
        :title="editingCollectionId ? '编辑回款记录' : '新增回款记录'"
        width="560px"
        destroy-on-close
      >
        <el-form ref="collectionFormRef" :model="collectionForm" :rules="collectionRules" label-width="100px">
          <el-form-item label="所属项目" prop="projectId">
            <el-select
              v-model="collectionForm.projectId"
              placeholder="请选择项目"
              filterable
              style="width: 100%"
              @change="handleFormProjectChange"
            >
              <el-option v-for="project in projectList" :key="project.id" :label="project.name" :value="project.id" />
            </el-select>
          </el-form-item>

          <el-form-item label="关联合同" prop="contractId">
            <el-select
              v-model="collectionForm.contractId"
              placeholder="请先选择项目再选择合同"
              filterable
              :disabled="!collectionForm.projectId"
              :loading="formContractsLoading"
              style="width: 100%"
            >
              <el-option
                v-for="contract in formContractList"
                :key="contract.id"
                :label="formatContractOptionLabel(contract)"
                :value="contract.id"
              />
            </el-select>
          </el-form-item>

          <el-alert
            v-if="selectedContractHint"
            :title="selectedContractHint"
            :type="willOverCollect ? 'warning' : 'info'"
            :closable="false"
            show-icon
            class="collection-dialog__hint"
          />

          <el-form-item label="回款金额" prop="amount">
            <el-input-number
              v-model="collectionForm.amount"
              :min="0.01"
              :precision="2"
              :controls="false"
              placeholder="请输入回款金额"
              style="width: 100%"
            />
          </el-form-item>

          <el-form-item label="回款日期" prop="collectionDate">
            <el-date-picker
              v-model="collectionForm.collectionDate"
              type="date"
              placeholder="选择回款日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </el-form-item>

          <el-form-item label="回款方式" prop="collectionMethod">
            <el-select v-model="collectionForm.collectionMethod" placeholder="请选择回款方式" clearable style="width: 100%">
              <el-option
                v-for="method in paymentMethods"
                :key="method.value"
                :label="method.label"
                :value="method.value"
              />
            </el-select>
          </el-form-item>

          <el-form-item label="流水号/凭证" prop="paymentReference">
            <el-input v-model="collectionForm.paymentReference" placeholder="可选，如银行回单号" />
          </el-form-item>

          <el-form-item label="备注" prop="remarks">
            <el-input v-model="collectionForm.remarks" type="textarea" :rows="3" placeholder="请输入备注信息" />
          </el-form-item>
        </el-form>

        <template #footer>
          <el-button @click="collectionDialogVisible = false">取消</el-button>
          <el-button type="primary" :loading="submitting" @click="submitCollection">保存</el-button>
        </template>
      </el-dialog>

      <el-dialog v-model="voidDialogVisible" title="作废回款记录" width="460px" destroy-on-close>
        <el-alert
          title="回款记录不允许物理删除；作废后将保留审计痕迹且不再计入合同累计回款与统计看板。"
          type="warning"
          :closable="false"
          show-icon
          class="collection-dialog__hint"
        />
        <el-form ref="voidFormRef" :model="voidForm" :rules="voidRules" label-width="90px">
          <el-form-item label="作废原因" prop="reason">
            <el-input
              v-model="voidForm.reason"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="请填写作废原因（必填）"
            />
          </el-form-item>
        </el-form>
        <template #footer>
          <el-button @click="voidDialogVisible = false">取消</el-button>
          <el-button type="danger" :loading="voiding" @click="confirmVoid">确认作废</el-button>
        </template>
      </el-dialog>
    </div>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { initEchartsInstance } from '@/utils/echartsLoader'
import api from '../utils/axios.js'
import BaseTable from '@/components/BaseTable.vue'
import OaDateRangePicker from '@/components/OaDateRangePicker.vue'
import { useUserStore } from '@/stores/user'
import { canManageProjectFinancials } from '@/utils/projectFinancials'

const userStore = useUserStore()
const canWriteCollections = computed(() => canManageProjectFinancials(userStore.user))

const activeTab = ref('ledger')
const projectList = ref([])
const filterContractList = ref([])
const formContractList = ref([])
const formContractsLoading = ref(false)

const collectionList = ref([])
const ledgerLoading = ref(false)
const reminderList = ref([])
const reminderLoading = ref(false)

const reportFilters = reactive({
  projectIds: [],
  dateRange: []
})
const reportLoading = ref(false)
const reportExporting = ref(false)
const reportRows = ref([])
const reportSummary = reactive({
  contractCount: 0,
  overCollectedCount: 0,
  totalContractAmount: 0,
  totalCollectedAmount: 0,
  totalPendingAmount: 0,
  totalPeriodCollectedAmount: 0
})

const statisticsDateRange = ref([])
const statisticsData = ref([])
const dashboardSummary = reactive({
  totalAmount: 0,
  collectionCount: 0,
  projectCount: 0
})

const filters = reactive({
  projectId: null,
  contractId: null,
  status: 'ALL',
  dateRange: []
})

const paymentMethods = [
  { value: 'bank', label: '银行转账' },
  { value: 'cash', label: '现金' },
  { value: 'check', label: '支票' },
  { value: 'other', label: '其他' }
]

const statisticsColumns = [
  { prop: 'projectName', label: '项目' },
  { prop: 'totalAmount', label: '有效回款总额' },
  { prop: 'collectionCount', label: '回款笔数' }
]

const collectionDialogVisible = ref(false)
const editingCollectionId = ref(null)
const editingOriginalAmount = ref(0)
const editingOriginalContractId = ref(null)
const submitting = ref(false)
const collectionFormRef = ref(null)

const collectionForm = reactive({
  projectId: null,
  contractId: null,
  amount: null,
  collectionDate: '',
  collectionMethod: 'bank',
  paymentReference: '',
  remarks: ''
})

const collectionRules = {
  projectId: [{ required: true, message: '请选择所属项目', trigger: 'change' }],
  contractId: [{ required: true, message: '新回款必须关联合同', trigger: 'change' }],
  amount: [
    {
      required: true,
      validator: (_rule, value, callback) => {
        if (value === null || value === undefined || Number(value) <= 0) {
          callback(new Error('回款金额必须大于0'))
          return
        }
        callback()
      },
      trigger: 'change'
    }
  ],
  collectionDate: [{ required: true, message: '请选择回款日期', trigger: 'change' }]
}

const voidDialogVisible = ref(false)
const voidTargetId = ref(null)
const voiding = ref(false)
const voidFormRef = ref(null)
const voidForm = reactive({
  reason: ''
})
const voidRules = {
  reason: [
    { required: true, message: '作废原因不能为空', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (!String(value || '').trim()) {
          callback(new Error('作废原因不能为空'))
          return
        }
        callback()
      },
      trigger: 'blur'
    }
  ]
}

const selectedFormContract = computed(
  () => formContractList.value.find((contract) => contract.id === collectionForm.contractId) || null
)

const projectedCollectedAmount = computed(() => {
  const contract = selectedFormContract.value
  if (!contract) return 0
  let base = Number(contract.collectedAmount || 0)
  if (editingCollectionId.value && editingOriginalContractId.value === contract.id) {
    base -= Number(editingOriginalAmount.value || 0)
  }
  return base + Number(collectionForm.amount || 0)
})

const willOverCollect = computed(() => {
  const contract = selectedFormContract.value
  if (!contract || !contract.amount) return false
  return projectedCollectedAmount.value > Number(contract.amount) + 1e-6
})

const selectedContractHint = computed(() => {
  const contract = selectedFormContract.value
  if (!contract) return ''
  const contractAmount = Number(contract.amount || 0)
  const collected = Number(contract.collectedAmount || 0)
  const pending = contractAmount - collected
  if (willOverCollect.value) {
    return `合同额 ${formatMoney(contractAmount)}，当前累计 ${formatMoney(collected)}；保存后将超出合同额 ${formatMoney(
      projectedCollectedAmount.value - contractAmount
    )}（允许录入，台账与报表将明确标识超额）。`
  }
  return `合同额 ${formatMoney(contractAmount)}，已回款 ${formatMoney(collected)}，待回款 ${formatMoney(pending)}`
})

const formatMoney = (value) => {
  if (value === null || value === undefined || Number.isNaN(Number(value))) return '¥0.00'
  return `¥${Number(value).toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

const formatMethod = (value) =>
  paymentMethods.find((method) => method.value === value)?.label || value || '-'

const formatContractOptionLabel = (contract) =>
  `${contract.name}（额 ${formatMoney(contract.amount)} / 已回 ${formatMoney(contract.collectedAmount || 0)}）`

const fetchProjects = async () => {
  try {
    const response = await api.get('/api/projects')
    projectList.value = Array.isArray(response.data) ? response.data : []
  } catch (error) {
    ElMessage.error('获取项目列表失败: ' + (error.response?.data?.message || error.message))
  }
}

const fetchContractsByProject = async (projectId) => {
  if (!projectId) return []
  const response = await api.get(`/api/projects/${projectId}/contracts`)
  return Array.isArray(response.data) ? response.data : []
}

const handleFilterProjectChange = async (projectId) => {
  filters.contractId = null
  filterContractList.value = []
  if (!projectId) return
  try {
    filterContractList.value = await fetchContractsByProject(projectId)
  } catch {
    filterContractList.value = []
  }
}

const handleFormProjectChange = async (projectId) => {
  collectionForm.contractId = null
  formContractList.value = []
  if (!projectId) return
  formContractsLoading.value = true
  try {
    formContractList.value = await fetchContractsByProject(projectId)
  } catch (error) {
    ElMessage.error('获取项目合同失败: ' + (error.response?.data?.message || error.message))
  } finally {
    formContractsLoading.value = false
  }
}

const fetchCollections = async () => {
  ledgerLoading.value = true
  try {
    const params = { status: filters.status || 'ALL' }
    if (filters.projectId) params.projectId = filters.projectId
    if (filters.contractId) params.contractId = filters.contractId
    if (filters.dateRange?.length === 2) {
      params.startDate = filters.dateRange[0]
      params.endDate = filters.dateRange[1]
    }
    const response = await api.get('/api/collections', { params })
    collectionList.value = Array.isArray(response.data) ? response.data : []
  } catch (error) {
    ElMessage.error('获取回款台账失败: ' + (error.response?.data?.message || error.message))
  } finally {
    ledgerLoading.value = false
  }
}

const resetFilters = () => {
  filters.projectId = null
  filters.contractId = null
  filters.status = 'ALL'
  filters.dateRange = []
  filterContractList.value = []
  fetchCollections()
}

const fetchStatisticsData = async () => {
  if (!statisticsDateRange.value || statisticsDateRange.value.length !== 2) {
    return
  }
  try {
    const response = await api.get('/api/collections/stats/monthly', {
      params: {
        startMonth: statisticsDateRange.value[0],
        endMonth: statisticsDateRange.value[1]
      }
    })
    const payload = response.data || {}
    dashboardSummary.totalAmount = payload.totalAmount || 0
    dashboardSummary.collectionCount = payload.collectionCount || 0
    dashboardSummary.projectCount = payload.projectCount || 0
    statisticsData.value = Array.isArray(payload.byProject) ? payload.byProject : []
    await nextTick()
    renderChart()
  } catch (error) {
    ElMessage.error('获取月度看板失败: ' + (error.response?.data?.message || error.message))
  }
}

const renderChart = async () => {
  const chartDom = document.getElementById('paymentStatisticsChart')
  if (!chartDom || !statisticsData.value.length) return
  const myChart = await initEchartsInstance(chartDom)
  if (!myChart || !chartDom.isConnected) return
  myChart.setOption({
    tooltip: { trigger: 'item' },
    legend: { orient: 'vertical', left: 'left' },
    series: [
      {
        name: '有效回款分布',
        type: 'pie',
        radius: '55%',
        data: statisticsData.value.map((item) => ({
          value: item.totalAmount,
          name: item.projectName
        }))
      }
    ]
  })
}

const fetchReminderList = async () => {
  reminderLoading.value = true
  try {
    const response = await api.get('/api/collections/reminders')
    reminderList.value = Array.isArray(response.data) ? response.data : []
  } catch (error) {
    ElMessage.error('获取提醒列表失败: ' + (error.response?.data?.message || error.message))
  } finally {
    reminderLoading.value = false
  }
}

const handleTabChange = (tabName) => {
  if (tabName === 'statistics') {
    fetchStatisticsData()
  } else if (tabName === 'reminder') {
    fetchReminderList()
  } else if (tabName === 'report') {
    fetchReport()
  }
}

const buildReportParams = () => {
  const params = new URLSearchParams()
  if (reportFilters.dateRange?.length === 2) {
    params.append('startDate', reportFilters.dateRange[0])
    params.append('endDate', reportFilters.dateRange[1])
  }
  if (Array.isArray(reportFilters.projectIds)) {
    reportFilters.projectIds.forEach((projectId) => {
      if (projectId !== null && projectId !== undefined) {
        params.append('projectIds', String(projectId))
      }
    })
  }
  return params
}

const fetchReport = async () => {
  reportLoading.value = true
  try {
    const response = await api.get('/api/collections/reports/summary', {
      params: buildReportParams()
    })
    const payload = response.data || {}
    reportSummary.contractCount = payload.contractCount || 0
    reportSummary.overCollectedCount = payload.overCollectedCount || 0
    reportSummary.totalContractAmount = payload.totalContractAmount || 0
    reportSummary.totalCollectedAmount = payload.totalCollectedAmount || 0
    reportSummary.totalPendingAmount = payload.totalPendingAmount || 0
    reportSummary.totalPeriodCollectedAmount = payload.totalPeriodCollectedAmount || 0
    reportRows.value = Array.isArray(payload.rows) ? payload.rows : []
  } catch (error) {
    ElMessage.error('获取回款统计报表失败: ' + (error.response?.data?.message || error.message))
  } finally {
    reportLoading.value = false
  }
}

const exportReport = async () => {
  reportExporting.value = true
  try {
    const response = await api.get('/api/collections/reports/export', {
      params: buildReportParams(),
      responseType: 'blob'
    })
    const blob = new Blob([response.data], {
      type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'
    })
    const url = window.URL.createObjectURL(blob)
    const link = document.createElement('a')
    link.href = url
    const rangeSuffix =
      reportFilters.dateRange?.length === 2 ? `_${reportFilters.dateRange[0]}_${reportFilters.dateRange[1]}` : ''
    link.download = `合同回款统计报表${rangeSuffix}.xlsx`
    document.body.appendChild(link)
    link.click()
    document.body.removeChild(link)
    window.URL.revokeObjectURL(url)
    ElMessage.success('报表导出成功')
  } catch (error) {
    ElMessage.error('导出失败: ' + (error.response?.data?.message || error.message))
  } finally {
    reportExporting.value = false
  }
}

const resetCollectionForm = () => {
  editingCollectionId.value = null
  editingOriginalAmount.value = 0
  editingOriginalContractId.value = null
  collectionForm.projectId = null
  collectionForm.contractId = null
  collectionForm.amount = null
  collectionForm.collectionDate = new Date().toISOString().slice(0, 10)
  collectionForm.collectionMethod = 'bank'
  collectionForm.paymentReference = ''
  collectionForm.remarks = ''
  formContractList.value = []
}

const openCreateDialog = () => {
  resetCollectionForm()
  collectionDialogVisible.value = true
}

const openEditDialog = async (row) => {
  resetCollectionForm()
  editingCollectionId.value = row.id
  editingOriginalAmount.value = Number(row.amount || 0)
  editingOriginalContractId.value = row.contractId || null
  collectionForm.projectId = row.projectId
  collectionForm.amount = row.amount
  collectionForm.collectionDate = row.collectionDate || ''
  collectionForm.collectionMethod = row.collectionMethod || 'bank'
  collectionForm.paymentReference = row.paymentReference || ''
  collectionForm.remarks = row.remarks || ''
  collectionDialogVisible.value = true
  if (row.projectId) {
    formContractsLoading.value = true
    try {
      formContractList.value = await fetchContractsByProject(row.projectId)
      collectionForm.contractId = row.contractId || null
    } finally {
      formContractsLoading.value = false
    }
  }
}

const submitCollection = async () => {
  if (!collectionFormRef.value) return
  try {
    await collectionFormRef.value.validate()
  } catch {
    return
  }

  submitting.value = true
  try {
    const payload = {
      projectId: collectionForm.projectId,
      contractId: collectionForm.contractId,
      amount: collectionForm.amount,
      collectionDate: collectionForm.collectionDate,
      collectionMethod: collectionForm.collectionMethod,
      paymentReference: collectionForm.paymentReference,
      remarks: collectionForm.remarks
    }
    if (editingCollectionId.value) {
      await api.put(`/api/collections/${editingCollectionId.value}`, payload)
      ElMessage.success('回款记录更新成功')
    } else {
      await api.post('/api/collections', payload)
      ElMessage.success('回款记录录入成功')
    }
    collectionDialogVisible.value = false
    fetchCollections()
    fetchStatisticsData()
    fetchReminderList()
  } catch (error) {
    ElMessage.error('保存失败: ' + (error.response?.data?.message || error.message))
  } finally {
    submitting.value = false
  }
}

const openVoidDialog = (row) => {
  voidTargetId.value = row.id
  voidForm.reason = ''
  voidDialogVisible.value = true
}

const confirmVoid = async () => {
  if (!voidFormRef.value) return
  try {
    await voidFormRef.value.validate()
  } catch {
    return
  }
  voiding.value = true
  try {
    await api.post(`/api/collections/${voidTargetId.value}/void`, {
      reason: voidForm.reason.trim()
    })
    ElMessage.success('回款记录已作废')
    voidDialogVisible.value = false
    fetchCollections()
    fetchStatisticsData()
    fetchReminderList()
  } catch (error) {
    ElMessage.error('作废失败: ' + (error.response?.data?.message || error.message))
  } finally {
    voiding.value = false
  }
}

const getStatusTagType = (status) => {
  switch (status) {
    case '已覆盖':
      return 'success'
    case '待回款':
      return 'warning'
    case '已逾期':
      return 'danger'
    default:
      return 'info'
  }
}

onMounted(() => {
  const now = new Date()
  const year = now.getFullYear()
  const month = String(now.getMonth() + 1).padStart(2, '0')
  const lastDay = new Date(year, now.getMonth() + 1, 0).getDate()
  statisticsDateRange.value = [`${year}-${month}`, `${year}-${month}`]
  reportFilters.dateRange = [`${year}-${month}-01`, `${year}-${month}-${String(lastDay).padStart(2, '0')}`]

  fetchProjects()
  fetchCollections()
  fetchReminderList()
})
</script>

<style scoped>
.payment-management-container {
  padding: 0;
}

.collection-filter {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
}

.collection-filter__item {
  width: 210px;
}

.collection-filter__status {
  width: 130px;
}

.collection-filter__date {
  width: 260px;
}

.collection-summary-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 12px;
  margin-bottom: 12px;
}

.collection-summary-grid--four {
  grid-template-columns: repeat(4, minmax(0, 1fr));
}

.collection-filter__projects {
  width: 260px;
}

.collection-summary-value--warning {
  color: #e6a23c;
}

.collection-report__pending {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 2px;
}

.collection-summary-card {
  padding: 16px;
}

.collection-summary-label {
  font-size: 13px;
  color: #606266;
  margin-bottom: 6px;
}

.collection-summary-value {
  font-size: 22px;
  font-weight: 600;
  color: #303133;
}

.collection-amount--void {
  color: #909399;
  text-decoration: line-through;
}

.collection-tag {
  margin-left: 6px;
}

.collection-void-reason,
.collection-readonly {
  color: #909399;
  font-size: 12px;
}

.collection-dialog__hint {
  margin-bottom: 14px;
}

@media (max-width: 768px) {
  .collection-summary-grid,
  .collection-summary-grid--four {
    grid-template-columns: 1fr;
  }

  .collection-filter__item,
  .collection-filter__projects,
  .collection-filter__status,
  .collection-filter__date {
    width: 100%;
  }
}
</style>
