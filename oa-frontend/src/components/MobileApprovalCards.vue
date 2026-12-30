<template>
  <section class="mobile-approval-cards" :aria-busy="loading">
    <div v-if="approvals.length" class="mobile-approval-cards__list">
      <article v-for="approval in approvals" :key="approval.id" class="mobile-approval-card">
        <header class="mobile-approval-card__header">
          <el-checkbox
            v-if="canAct(approval)"
            :model-value="isSelected(approval.id)"
            :aria-label="`选择${getTitle(approval)}`"
            @change="toggleSelection(approval, $event)"
          />
          <span v-else class="mobile-approval-card__selection-placeholder" aria-hidden="true"></span>
          <div class="mobile-approval-card__heading">
            <h3>{{ getTitle(approval) }}</h3>
            <p>{{ formatDateTime(approval.createTime) }}</p>
          </div>
          <el-tag :type="getStatusTagType(getDisplayStatus(approval))" size="small">
            {{ getStatusText(getDisplayStatus(approval)) }}
          </el-tag>
        </header>

        <dl class="mobile-approval-card__details">
          <template v-for="item in getDetails(approval)" :key="item.label">
            <dt>{{ item.label }}</dt>
            <dd>{{ item.value || '-' }}</dd>
          </template>
        </dl>

        <footer class="mobile-approval-card__actions">
          <el-button v-if="canView(approval)" size="small" @click="$emit('view', approval)">查看</el-button>
          <template v-if="canAct(approval)">
            <el-button size="small" type="success" @click="$emit('approve', approval)">同意</el-button>
            <el-button
              v-if="requestType === 'REIMBURSEMENT'"
              size="small"
              type="warning"
              @click="$emit('return', approval)"
            >
              驳回修改
            </el-button>
            <el-button size="small" type="danger" @click="$emit('reject', approval)">拒绝</el-button>
          </template>
        </footer>
      </article>
    </div>
    <el-empty v-else-if="!loading" description="暂无审批记录" />

    <div v-if="total > 0" class="mobile-approval-cards__pagination">
      <el-pagination
        :current-page="currentPage"
        :page-size="pageSize"
        :total="total"
        layout="prev, pager, next"
        small
        background
        @current-change="$emit('page-change', $event)"
      />
    </div>
  </section>
</template>

<script setup>
import { computed } from 'vue'
import { formatLeaveType, formatLeaveStatus, getLeaveStatusTagType } from '../utils/format.js'

const props = defineProps({
  approvals: { type: Array, default: () => [] },
  requestType: { type: String, required: true },
  selectedApprovals: { type: Array, default: () => [] },
  loading: { type: Boolean, default: false },
  currentPage: { type: Number, default: 1 },
  pageSize: { type: Number, default: 10 },
  total: { type: Number, default: 0 },
  formatDate: { type: Function, required: true },
  formatDateTime: { type: Function, required: true },
  formatMoney: { type: Function, required: true }
})

const emit = defineEmits(['selection-change', 'view', 'approve', 'return', 'reject', 'page-change'])

const selectedIds = computed(() => new Set(props.selectedApprovals.map((approval) => approval.id)))
const isSelected = (id) => selectedIds.value.has(id)

const toggleSelection = (approval, selected) => {
  const next = props.selectedApprovals.filter((item) => item.id !== approval.id)
  if (selected) next.push(approval)
  emit('selection-change', next)
}

const getTitle = (approval) => {
  if (approval.workTimeRecord)
    return `工时审批 - ${approval.workTimeRecord.user?.realName || approval.workTimeRecord.user?.username || '未知用户'}`
  if (approval.leaveRequest)
    return `请假审批 - ${approval.leaveRequest.applicant?.realName || approval.leaveRequest.applicant?.username || '未知用户'}`
  if (approval.businessTripRequest)
    return `出差审批 - ${approval.businessTripRequest.applicant?.realName || approval.businessTripRequest.applicant?.username || '未知用户'}`
  if (approval.reimbursementRequest)
    return `报销审批 - ${approval.reimbursementRequest.title || approval.reimbursementRequest.applicant?.realName || '未命名申请'}`
  if (approval.budget)
    return `${approval.requestType === 'BUDGET_CHANGE' ? '预算变更' : '预算初审'} - ${approval.budget.name || '未命名预算'}`
  return '未知审批类型'
}

const getDisplayStatus = (approval) => approval.leaveRequest?.status || approval.reimbursementRequest?.status || approval.status

const getStatusText = (status) => props.requestType === 'LEAVE' ? (status === 'PENDING' ? '待审批' : formatLeaveStatus(status)) : ({ DRAFT: '草稿', PENDING: '待审批', PENDING_MANAGER_APPROVAL: '待项目经理审批', PENDING_LEADER_APPROVAL: '待领导审批', PENDING_FINANCE_REVIEW: '待财务审查', APPROVED: '已通过', RETURNED: '已驳回待修改', REJECTED: '已拒绝' })[status] || status

const getStatusTagType = (status) => props.requestType === 'LEAVE' ? (status === 'PENDING' ? 'warning' : getLeaveStatusTagType(status)) : ({ DRAFT: 'info', PENDING: 'warning', PENDING_MANAGER_APPROVAL: 'warning', PENDING_LEADER_APPROVAL: 'warning', PENDING_FINANCE_REVIEW: 'warning', APPROVED: 'success', RETURNED: 'warning', REJECTED: 'danger' })[status] || 'info'

const canView = (approval) => {
  if (approval.requestType === 'REIMBURSEMENT') return !!approval.reimbursementRequest?.id
  if (approval.requestType === 'WORKTIME') return !!approval.workTimeRecord
  if (approval.requestType === 'LEAVE') return !!approval.leaveRequest
  if (approval.requestType === 'BUSINESS_TRIP') return !!approval.businessTripRequest
  if (approval.requestType === 'BUDGET_APPROVAL' || approval.requestType === 'BUDGET_CHANGE') return !!approval.budget?.id
  return false
}

const canAct = (approval) => {
  if (approval.status !== 'PENDING') return false
  if (props.requestType === 'LEAVE') {
    return ['PENDING_MANAGER_APPROVAL', 'PENDING_LEADER_APPROVAL', 'PENDING_HR_APPROVAL'].includes(approval.leaveRequest?.status)
  }
  return true
}

const getDetails = (approval) => {
  if (approval.workTimeRecord) {
    return [
      { label: '项目', value: approval.workTimeRecord.project?.name },
      { label: '日期', value: approval.workTimeRecord.date ? props.formatDate(approval.workTimeRecord.date) : '' },
      {
        label: '工时',
        value: approval.workTimeRecord.hours === undefined ? '' : `${approval.workTimeRecord.hours} 小时`
      }
    ]
  }
  if (approval.leaveRequest)
    return [
      { label: '关联项目', value: approval.leaveRequest.projectName || approval.leaveRequest.project?.name || '无关联项目' },
      { label: '请假类型', value: formatLeaveType(approval.leaveRequest.leaveType) },
      { label: '原因', value: approval.leaveRequest.reason },
      { label: '请假天数', value: approval.leaveRequest.leaveDays },
      {
        label: '开始日期',
        value: approval.leaveRequest.startDate ? props.formatDate(approval.leaveRequest.startDate) : ''
      },
      { label: '结束日期', value: approval.leaveRequest.endDate ? props.formatDate(approval.leaveRequest.endDate) : '' }
    ]
  if (approval.businessTripRequest)
    return [
      { label: '目的地', value: approval.businessTripRequest.destination },
      {
        label: '开始日期',
        value: approval.businessTripRequest.startDate ? props.formatDate(approval.businessTripRequest.startDate) : ''
      },
      {
        label: '结束日期',
        value: approval.businessTripRequest.endDate ? props.formatDate(approval.businessTripRequest.endDate) : ''
      }
    ]
  if (approval.reimbursementRequest)
    return [
      {
        label: '申请人',
        value: approval.reimbursementRequest.applicant?.realName || approval.reimbursementRequest.applicant?.username
      },
      { label: '所属项目', value: approval.reimbursementRequest.project?.name || '无' },
      {
        label: '报销金额',
        value:
          approval.reimbursementRequest.totalAmount === undefined
            ? ''
            : props.formatMoney(approval.reimbursementRequest.totalAmount)
      }
    ]
  if (approval.budget)
    return [
      { label: '所属项目', value: approval.budget.project?.name || '-' },
      { label: '审批类型', value: approval.requestType === 'BUDGET_CHANGE' ? '预算变更' : '预算初审' },
      { label: '版本', value: `v${approval.budget.version || 1}` },
      { label: '预算总额', value: props.formatMoney(approval.budget.totalAmount || 0) }
    ]
  return []
}
</script>

<style scoped>
.mobile-approval-cards {
  display: none;
}

@media (max-width: 768px) {
  .mobile-approval-cards {
    display: block;
  }
  .mobile-approval-cards__list {
    display: grid;
    gap: 12px;
  }
  .mobile-approval-card {
    padding: 14px;
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    background: var(--oa-bg-white);
    box-shadow: var(--oa-shadow-light);
  }
  .mobile-approval-card__header {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr) auto;
    gap: 10px;
    align-items: start;
  }
  .mobile-approval-card__header :deep(.el-checkbox) {
    min-width: 44px;
    min-height: 44px;
    margin: -10px 0 -10px -10px;
    display: inline-flex;
    align-items: center;
    justify-content: center;
  }
  .mobile-approval-card__selection-placeholder {
    width: 24px;
  }
  .mobile-approval-card__heading h3 {
    margin: 0;
    font-size: var(--oa-font-size-base);
    color: var(--oa-text-primary);
    line-height: 1.45;
  }
  .mobile-approval-card__heading p {
    margin: 4px 0 0;
    color: var(--oa-text-secondary);
    font-size: var(--oa-font-size-sm);
  }
  .mobile-approval-card__details {
    display: grid;
    grid-template-columns: auto minmax(0, 1fr);
    gap: 8px 12px;
    margin: 14px 0;
    font-size: var(--oa-font-size-sm);
  }
  .mobile-approval-card__details dt {
    color: var(--oa-text-secondary);
  }
  .mobile-approval-card__details dd {
    min-width: 0;
    margin: 0;
    color: var(--oa-text-regular);
    overflow-wrap: anywhere;
  }
  .mobile-approval-card__actions {
    display: flex;
    flex-wrap: wrap;
    gap: 8px;
    padding-top: 12px;
    border-top: 1px solid var(--oa-border-lighter);
  }
  .mobile-approval-card__actions :deep(.el-button) {
    flex: 1 1 calc(50% - 4px);
    min-height: 44px;
    margin-left: 0;
  }
  .mobile-approval-cards__pagination {
    display: flex;
    justify-content: center;
    margin-top: 16px;
  }
}
</style>
