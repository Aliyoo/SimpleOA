import { describe, expect, it } from 'vitest'
import { formatLeaveStatus, formatLeaveType, getLeaveStatusTagType } from '../utils/format.js'

describe('leave contract formatting', () => {
  it('maps all backend leave statuses', () => {
    expect(formatLeaveStatus('DRAFT')).toBe('草稿')
    expect(formatLeaveStatus('PENDING_MANAGER_APPROVAL')).toBe('待经理审批')
    expect(formatLeaveStatus('PENDING_HR_APPROVAL')).toBe('待人事审批')
    expect(formatLeaveStatus('APPROVED')).toBe('已通过')
    expect(formatLeaveStatus('REJECTED')).toBe('已拒绝')
    expect(formatLeaveStatus('CANCELLED')).toBe('已撤回')
    expect(getLeaveStatusTagType('REJECTED')).toBe('danger')
  })

  it('maps LeaveRequest leaveType rather than the legacy type field', () => {
    expect(formatLeaveType('ANNUAL_LEAVE')).toBe('年假')
    expect(formatLeaveType('PERSONAL_LEAVE')).toBe('事假')
  })
})
