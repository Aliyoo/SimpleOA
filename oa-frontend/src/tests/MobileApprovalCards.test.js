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
})
