<template>
  <div class="approvals-container oa-page-container">
    <div class="oa-page-content">
      <!-- 筛选条件区域 -->
      <div class="filter-container oa-filter-card">
        <el-form :inline="true" :model="filterForm" class="filter-form">
          <!-- 日期范围筛选 -->
          <el-form-item label="创建日期">
            <OaDateRangePicker
              v-model="filterForm.dateRange"
              type="daterange"
              range-separator="至"
              start-placeholder="开始日期"
              end-placeholder="结束日期"
              format="YYYY-MM-DD"
              value-format="YYYY-MM-DD"
              :shortcuts="dateShortcuts"
              style="width: 320px"
            />
          </el-form-item>

          <!-- 审批状态筛选 -->
          <el-form-item label="审批状态">
            <el-select v-model="filterForm.status" placeholder="全部状态" clearable style="width: 150px">
              <el-option label="待审批" value="PENDING" />
              <el-option label="已通过" value="APPROVED" />
              <el-option label="已驳回待修改" value="RETURNED" />
              <el-option label="已拒绝" value="REJECTED" />
            </el-select>
          </el-form-item>

          <!-- 项目筛选 -->
          <el-form-item v-if="activeTab === 'WORKTIME'" label="项目">
            <el-select
              v-model="filterForm.projectId"
              placeholder="全部项目"
              clearable
              style="width: 200px"
              :loading="projects.length === 0"
            >
              <el-option v-for="project in projects" :key="project.id" :label="project.name" :value="project.id" />
              <template #empty>
                <p class="select-empty-text">{{ projects.length === 0 ? '加载项目列表中...' : '没有匹配的项目' }}</p>
              </template>
            </el-select>
          </el-form-item>

          <!-- 搜索按钮 -->
          <el-form-item>
            <el-button type="primary" @click="handleFilter">搜索</el-button>
            <el-button @click="resetFilter">重置</el-button>
          </el-form-item>
        </el-form>
      </div>

      <!-- 操作按钮区域 -->
      <div class="operation-container">
        <el-button type="primary" @click="handleCreate">新建审批</el-button>
        <el-button type="success" :disabled="selectedApprovals.length === 0" @click="handleBatchApprove"
          >批量通过</el-button
        >
        <el-button type="danger" :disabled="selectedApprovals.length === 0" @click="handleBatchReject"
          >批量拒绝</el-button
        >
      </div>

      <!-- TAB区域 -->
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
        <!-- 工时审批 -->
        <el-tab-pane label="工时审批" name="WORKTIME" lazy>
          <div class="oa-table-card">
            <BaseTable
              class="desktop-approval-table"
              v-loading="loading"
              :data="getApprovalsByType('WORKTIME')"
              :columns="worktimeColumns"
              :show-selection="true"
              :selectable="isSelectable"
              :show-action-column="true"
              action-column-width="240"
              action-column-fixed="right"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('WORKTIME')"
              :show-pagination="getApprovalsTotalByType('WORKTIME') > 0"
              @selection-change="handleSelectionChange"
              @page-change="handleCurrentChange"
              @size-change="handleSizeChange"
            >
              <template #worktimeTitle="{ row }">
                {{ getApprovalTitle(row) }}
              </template>
              <template #worktimeProject="{ row }">
                <template v-if="row.workTimeRecord && row.workTimeRecord.project">
                  {{ row.workTimeRecord.project.name }}
                </template>
              </template>
              <template #worktimeDate="{ row }">
                <template v-if="row.workTimeRecord && row.workTimeRecord.date">
                  {{ formatDate(row.workTimeRecord.date) }}
                </template>
              </template>
              <template #worktimeHours="{ row }">
                <template v-if="row.workTimeRecord && row.workTimeRecord.hours">
                  {{ row.workTimeRecord.hours }} 小时
                </template>
              </template>
              <template #worktimeStatus="{ row }">
                <el-tag :type="getStatusTagType(row.status)">
                  {{ getStatusText(row.status) }}
                </el-tag>
              </template>
              <template #worktimeCreateTime="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
              <template #action="{ row }">
                <el-button v-if="canView(row)" size="small" @click="handleView(row)">查看</el-button>
                <el-button v-if="row.status === 'PENDING'" size="small" type="success" @click="handleApprove(row)"
                  >同意</el-button
                >
                <el-button v-if="row.status === 'PENDING'" size="small" type="danger" @click="handleReject(row)"
                  >拒绝</el-button
                >
              </template>
            </BaseTable>
            <MobileApprovalCards
              :approvals="getApprovalsByType('WORKTIME')"
              request-type="WORKTIME"
              :selected-approvals="selectedApprovals"
              :loading="loading"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('WORKTIME')"
              :format-date="formatDate"
              :format-date-time="formatDateTime"
              :format-money="formatMoney"
              @selection-change="handleSelectionChange"
              @view="handleView"
              @approve="handleApprove"
              @reject="handleReject"
              @page-change="handleCurrentChange"
            />
          </div>
        </el-tab-pane>

        <!-- 请假审批 -->
        <el-tab-pane label="请假审批" name="LEAVE" lazy>
          <div class="oa-table-card">
            <BaseTable
              class="desktop-approval-table"
              v-loading="loading"
              :data="getApprovalsByType('LEAVE')"
              :columns="leaveColumns"
              :show-selection="true"
              :selectable="isSelectable"
              :show-action-column="true"
              action-column-width="240"
              action-column-fixed="right"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('LEAVE')"
              :show-pagination="getApprovalsTotalByType('LEAVE') > 0"
              @selection-change="handleSelectionChange"
              @page-change="handleCurrentChange"
              @size-change="handleSizeChange"
            >
              <template #leaveTitle="{ row }">
                {{ getApprovalTitle(row) }}
              </template>
              <template #leaveProject="{ row }">
                <template v-if="row.leaveRequest">
                  {{ row.leaveRequest.projectName || row.leaveRequest.project?.name || '无关联项目' }}
                </template>
              </template>
              <template #leaveType="{ row }">
                <template v-if="row.leaveRequest">
                  {{ formatLeaveType(row.leaveRequest.leaveType) }}
                </template>
              </template>
              <template #leaveStartDate="{ row }">
                <template v-if="row.leaveRequest && row.leaveRequest.startDate">
                  {{ formatDate(row.leaveRequest.startDate) }}
                </template>
              </template>
              <template #leaveEndDate="{ row }">
                <template v-if="row.leaveRequest && row.leaveRequest.endDate">
                  {{ formatDate(row.leaveRequest.endDate) }}
                </template>
              </template>
              <template #leaveStatus="{ row }">
                <el-tag :type="getLeaveStatusTagType(row.leaveRequest?.status || row.status)">
                  {{ formatLeaveStatus(row.leaveRequest?.status || row.status) }}
                </el-tag>
              </template>
              <template #leaveCreateTime="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
              <template #action="{ row }">
                <el-button v-if="canView(row)" size="small" @click="handleView(row)">查看</el-button>
                <el-button v-if="isApprovalActionable(row)" size="small" type="success" @click="handleApprove(row)"
                  >同意</el-button
                >
                <el-button v-if="isApprovalActionable(row)" size="small" type="danger" @click="handleReject(row)"
                  >拒绝</el-button
                >
              </template>
            </BaseTable>
            <MobileApprovalCards
              :approvals="getApprovalsByType('LEAVE')"
              request-type="LEAVE"
              :selected-approvals="selectedApprovals"
              :loading="loading"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('LEAVE')"
              :format-date="formatDate"
              :format-date-time="formatDateTime"
              :format-money="formatMoney"
              @selection-change="handleSelectionChange"
              @view="handleView"
              @approve="handleApprove"
              @reject="handleReject"
              @page-change="handleCurrentChange"
            />
          </div>
        </el-tab-pane>

        <!-- 出差审批 -->
        <el-tab-pane label="出差审批" name="BUSINESS_TRIP" lazy>
          <div class="oa-table-card">
            <BaseTable
              class="desktop-approval-table"
              v-loading="loading"
              :data="getApprovalsByType('BUSINESS_TRIP')"
              :columns="businessTripColumns"
              :show-selection="true"
              :selectable="isSelectable"
              :show-action-column="true"
              action-column-width="240"
              action-column-fixed="right"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('BUSINESS_TRIP')"
              :show-pagination="getApprovalsTotalByType('BUSINESS_TRIP') > 0"
              @selection-change="handleSelectionChange"
              @page-change="handleCurrentChange"
              @size-change="handleSizeChange"
            >
              <template #tripTitle="{ row }">
                {{ getApprovalTitle(row) }}
              </template>
              <template #tripDestination="{ row }">
                <template v-if="row.businessTripRequest">
                  {{ row.businessTripRequest.destination || '' }}
                </template>
              </template>
              <template #tripStartDate="{ row }">
                <template v-if="row.businessTripRequest && row.businessTripRequest.startDate">
                  {{ formatDate(row.businessTripRequest.startDate) }}
                </template>
              </template>
              <template #tripEndDate="{ row }">
                <template v-if="row.businessTripRequest && row.businessTripRequest.endDate">
                  {{ formatDate(row.businessTripRequest.endDate) }}
                </template>
              </template>
              <template #tripStatus="{ row }">
                <el-tag :type="getStatusTagType(row.status)">
                  {{ getStatusText(row.status) }}
                </el-tag>
              </template>
              <template #tripCreateTime="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
              <template #action="{ row }">
                <el-button v-if="canView(row)" size="small" @click="handleView(row)">查看</el-button>
                <el-button v-if="row.status === 'PENDING'" size="small" type="success" @click="handleApprove(row)"
                  >同意</el-button
                >
                <el-button v-if="row.status === 'PENDING'" size="small" type="danger" @click="handleReject(row)"
                  >拒绝</el-button
                >
              </template>
            </BaseTable>
            <MobileApprovalCards
              :approvals="getApprovalsByType('BUSINESS_TRIP')"
              request-type="BUSINESS_TRIP"
              :selected-approvals="selectedApprovals"
              :loading="loading"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('BUSINESS_TRIP')"
              :format-date="formatDate"
              :format-date-time="formatDateTime"
              :format-money="formatMoney"
              @selection-change="handleSelectionChange"
              @view="handleView"
              @approve="handleApprove"
              @reject="handleReject"
              @page-change="handleCurrentChange"
            />
          </div>
        </el-tab-pane>

        <!-- 报销审批 -->
        <el-tab-pane label="报销审批" name="REIMBURSEMENT" lazy>
          <div class="oa-table-card">
            <BaseTable
              class="desktop-approval-table"
              v-loading="loading"
              :data="getApprovalsByType('REIMBURSEMENT')"
              :columns="reimbursementColumns"
              :show-selection="true"
              :selectable="isSelectable"
              :show-action-column="true"
              action-column-width="340"
              action-column-fixed="right"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('REIMBURSEMENT')"
              :show-pagination="getApprovalsTotalByType('REIMBURSEMENT') > 0"
              @selection-change="handleSelectionChange"
              @page-change="handleCurrentChange"
              @size-change="handleSizeChange"
            >
              <template #reimbTitle="{ row }">
                <template v-if="row.reimbursementRequest">
                  {{ row.reimbursementRequest.title || '' }}
                </template>
              </template>
              <template #reimbAmount="{ row }">
                <template v-if="row.reimbursementRequest && row.reimbursementRequest.totalAmount">
                  <span class="amount-text">
                    {{ formatMoney(row.reimbursementRequest.totalAmount) }}
                  </span>
                </template>
              </template>
              <template #reimbApplicant="{ row }">
                <template v-if="row.reimbursementRequest && row.reimbursementRequest.applicant">
                  {{ row.reimbursementRequest.applicant.realName || row.reimbursementRequest.applicant.username }}
                </template>
              </template>
              <template #reimbProject="{ row }">
                <template v-if="row.reimbursementRequest && row.reimbursementRequest.project">
                  {{ row.reimbursementRequest.project.name || '无' }}
                </template>
                <template v-else>无</template>
              </template>
              <template #reimbStatus="{ row }">
                <el-tag :type="getStatusTagType(getActualStatus(row))">
                  {{ getStatusText(getActualStatus(row)) }}
                </el-tag>
              </template>
              <template #reimbCreateTime="{ row }">
                {{ formatDateTime(row.createTime) }}
              </template>
              <template #action="{ row }">
                <el-button v-if="canView(row)" size="small" @click="handleView(row)">查看</el-button>
                <el-button v-if="row.status === 'PENDING'" size="small" type="success" @click="handleApprove(row)"
                  >同意</el-button
                >
                <el-button v-if="row.status === 'PENDING'" size="small" type="warning" @click="handleReturn(row)"
                  >驳回修改</el-button
                >
                <el-button v-if="row.status === 'PENDING'" size="small" type="danger" @click="handleReject(row)"
                  >拒绝</el-button
                >
              </template>
            </BaseTable>
            <MobileApprovalCards
              :approvals="getApprovalsByType('REIMBURSEMENT')"
              request-type="REIMBURSEMENT"
              :selected-approvals="selectedApprovals"
              :loading="loading"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('REIMBURSEMENT')"
              :format-date="formatDate"
              :format-date-time="formatDateTime"
              :format-money="formatMoney"
              @selection-change="handleSelectionChange"
              @view="handleView"
              @approve="handleApprove"
              @return="handleReturn"
              @reject="handleReject"
              @page-change="handleCurrentChange"
            />
          </div>
        </el-tab-pane>

        <el-tab-pane label="预算审批" name="BUDGET" lazy>
          <div class="oa-table-card">
            <BaseTable
              class="desktop-approval-table"
              :data="getApprovalsByType('BUDGET')"
              :columns="budgetApprovalColumns"
              :show-selection="true"
              :selectable="isSelectable"
              :show-action-column="true"
              action-column-width="220"
              action-column-fixed="right"
              :loading="loading"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('BUDGET')"
              :show-pagination="getApprovalsTotalByType('BUDGET') > 0"
              @selection-change="handleSelectionChange"
              @size-change="handleSizeChange"
              @page-change="handleCurrentChange"
            >
              <template #budgetName="{ row }">{{ row.budget?.name || '-' }}</template>
              <template #projectName="{ row }">{{ row.budget?.project?.name || '-' }}</template>
              <template #approvalType="{ row }">
                <el-tag :type="row.requestType === 'BUDGET_CHANGE' ? 'warning' : 'primary'" size="small">
                  {{ row.requestType === 'BUDGET_CHANGE' ? '预算变更' : '预算初审' }}
                </el-tag>
              </template>
              <template #version="{ row }">v{{ row.budget?.version || 1 }}</template>
              <template #totalAmount="{ row }">{{ formatMoney(row.budget?.totalAmount || 0) }}</template>
              <template #status="{ row }">
                <el-tag :type="getStatusTagType(row.status)" size="small">{{ getStatusText(row.status) }}</el-tag>
              </template>
              <template #createTime="{ row }">{{ formatDateTime(row.createTime) }}</template>
              <template #action="{ row }">
                <el-button v-if="canView(row)" size="small" @click="handleView(row)">查看</el-button>
                <el-button v-if="row.status === 'PENDING'" size="small" type="success" @click="handleApprove(row)"
                  >通过</el-button
                >
                <el-button v-if="row.status === 'PENDING'" size="small" type="danger" @click="handleReject(row)"
                  >拒绝</el-button
                >
              </template>
            </BaseTable>
            <MobileApprovalCards
              :approvals="getApprovalsByType('BUDGET')"
              request-type="BUDGET"
              :selected-approvals="selectedApprovals"
              :loading="loading"
              :current-page="currentPage"
              :page-size="pageSize"
              :total="getApprovalsTotalByType('BUDGET')"
              :format-date="formatDate"
              :format-date-time="formatDateTime"
              :format-money="formatMoney"
              @selection-change="handleSelectionChange"
              @view="handleView"
              @approve="handleApprove"
              @reject="handleReject"
              @page-change="handleCurrentChange"
            />
          </div>
        </el-tab-pane>
      </el-tabs>

      <div v-if="selectedApprovals.length > 0" class="mobile-batch-bar" role="region" aria-label="批量审批操作">
        <span class="mobile-batch-bar__count">已选 {{ selectedApprovals.length }} 项</span>
        <div class="mobile-batch-bar__actions">
          <el-button type="success" @click="handleBatchApprove">批量通过</el-button>
          <el-button type="danger" @click="handleBatchReject">批量拒绝</el-button>
          <el-button @click="selectedApprovals = []">清空</el-button>
        </div>
      </div>
    </div>

    <!-- 报销详情弹框 -->
    <ReimbursementDetail
      v-if="detailDialogVisible"
      :visible="detailDialogVisible"
      :reimbursement="currentApprovalDetail"
      @close="closeDetailDialog"
    />

    <!-- 工时/请假/出差详情弹框 -->
    <ApprovalDetailDialog
      v-if="genericDetailVisible"
      :visible="genericDetailVisible"
      :approval="currentGenericDetail"
      :can-act="Boolean(currentGenericDetail && isApprovalActionable(currentGenericDetail))"
      @close="closeGenericDetailDialog"
      @approve="handleDialogApprove"
      @reject="handleDialogReject"
    />
  </div>
</template>

<script setup>
import { ref, onMounted, defineAsyncComponent } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '../utils/axios'
import { BaseTable, MobileApprovalCards, OaDateRangePicker } from '../components'
import {
  formatMoney,
  formatDate,
  formatReimbursementStatus,
  getReimbursementStatusTagType,
  formatLeaveType,
  formatLeaveStatus,
  getLeaveStatusTagType,
  formatApprovalFlowStatus as getStatusText,
  getApprovalFlowStatusTagType as getStatusTagType
} from '../utils/format.js'

// 懒加载组件
const ReimbursementDetail = defineAsyncComponent(() => import('./ReimbursementDetail.vue'))
const ApprovalDetailDialog = defineAsyncComponent(() => import('../components/ApprovalDetailDialog.vue'))

const router = useRouter()
const approvals = ref([])
const projects = ref([])
const loading = ref(false)
const approvalTable = ref(null)
const selectedApprovals = ref([])

// 分页相关
const currentPage = ref(1)
const pageSize = ref(10)
const totalCount = ref(0)

// TAB相关
const activeTab = ref('WORKTIME')

const budgetApprovalColumns = [
  { prop: 'budgetName', label: '预算名称', minWidth: 170, slot: 'budgetName' },
  { prop: 'projectName', label: '所属项目', minWidth: 150, slot: 'projectName' },
  { prop: 'approvalType', label: '审批类型', width: 110, slot: 'approvalType' },
  { prop: 'version', label: '版本', width: 75, slot: 'version' },
  { prop: 'totalAmount', label: '预算总额', width: 130, slot: 'totalAmount' },
  { prop: 'status', label: '状态', width: 100, slot: 'status' },
  { prop: 'createTime', label: '提交时间', width: 170, slot: 'createTime' },
  { prop: 'action', label: '操作', width: 210, slot: 'action' }
]

// 筛选表单
const filterForm = ref({
  dateRange: [],
  requestType: '',
  status: '',
  projectId: ''
})

const worktimeColumns = [
  { prop: 'title', label: '审批标题', minWidth: 180, slot: 'worktimeTitle' },
  { prop: 'project', label: '项目', minWidth: 120, slot: 'worktimeProject' },
  { prop: 'date', label: '日期', width: 100, slot: 'worktimeDate' },
  { prop: 'details', label: '工时', minWidth: 100, slot: 'worktimeHours' },
  { prop: 'status', label: '状态', width: 90, slot: 'worktimeStatus' },
  { prop: 'createTime', label: '创建时间', width: 160, slot: 'worktimeCreateTime' }
]

const leaveColumns = [
  { prop: 'title', label: '审批标题', minWidth: 180, slot: 'leaveTitle' },
  { prop: 'projectName', label: '关联项目', minWidth: 140, slot: 'leaveProject' },
  { prop: 'leaveType', label: '请假类型', width: 100, slot: 'leaveType' },
  { prop: 'startDate', label: '开始日期', width: 100, slot: 'leaveStartDate' },
  { prop: 'endDate', label: '结束日期', width: 100, slot: 'leaveEndDate' },
  { prop: 'status', label: '状态', width: 90, slot: 'leaveStatus' },
  { prop: 'createTime', label: '创建时间', width: 160, slot: 'leaveCreateTime' }
]

const businessTripColumns = [
  { prop: 'title', label: '审批标题', minWidth: 180, slot: 'tripTitle' },
  { prop: 'destination', label: '目的地', minWidth: 120, slot: 'tripDestination' },
  { prop: 'startDate', label: '开始日期', width: 100, slot: 'tripStartDate' },
  { prop: 'endDate', label: '结束日期', width: 100, slot: 'tripEndDate' },
  { prop: 'status', label: '状态', width: 90, slot: 'tripStatus' },
  { prop: 'createTime', label: '创建时间', width: 160, slot: 'tripCreateTime' }
]

const reimbursementColumns = [
  { prop: 'reimbursementRequest.title', label: '报销标题', minWidth: 180, slot: 'reimbTitle' },
  { prop: 'reimbursementRequest.totalAmount', label: '报销金额', width: 120, slot: 'reimbAmount' },
  { prop: 'reimbursementRequest.applicant', label: '申请人', width: 120, slot: 'reimbApplicant' },
  { prop: 'reimbursementRequest.project', label: '所属项目', width: 150, slot: 'reimbProject' },
  { prop: 'status', label: '状态', width: 120, slot: 'reimbStatus' },
  { prop: 'createTime', label: '创建时间', width: 160, slot: 'reimbCreateTime' }
]

// 日期快捷选项
const dateShortcuts = [
  {
    text: '最近一周',
    value: () => {
      const end = new Date()
      const start = new Date()
      start.setTime(start.getTime() - 3600 * 1000 * 24 * 7)
      return [start, end]
    }
  },
  {
    text: '最近一个月',
    value: () => {
      const end = new Date()
      const start = new Date()
      start.setTime(start.getTime() - 3600 * 1000 * 24 * 30)
      return [start, end]
    }
  },
  {
    text: '最近三个月',
    value: () => {
      const end = new Date()
      const start = new Date()
      start.setTime(start.getTime() - 3600 * 1000 * 24 * 90)
      return [start, end]
    }
  }
]

// 获取审批列表（使用后端分页）
// 请求序号保护：并发/快速切换时只接受最新一次请求的响应，过期响应直接丢弃且不改 loading
let approvalsRequestSeq = 0
const fetchApprovals = async () => {
  const seq = ++approvalsRequestSeq
  loading.value = true
  try {
    // 构建查询参数
    const params = {
      page: currentPage.value - 1, // 后端分页从0开始
      size: pageSize.value,
      requestType: activeTab.value // 添加当前TAB的requestType
    }

    if (filterForm.value.status) {
      params.status = filterForm.value.status
    }

    if (filterForm.value.dateRange && filterForm.value.dateRange.length === 2) {
      params.startDate = filterForm.value.dateRange[0]
      params.endDate = filterForm.value.dateRange[1]
    }

    if (filterForm.value.projectId && activeTab.value === 'WORKTIME') {
      params.projectId = filterForm.value.projectId
    }

    // 使用分页端点
    const response = await api.get('/api/approval/my-approvals/paged', { params })

    // 过期响应直接丢弃，不更新数据也不改 loading（由最新请求负责收尾）
    if (seq !== approvalsRequestSeq) {
      return
    }

    // 更新数据
    approvals.value = response.data.content
    totalCount.value = response.data.totalElements

    // 审批数据加载成功
  } catch (error) {
    if (seq !== approvalsRequestSeq) {
      return
    }
    console.error('获取审批列表失败:', error)
    ElMessage.error('获取审批列表失败: ' + error.message)
  } finally {
    if (seq === approvalsRequestSeq) {
      loading.value = false
    }
  }
}

// 获取项目列表（用于筛选，仅工时审批 Tab 需要，已加载则不重复请求）
const fetchProjects = async () => {
  if (activeTab.value !== 'WORKTIME' || projects.value.length > 0) {
    return
  }
  try {
    // 尝试获取项目列表
    const response = await api.get('/api/projects/options')
    projects.value = response.data
    // 成功获取项目列表
  } catch (error) {
    console.error('获取项目列表失败:', error)

    // 如果获取项目列表失败，尝试从审批列表中提取项目信息
    setTimeout(() => {
      if (approvals.value && approvals.value.length > 0) {
        const projectMap = new Map()

        // 从审批列表中提取项目信息
        approvals.value.forEach((approval) => {
          if (approval.requestType === 'WORKTIME' && approval.workTimeRecord && approval.workTimeRecord.project) {
            const project = approval.workTimeRecord.project
            if (project.id && project.name) {
              projectMap.set(project.id, project)
            }
          }
        })

        // 转换为数组
        projects.value = Array.from(projectMap.values())
        // 从审批列表中提取项目信息
      }
    }, 500) // 延迟执行，确保审批列表已加载
  }
}

const handleCreate = () => {
  // 显示选择对话框
  ElMessageBox.confirm('请选择要创建的审批类型', '创建审批', {
    confirmButtonText: '工时申请',
    cancelButtonText: '请假申请',
    distinguishCancelAndClose: true,
    type: 'info'
  })
    .then(() => {
      // 跳转到工时管理页面
      router.push('/time-management')
    })
    .catch((action) => {
      if (action === 'cancel') {
        // 跳转到请假管理页面
        router.push('/leave-management')
      }
    })
}

// 详情对话框状态
const detailDialogVisible = ref(false)
const currentApprovalDetail = ref(null)
const detailLoading = ref(false)
const genericDetailVisible = ref(false)
const currentGenericDetail = ref(null)

// 是否可查看详情：对应业务单数据齐全时才显示「查看」按钮
const canView = (row) => {
  if (row.requestType === 'REIMBURSEMENT') return !!row.reimbursementRequest?.id
  if (row.requestType === 'WORKTIME') return !!row.workTimeRecord
  if (row.requestType === 'LEAVE') return !!row.leaveRequest
  if (row.requestType === 'BUSINESS_TRIP') return !!row.businessTripRequest
  if (row.requestType === 'BUDGET_APPROVAL' || row.requestType === 'BUDGET_CHANGE') return !!row.budget?.id
  return false
}

const handleView = async (approval) => {
  if (approval.requestType === 'REIMBURSEMENT' && approval.reimbursementRequest) {
    try {
      detailLoading.value = true
      detailDialogVisible.value = true

      // 获取详细的报销信息
      const response = await api.get(`/api/oa/reimbursement/${approval.reimbursementRequest.id}`)
      currentApprovalDetail.value = {
        ...(response.data.data || response.data),
        approvalInfo: approval
      }
    } catch (error) {
      console.error('获取报销详情失败:', error)
      ElMessage.error('获取报销详情失败: ' + (error.response?.data?.message || error.message))
      detailDialogVisible.value = false
    } finally {
      detailLoading.value = false
    }
  } else if (
    approval.requestType === 'WORKTIME' ||
    approval.requestType === 'LEAVE' ||
    approval.requestType === 'BUSINESS_TRIP'
  ) {
    // 工时/请假/出差详情直接展示列表行数据，不额外请求
    currentGenericDetail.value = approval
    genericDetailVisible.value = true
  } else if (
    (approval.requestType === 'BUDGET_APPROVAL' || approval.requestType === 'BUDGET_CHANGE') &&
    approval.budget?.id
  ) {
    router.push({ name: 'BudgetDetail', params: { id: approval.budget.id } })
  } else {
    return
  }
}

// 关闭详情对话框
const closeDetailDialog = () => {
  detailDialogVisible.value = false
  currentApprovalDetail.value = null
}

// 关闭通用详情对话框
const closeGenericDetailDialog = () => {
  genericDetailVisible.value = false
  currentGenericDetail.value = null
}

const handleDialogApprove = async (approval) => {
  closeGenericDetailDialog()
  await handleApprove(approval)
}

const handleDialogReject = async (approval) => {
  closeGenericDetailDialog()
  await handleReject(approval)
}

const handleApprove = async (approval) => {
  try {
    if (approval.requestType === 'LEAVE' && approval.leaveRequest?.id) {
      await api.post(`/api/leave/approve/${approval.leaveRequest.id}`, null, {
        skipGlobalErrorHandler: true
      })
    } else {
      await api.put(`/api/approval/${approval.id}?status=APPROVED`, null, {
        skipGlobalErrorHandler: true
      })
    }

    // 如果是工时审批，同时更新工时记录状态
    if (approval.requestType === 'WORKTIME' && approval.workTimeRecord && approval.workTimeRecord.id) {
      try {
        await api.put(`/api/worktime/approve/${approval.workTimeRecord.id}`)
        // 工时记录状态已更新
      } catch (workTimeError) {
        console.error('更新工时记录状态失败:', workTimeError)
      }
    }

    // 刷新审批列表
    await fetchApprovals()
    ElMessage.success('已通过审批')
  } catch (error) {
    console.error('审批操作失败:', error)
    ElMessage.error(
      '操作失败: ' + (error.response?.data?.message || error.response?.data?.error || error.message)
    )
  }
}

const handleReject = async (approval) => {
  try {
    // 弹出确认对话框,输入拒绝原因
    const { value: comment } = await ElMessageBox.prompt('请输入拒绝原因', '拒绝审批', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      inputPlaceholder: '请输入拒绝原因',
      inputType: 'textarea',
      inputValidator: (value) => {
        if (!value || !value.trim()) {
          return '拒绝原因不能为空'
        }
        return true
      }
    })

    if (approval.requestType === 'LEAVE' && approval.leaveRequest?.id) {
      await api.post(`/api/leave/reject/${approval.leaveRequest.id}`, null, {
        params: { comment },
        skipGlobalErrorHandler: true
      })
    } else {
      await api.put(`/api/approval/${approval.id}?status=REJECTED&comment=${encodeURIComponent(comment)}`, null, {
        skipGlobalErrorHandler: true
      })
    }

    // 刷新审批列表
    await fetchApprovals()
    ElMessage.success('已拒绝审批')
  } catch (error) {
    if (error !== 'cancel') {
      console.error('审批操作失败:', error)
      ElMessage.error(
        '操作失败: ' + (error.response?.data?.message || error.response?.data?.error || error.message)
      )
    }
  }
}

// 驳回修改(仅报销审批)
const handleReturn = async (approval) => {
  try {
    // 弹出确认对话框,输入驳回原因
    const { value: comment } = await ElMessageBox.prompt(
      '请输入驳回原因，申请人可以根据您的意见修改后重新提交',
      '驳回修改',
      {
        confirmButtonText: '确定',
        cancelButtonText: '取消',
        inputPlaceholder: '例如：请补充差旅费的详细说明',
        inputType: 'textarea',
        inputValidator: (value) => {
          if (!value || !value.trim()) {
            return '驳回原因不能为空'
          }
          return true
        }
      }
    )

    // 在comment前添加RETURN:前缀,让后端识别为驳回修改
    const returnComment = `RETURN:${comment}`

    // 更新审批流程状态
    await api.put(`/api/approval/${approval.id}?status=REJECTED&comment=${encodeURIComponent(returnComment)}`, null, {
      skipGlobalErrorHandler: true
    })

    // 刷新审批列表
    await fetchApprovals()
    ElMessage.success('已驳回修改,申请人可重新编辑提交')
  } catch (error) {
    if (error !== 'cancel') {
      console.error('审批操作失败:', error)
      ElMessage.error(
        '操作失败: ' + (error.response?.data?.message || error.response?.data?.error || error.message)
      )
    }
  }
}

// 批量审批通过
const handleBatchApprove = async () => {
  if (selectedApprovals.value.length === 0) {
    ElMessage.warning('请先选择要审批的记录')
    return
  }

  try {
    // 确认操作
    await ElMessageBox.confirm(`确定要批量通过选中的 ${selectedApprovals.value.length} 条审批记录吗？`, '批量审批', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    loading.value = true
    const pendingApprovals = selectedApprovals.value.filter(isApprovalActionable)

    if (pendingApprovals.length === 0) {
      ElMessage.warning('选中的记录中没有待审批的记录')
      loading.value = false
      return
    }

    // 使用批量审批API
    const approvalIds = pendingApprovals.map((approval) => approval.id)
    const response = await api.post('/api/approval/batch-approve', approvalIds)
    // 批量审批成功

    // 刷新审批列表
    await fetchApprovals()
    ElMessage.success(`已批量通过 ${pendingApprovals.length} 条审批`)
  } catch (error) {
    if (error !== 'cancel') {
      console.error('批量审批操作失败:', error)
      ElMessage.error('批量审批失败: ' + (error.message || '未知错误'))
    }
  } finally {
    loading.value = false
  }
}

// 批量审批拒绝
const handleBatchReject = async () => {
  if (selectedApprovals.value.length === 0) {
    ElMessage.warning('请先选择要审批的记录')
    return
  }

  try {
    // 确认操作
    await ElMessageBox.confirm(`确定要批量拒绝选中的 ${selectedApprovals.value.length} 条审批记录吗？`, '批量审批', {
      confirmButtonText: '确定',
      cancelButtonText: '取消',
      type: 'warning'
    })

    loading.value = true
    const pendingApprovals = selectedApprovals.value.filter(isApprovalActionable)

    if (pendingApprovals.length === 0) {
      ElMessage.warning('选中的记录中没有待审批的记录')
      loading.value = false
      return
    }

    // 使用批量审批API
    const approvalIds = pendingApprovals.map((approval) => approval.id)
    const response = await api.post('/api/approval/batch-reject', approvalIds)
    // 批量拒绝成功

    // 刷新审批列表
    await fetchApprovals()
    ElMessage.success(`已批量拒绝 ${pendingApprovals.length} 条审批`)
  } catch (error) {
    if (error !== 'cancel') {
      console.error('批量审批操作失败:', error)
      ElMessage.error('批量审批失败: ' + (error.message || '未知错误'))
    }
  } finally {
    loading.value = false
  }
}

// 表格选择变更事件
const handleSelectionChange = (selection) => {
  selectedApprovals.value = selection
}

// 以审批流和请假业务单状态共同判断，避免处理已失效的请假待办。
const isApprovalActionable = (row) => {
  if (row.status !== 'PENDING') return false
  if (row.requestType === 'LEAVE' || row.leaveRequest) {
    return ['PENDING_MANAGER_APPROVAL', 'PENDING_LEADER_APPROVAL', 'PENDING_HR_APPROVAL'].includes(row.leaveRequest?.status)
  }
  return true
}

// 判断行是否可选择（只有有效的待审批记录可以选择）
const isSelectable = (row) => isApprovalActionable(row)

// 筛选处理
const handleFilter = () => {
  currentPage.value = 1 // 重置到第一页
  fetchApprovals() // 重新获取数据
}

// 重置筛选条件
const resetFilter = () => {
  filterForm.value = {
    dateRange: [],
    requestType: '',
    status: '',
    projectId: ''
  }
  currentPage.value = 1 // 重置到第一页
  fetchApprovals() // 重新获取数据
}

// 分页大小变更
const handleSizeChange = (val) => {
  pageSize.value = val
  currentPage.value = 1 // 重置到第一页
  fetchApprovals() // 重新获取数据
}

// 当前页变更
const handleCurrentChange = (val) => {
  currentPage.value = val
  fetchApprovals() // 重新获取数据
}

// 辅助函数，用于获取审批标题
const getApprovalTitle = (approval) => {
  if (approval.workTimeRecord) {
    return `工时审批 - ${approval.workTimeRecord.user?.realName || approval.workTimeRecord.user?.username || '未知用户'}`
  } else if (approval.leaveRequest) {
    return `请假审批 - ${approval.leaveRequest.applicant?.realName || approval.leaveRequest.applicant?.username || '未知用户'}`
  } else if (approval.businessTripRequest) {
    return `出差审批 - ${approval.businessTripRequest.applicant?.realName || approval.businessTripRequest.applicant?.username || '未知用户'}`
  } else if (approval.reimbursementRequest) {
    const title = approval.reimbursementRequest.title ? ` - ${approval.reimbursementRequest.title}` : ''
    return `报销审批 - ${approval.reimbursementRequest.applicant?.realName || approval.reimbursementRequest.applicant?.username || '未知用户'}${title}`
  } else {
    return '未知审批类型'
  }
}

// 辅助函数，用于获取请求类型文本
const getRequestTypeText = (requestType) => {
  const typeMap = {
    WORKTIME: '工时',
    LEAVE: '请假',
    BUSINESS_TRIP: '出差',
    REIMBURSEMENT: '报销'
  }
  return typeMap[requestType] || requestType
}

// 获取实际状态（报销审批显示报销单状态，其他显示审批流程状态）
const getActualStatus = (row) => {
  if (row.requestType === 'REIMBURSEMENT' && row.reimbursementRequest) {
    return row.reimbursementRequest.status
  }
  return row.status
}

// 辅助函数，用于格式化日期时间
const formatDateTime = (dateTimeStr) => {
  return formatDate(dateTimeStr, 'datetime')
}

// TAB相关函数
// 根据类型获取审批数据（使用后端分页和筛选后的数据）
const getApprovalsByType = (type) => {
  // 后端已经按requestType筛选并分页，前端直接返回数据
  // 只有当前活动TAB的数据会被加载
  return type === activeTab.value ? approvals.value : []
}

// 获取指定类型的审批总数
const getApprovalsTotalByType = (type) => {
  // 使用后端返回的总数
  return type === activeTab.value ? totalCount.value : 0
}

// TAB切换事件
const handleTabChange = (tabName) => {
  activeTab.value = tabName
  currentPage.value = 1 // 重置分页
  selectedApprovals.value = [] // 清空选中

  // 如果切换到非工时类型，清除项目筛选
  if (tabName !== 'WORKTIME') {
    filterForm.value.projectId = ''
  }

  // 切换TAB后重新获取数据；切回工时 Tab 且项目列表未加载时顺带加载
  fetchApprovals()
  fetchProjects()

  // 切换TAB
}

onMounted(async () => {
  // 并行加载审批列表和项目列表，提升页面初始化速度
  await Promise.all([fetchApprovals(), fetchProjects()])
})
</script>

<style scoped>
.approvals-container {
  padding: 0;
}

.filter-container {
  margin-bottom: 28px;
}

.filter-form {
  display: flex;
  flex-wrap: wrap;
}

.filter-form .el-form-item {
  margin-right: 15px;
  margin-bottom: 10px;
}

/* 优化下拉框样式 */
.filter-form .el-select {
  width: 100%;
}

.filter-form .el-select .el-input__inner {
  width: 100%;
}

/* 日期选择器样式 */
.filter-form .el-date-editor.el-input {
  width: 100%;
}

/* 下拉框空状态文本样式 */
.select-empty-text {
  padding: 10px;
  text-align: center;
  color: #909399;
  font-size: 14px;
}

.amount-text {
  font-weight: 600;
  color: #f56c6c;
}

.operation-container {
  margin-bottom: 28px;
  display: flex;
  gap: 10px;
}

.approvals-container .el-table {
  margin-top: 10px;
}

/* 表格内容过长时显示省略号 */
.approvals-container .el-table .cell {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* 确保表头和数据行对齐 */
.approvals-container .el-table th {
  background-color: #f5f7fa !important;
  color: #606266 !important;
  font-weight: bold;
  text-align: center;
}

.approvals-container .el-table td {
  padding: 8px 0;
}

/* 表格行高度固定 */
.approvals-container .el-table .el-table__row {
  height: 55px;
}

/* TAB样式优化 */

/* 空状态样式 */

/* TAB内容区域样式 */
.el-tab-pane {
  margin-top: 20px;
}

.mobile-batch-bar {
  display: none;
}

/* 响应式设计 */
@media (max-width: 768px) {
  .desktop-approval-table {
    display: none;
  }

  .filter-form {
    flex-direction: column;
  }

  .filter-form .el-form-item {
    margin-right: 0;
    margin-bottom: 15px;
  }

  .operation-container {
    flex-direction: column;
    gap: 8px;
  }

  .operation-container .el-button {
    width: 100%;
    margin-left: 0;
    min-height: 44px;
  }

  .mobile-batch-bar {
    position: fixed;
    left: 0;
    right: 0;
    bottom: calc(var(--oa-mobile-nav-height) + env(safe-area-inset-bottom, 0px));
    z-index: calc(var(--oa-z-index-navigation) + 10);
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    padding: 10px 12px;
    background: var(--oa-bg-white);
    border-top: 1px solid var(--oa-border-light);
    box-shadow: 0 -2px 10px rgba(0, 0, 0, 0.08);
  }

  .mobile-batch-bar__count {
    font-size: var(--oa-font-size-sm);
    font-weight: var(--oa-font-weight-medium);
    color: var(--oa-text-primary);
  }

  .mobile-batch-bar__actions {
    display: flex;
    flex: 1 1 auto;
    justify-content: flex-end;
    gap: 8px;
  }

  .mobile-batch-bar__actions :deep(.el-button) {
    min-height: 44px;
    margin-left: 0;
  }
}
</style>
