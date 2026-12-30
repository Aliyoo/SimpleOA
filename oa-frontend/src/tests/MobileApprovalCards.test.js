import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import MobileApprovalCards from '../components/MobileApprovalCards.vue'

const approval = {
  id: 10,
  status: 'PENDING',
  createTime: '2026-08-30T09:00:00',
  requestType: 'REIMBURSEMENT',
  reimbursementRequest: {
    title: '差旅费用',
    totalAmount: 320,
    applicant: { realName: '张三' },
    project: { name: '移动办公' }
  }
}

const mountCards = (props = {}) => mount(MobileApprovalCards, {
  props: {
    approvals: [approval],
    requestType: 'REIMBURSEMENT',
    selectedApprovals: [],
    total: 1,
    formatDate: (value) => value,
    formatDateTime: (value) => value,
    formatMoney: (value) => `¥${value}`,
    ...props
  },
  global: {
    stubs: {
      'el-checkbox': { props: ['modelValue'], emits: ['change'], template: '<input class="card-checkbox" type="checkbox" :checked="modelValue" @change="$emit(\'change\', $event.target.checked)">' },
      'el-button': { template: '<button @click="$emit(\'click\')"><slot /></button>' },
      'el-tag': { template: '<span><slot /></span>' },
      'el-pagination': { emits: ['current-change'], template: '<button class="next-page" @click="$emit(\'current-change\', 2)">下一页</button>' },
      'el-empty': { template: '<div class="empty" />' }
    }
  }
})

describe('MobileApprovalCards', () => {
  it('显示报销审批的关键信息与移动操作', () => {
    const wrapper = mountCards()
    expect(wrapper.text()).toContain('报销审批 - 差旅费用')
    expect(wrapper.text()).toContain('¥320')
    expect(wrapper.text()).toContain('驳回修改')
  })

  it('可选择待审批记录并触发批量选择事件', async () => {
    const wrapper = mountCards()
    await wrapper.find('.card-checkbox').setValue(true)
    expect(wrapper.emitted('selection-change')[0][0]).toEqual([approval])
  })

  it('保留单条审批与移动分页事件', async () => {
    const wrapper = mountCards()
    await wrapper.findAll('button').find((button) => button.text() === '同意').trigger('click')
    await wrapper.find('.next-page').trigger('click')
    expect(wrapper.emitted('approve')[0][0]).toEqual(approval)
    expect(wrapper.emitted('page-change')[0][0]).toBe(2)
  })

  it('支持请假审批卡片渲染并隐藏驳回修改按钮', async () => {
    const leaveApproval = {
      id: 21,
      status: 'PENDING',
      createTime: '2026-06-01T09:00:00',
      requestType: 'LEAVE',
      leaveRequest: {
        status: 'PENDING_LEADER_APPROVAL',
        leaveType: 'ANNUAL_LEAVE',
        projectName: '智慧园区一期',
        reason: '家庭休假',
        leaveDays: 2,
        startDate: '2026-06-10',
        endDate: '2026-06-11',
        applicant: { realName: '李四' }
      }
    }

    const wrapper = mountCards({
      approvals: [leaveApproval],
      requestType: 'LEAVE'
    })

    expect(wrapper.text()).toContain('请假审批 - 李四')
    expect(wrapper.text()).toContain('智慧园区一期')
    expect(wrapper.text()).toContain('年假')
    expect(wrapper.text()).toContain('家庭休假')
    expect(wrapper.text()).toContain('待领导审批')
    expect(wrapper.find('.card-checkbox').exists()).toBe(true)

    const buttonTexts = wrapper.findAll('button').map((b) => b.text())
    expect(buttonTexts).toContain('同意')
    expect(buttonTexts).toContain('拒绝')
    expect(buttonTexts).not.toContain('驳回修改')

    await wrapper.findAll('button').find((button) => button.text() === '同意').trigger('click')
    expect(wrapper.emitted('approve')[0][0]).toEqual(leaveApproval)
  })

  it('当请假单已批准或已撤回时隐藏审批选择框与操作按钮', () => {
    for (const leaveStatus of ['APPROVED', 'CANCELLED']) {
      const processedLeaveApproval = {
        id: 22,
        status: 'PENDING',
        createTime: '2026-06-01T09:00:00',
        requestType: 'LEAVE',
        leaveRequest: {
          status: leaveStatus,
          leaveType: 'SICK_LEAVE',
          reason: '就医',
          leaveDays: 1,
          startDate: '2026-06-12',
          endDate: '2026-06-12',
          applicant: { realName: '王五' }
        }
      }

      const wrapper = mountCards({
        approvals: [processedLeaveApproval],
        requestType: 'LEAVE'
      })

      expect(wrapper.find('.card-checkbox').exists()).toBe(false)
      const buttonTexts = wrapper.findAll('button').map((b) => b.text())
      expect(buttonTexts).toContain('查看')
      expect(buttonTexts).not.toContain('同意')
      expect(buttonTexts).not.toContain('拒绝')
    }
  })

  it('报销审批缺少 reimbursementRequest 时不渲染查看按钮', () => {
    const brokenApproval = {
      id: 30,
      status: 'PENDING',
      createTime: '2026-09-01T09:00:00',
      requestType: 'REIMBURSEMENT'
    }

    const wrapper = mountCards({ approvals: [brokenApproval] })
    const buttonTexts = wrapper.findAll('button').map((b) => b.text())
    expect(buttonTexts).not.toContain('查看')
    expect(buttonTexts).toContain('同意')
    expect(buttonTexts).toContain('拒绝')
  })

  it('工时与出差卡片业务单存在时正常渲染查看按钮', () => {
    const worktimeApproval = {
      id: 31,
      status: 'PENDING',
      createTime: '2026-09-01T09:00:00',
      requestType: 'WORKTIME',
      workTimeRecord: {
        id: 40,
        date: '2026-09-01',
        hours: 8,
        user: { realName: '张三' },
        project: { name: '项目甲' }
      }
    }
    const tripApproval = {
      id: 32,
      status: 'PENDING',
      createTime: '2026-09-02T09:00:00',
      requestType: 'BUSINESS_TRIP',
      businessTripRequest: {
        id: 41,
        destination: '上海',
        startDate: '2026-09-03',
        endDate: '2026-09-05',
        applicant: { realName: '李四' }
      }
    }

    const wrapper = mountCards({
      approvals: [worktimeApproval, tripApproval],
      requestType: 'WORKTIME'
    })
    const viewButtons = wrapper.findAll('button').filter((b) => b.text() === '查看')
    expect(viewButtons).toHaveLength(2)
  })

  it('支持预算初审与预算变更审批卡片展示及操作', async () => {
    const budgetInitial = {
      id: 41,
      status: 'PENDING',
      createTime: '2026-12-20T10:00:00',
      requestType: 'BUDGET_APPROVAL',
      budget: {
        id: 7,
        name: '2026年度实施预算',
        version: 1,
        totalAmount: 120000,
        project: { name: '智慧政务一期' }
      }
    }
    const budgetChange = {
      id: 42,
      status: 'PENDING',
      createTime: '2026-12-21T10:00:00',
      requestType: 'BUDGET_CHANGE',
      budget: {
        id: 8,
        name: '2026年度实施预算',
        version: 2,
        totalAmount: 150000,
        project: { name: '智慧政务二期' }
      }
    }

    const wrapper = mountCards({
      approvals: [budgetInitial, budgetChange],
      requestType: 'BUDGET'
    })

    expect(wrapper.text()).toContain('预算初审 - 2026年度实施预算')
    expect(wrapper.text()).toContain('智慧政务一期')
    expect(wrapper.text()).toContain('v1')
    expect(wrapper.text()).toContain('¥120000')
    expect(wrapper.text()).toContain('预算变更 - 2026年度实施预算')
    expect(wrapper.text()).toContain('智慧政务二期')
    expect(wrapper.text()).toContain('v2')
    expect(wrapper.text()).toContain('¥150000')

    const viewButtons = wrapper.findAll('button').filter((b) => b.text() === '查看')
    expect(viewButtons).toHaveLength(2)

    await viewButtons[0].trigger('click')
    expect(wrapper.emitted('view')[0][0]).toEqual(budgetInitial)

    const approveButtons = wrapper.findAll('button').filter((b) => b.text() === '同意')
    await approveButtons[1].trigger('click')
    expect(wrapper.emitted('approve')[0][0]).toEqual(budgetChange)
  })
})
