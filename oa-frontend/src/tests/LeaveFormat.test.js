import { describe, expect, it } from 'vitest'
import { formatLeaveStatus, formatLeaveType, getLeaveStatusTagType } from '../utils/format.js'

describe('leave contract formatting', () => {
  it('maps all backend leave statuses and tag types', () => {
    expect(formatLeaveStatus('DRAFT')).toBe('草稿')
    expect(formatLeaveStatus('PENDING_MANAGER_APPROVAL')).toBe('待经理审批')
    expect(formatLeaveStatus('PENDING_LEADER_APPROVAL')).toBe('待领导审批')
    expect(formatLeaveStatus('PENDING_HR_APPROVAL')).toBe('待人事审批')
    expect(formatLeaveStatus('APPROVED')).toBe('已通过')
    expect(formatLeaveStatus('REJECTED')).toBe('已拒绝')
    expect(formatLeaveStatus('CANCELLED')).toBe('已撤回')

    expect(getLeaveStatusTagType('DRAFT')).toBe('info')
    expect(getLeaveStatusTagType('PENDING_MANAGER_APPROVAL')).toBe('warning')
    expect(getLeaveStatusTagType('PENDING_LEADER_APPROVAL')).toBe('warning')
    expect(getLeaveStatusTagType('PENDING_HR_APPROVAL')).toBe('warning')
    expect(getLeaveStatusTagType('APPROVED')).toBe('success')
    expect(getLeaveStatusTagType('REJECTED')).toBe('danger')
    expect(getLeaveStatusTagType('CANCELLED')).toBe('info')
  })

  it('maps all 8 LeaveType enum values rather than the legacy type field', () => {
    expect(formatLeaveType('ANNUAL_LEAVE')).toBe('年假')
    expect(formatLeaveType('SICK_LEAVE')).toBe('病假')
    expect(formatLeaveType('PERSONAL_LEAVE')).toBe('事假')
    expect(formatLeaveType('MARRIAGE_LEAVE')).toBe('婚假')
    expect(formatLeaveType('MATERNITY_LEAVE')).toBe('产假')
    expect(formatLeaveType('PATERNITY_LEAVE')).toBe('陪产假')
    expect(formatLeaveType('BEREAVEMENT_LEAVE')).toBe('丧假')
    expect(formatLeaveType('OTHER')).toBe('其他')
  })

  it('returns safe fallbacks for empty and unknown values', () => {
    expect(formatLeaveType(null)).toBe('-')
    expect(formatLeaveType(undefined)).toBe('-')
    expect(formatLeaveType('')).toBe('-')
    expect(formatLeaveType('CUSTOM_LEAVE')).toBe('CUSTOM_LEAVE')

    expect(formatLeaveStatus(null)).toBe('-')
    expect(formatLeaveStatus('')).toBe('-')
    expect(formatLeaveStatus('CUSTOM_STATUS')).toBe('CUSTOM_STATUS')
    expect(getLeaveStatusTagType('UNKNOWN')).toBe('primary')
  })
})
