import { formatDateOnly } from './dateOnly.js'

export const formatMoney = (amount, precision = 2, currency = '¥') => {
  if (amount === null || amount === undefined || amount === '') return `${currency}0.00`
  const numAmount = Number(amount)
  return isNaN(numAmount) ? `${currency}0.00` : `${currency}${numAmount.toFixed(precision)}`
}

export const formatDate = (date, format = 'date') => {
  if (!date) return '-'
  try {
    if (format === 'date') {
      const formattedDateOnly = formatDateOnly(date)
      if (formattedDateOnly) return formattedDateOnly
    }
    const d = new Date(date)
    if (isNaN(d.getTime())) return '-'
    if (format === 'datetime') return d.toLocaleString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit' })
    if (format === 'time') return d.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit', second: '2-digit' })
    return d.toLocaleDateString('zh-CN', { year: 'numeric', month: '2-digit', day: '2-digit' })
  } catch (error) {
    console.error('日期格式化错误:', error)
    return '-'
  }
}

export const LEAVE_TYPE_LABELS = {
  ANNUAL_LEAVE: '年假',
  SICK_LEAVE: '病假',
  PERSONAL_LEAVE: '事假',
  MARRIAGE_LEAVE: '婚假',
  MATERNITY_LEAVE: '产假',
  PATERNITY_LEAVE: '陪产假',
  BEREAVEMENT_LEAVE: '丧假',
  OTHER: '其他'
}

export const formatLeaveType = (type) => LEAVE_TYPE_LABELS[type] || type || '-'

export const LEAVE_STATUS_LABELS = {
  DRAFT: '草稿',
  PENDING_MANAGER_APPROVAL: '待经理审批',
  PENDING_LEADER_APPROVAL: '待领导审批',
  PENDING_HR_APPROVAL: '待人事审批',
  APPROVED: '已通过',
  REJECTED: '已拒绝',
  CANCELLED: '已撤回'
}

export const formatLeaveStatus = (status) => LEAVE_STATUS_LABELS[status] || status || '-'

export const getLeaveStatusTagType = (status) => ({
  DRAFT: 'info',
  PENDING_MANAGER_APPROVAL: 'warning',
  PENDING_LEADER_APPROVAL: 'warning',
  PENDING_HR_APPROVAL: 'warning',
  APPROVED: 'success',
  REJECTED: 'danger',
  CANCELLED: 'info'
}[status] || 'primary')

export const formatReimbursementStatus = (status) => ({
  DRAFT: '草稿', PENDING_MANAGER_APPROVAL: '待项目经理审批', PENDING_LEADER_APPROVAL: '待领导审批',
  PENDING_FINANCE_REVIEW: '待财务审查', APPROVED: '已通过', RETURNED: '已驳回待修改', REJECTED: '已拒绝'
}[status] || status)

export const getReimbursementStatusTagType = (status) => ({
  DRAFT: 'info', PENDING_MANAGER_APPROVAL: 'warning', PENDING_LEADER_APPROVAL: 'warning',
  PENDING_FINANCE_REVIEW: 'warning', APPROVED: 'success', RETURNED: 'warning', REJECTED: 'danger'
}[status] || 'primary')

export const formatApprovalStatus = (status) => ({ PENDING: '待审批', APPROVED: '已通过', REJECTED: '已拒绝' }[status] || status)
export const getApprovalStatusTagType = (status) => ({ PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger' }[status] || 'primary')

export const APPROVAL_FLOW_STATUS_LABELS = {
  DRAFT: '草稿',
  PENDING: '待审批',
  PENDING_MANAGER_APPROVAL: '待项目经理审批',
  PENDING_LEADER_APPROVAL: '待领导审批',
  PENDING_HR_APPROVAL: '待人事审批',
  CANCELLED: '已撤回',
  PENDING_FINANCE_REVIEW: '待财务审查',
  APPROVED: '已通过',
  RETURNED: '已驳回待修改',
  REJECTED: '已拒绝'
}

export const formatApprovalFlowStatus = (status) => APPROVAL_FLOW_STATUS_LABELS[status] || status

export const getApprovalFlowStatusTagType = (status) => ({
  DRAFT: 'info',
  PENDING: 'warning',
  PENDING_MANAGER_APPROVAL: 'warning',
  PENDING_LEADER_APPROVAL: 'warning',
  PENDING_HR_APPROVAL: 'warning',
  CANCELLED: 'info',
  PENDING_FINANCE_REVIEW: 'warning',
  APPROVED: 'success',
  RETURNED: 'warning',
  REJECTED: 'danger'
}[status] || 'info')
export const formatWorkTimeStatus = (approved) => approved ? '已审批' : '待审批'
export const getWorkTimeStatusTagType = (approved) => approved ? 'success' : 'warning'
export const formatFileSize = (bytes) => {
  if (bytes === 0) return '0 B'
  const k = 1024
  const sizes = ['B', 'KB', 'MB', 'GB', 'TB']
  const i = Math.floor(Math.log(bytes) / Math.log(k))
  return parseFloat((bytes / Math.pow(k, i)).toFixed(2)) + ' ' + sizes[i]
}
export const formatPercentage = (value, precision = 1) => value === null || value === undefined || isNaN(value) ? '0%' : `${Number(value).toFixed(precision)}%`
export const formatNumber = (num) => {
  if (num === null || num === undefined || num === '') return '0'
  const value = Number(num)
  return isNaN(value) ? '0' : value.toLocaleString('zh-CN')
}
