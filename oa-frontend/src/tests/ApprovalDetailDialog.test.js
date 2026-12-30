import { describe, expect, it } from 'vitest'
import { mount } from '@vue/test-utils'
import ApprovalDetailDialog from '../components/ApprovalDetailDialog.vue'

const mountDialog = (approval, extraProps = {}) =>
  mount(ApprovalDetailDialog, {
    props: { visible: true, approval, ...extraProps },
    global: {
      stubs: {
        'el-dialog': {
          template: '<div class="dialog"><slot name="header" /><slot /><slot name="footer" /></div>'
        },
        'el-descriptions': { template: '<div><slot /></div>' },
        'el-descriptions-item': {
          props: ['label'],
          template: '<div class="desc-item"><span class="desc-label">{{ label }}</span><slot /></div>'
        },
        'el-tag': { template: '<span><slot /></span>' },
        'el-button': {
          emits: ['click'],
          template: '<button @click="$emit(\'click\')"><slot /></button>'
        }
      }
    }
  })

describe('ApprovalDetailDialog 通用审批详情弹窗', () => {
  it('工时审批展示申请人、项目、工时与工作内容', () => {
    const wrapper = mountDialog({
      id: 1,
      requestType: 'WORKTIME',
      status: 'PENDING',
      comment: null,
      createTime: '2025-01-10T08:00:00',
      workTimeRecord: {
        id: 9,
        date: '2025-01-10',
        hours: 8,
        workType: '开发',
        description: '接口联调',
        user: { realName: '张三', username: 'zhangsan' },
        project: { name: '项目甲' }
      }
    })

    const text = wrapper.text()
    expect(text).toContain('工时审批详情')
    expect(text).toContain('张三')
    expect(text).toContain('项目甲')
    expect(text).toContain('8 小时')
    expect(text).toContain('开发')
    expect(text).toContain('接口联调')
    expect(text).toContain('待审批')
    // 无审批意见显示占位符
    expect(text).toContain('-')
  })

  it('请假审批展示请假类型、天数、原因与状态', () => {
    const wrapper = mountDialog({
      id: 2,
      requestType: 'LEAVE',
      status: 'PENDING',
      comment: '同意请假',
      createTime: '2026-06-01T09:00:00',
      leaveRequest: {
        id: 4,
        status: 'PENDING_LEADER_APPROVAL',
        leaveType: 'ANNUAL_LEAVE',
        startDate: '2026-06-10 09:00',
        endDate: '2026-06-11 18:00',
        reason: '家庭休假',
        leaveDays: 2,
        comment: null,
        projectId: null,
        projectName: null,
        applicant: { realName: '李四', username: 'lisi' }
      }
    })

    const text = wrapper.text()
    expect(text).toContain('请假审批详情')
    expect(text).toContain('李四')
    expect(text).toContain('年假')
    expect(text).toContain('无关联项目')
    expect(text).toContain('2026-06-10 09:00')
    expect(text).toContain('2 天')
    expect(text).toContain('家庭休假')
    expect(text).toContain('待领导审批')
    expect(text).toContain('同意请假')
  })

  it('出差审批展示目的地、天数、事由与状态', () => {
    const wrapper = mountDialog({
      id: 3,
      requestType: 'BUSINESS_TRIP',
      status: 'APPROVED',
      comment: null,
      createTime: '2026-03-01T10:00:00',
      businessTripRequest: {
        id: 6,
        destination: '上海',
        startDate: '2026-03-01',
        endDate: '2026-03-03',
        days: 3,
        reason: '客户拜访',
        applicant: { realName: '王五', username: 'wangwu' }
      }
    })

    const text = wrapper.text()
    expect(text).toContain('出差审批详情')
    expect(text).toContain('王五')
    expect(text).toContain('上海')
    expect(text).toContain('3 天')
    expect(text).toContain('客户拜访')
    expect(text).toContain('已通过')
  })

  it('字段为空时统一显示占位符', () => {
    const wrapper = mountDialog({
      id: 4,
      requestType: 'WORKTIME',
      status: 'PENDING',
      comment: null,
      createTime: null,
      workTimeRecord: {
        id: 10,
        date: null,
        hours: null,
        workType: null,
        description: null,
        user: null,
        project: null
      }
    })

    const items = wrapper.findAll('.desc-item')
    // 申请人/项目/日期/工时/工作类型/工作内容 全部为空，均显示 '-'
    for (const item of items) {
      const value = item.text().replace(item.find('.desc-label').text(), '')
      expect(value).toBeTruthy()
    }
    expect(wrapper.findAll('.desc-item').length).toBe(9)
    // 除状态外其余字段均为 '-'
    const dashItems = items.filter((item) => item.text().endsWith('-'))
    expect(dashItems.length).toBeGreaterThanOrEqual(7)
  })

  it('默认不显示同意/拒绝按钮，仅显示关闭按钮', () => {
    const wrapper = mountDialog({
      id: 5,
      requestType: 'WORKTIME',
      status: 'PENDING',
      workTimeRecord: { id: 11 }
    })

    const buttons = wrapper.findAll('button').map((btn) => btn.text())
    expect(buttons).toEqual(['关闭'])
    expect(wrapper.text()).not.toContain('同意')
    expect(wrapper.text()).not.toContain('拒绝')
  })

  it('canAct 为 true 时显示同意/拒绝按钮并触发对应事件', async () => {
    const approval = {
      id: 6,
      requestType: 'LEAVE',
      status: 'PENDING',
      leaveRequest: { id: 12, status: 'PENDING_LEADER_APPROVAL', leaveType: 'ANNUAL_LEAVE' }
    }
    const wrapper = mountDialog(approval, { canAct: true })

    const buttons = wrapper.findAll('button')
    expect(buttons.map((btn) => btn.text())).toEqual(['同意', '拒绝', '关闭'])

    await buttons[0].trigger('click')
    expect(wrapper.emitted('approve')).toEqual([[approval]])

    await buttons[1].trigger('click')
    expect(wrapper.emitted('reject')).toEqual([[approval]])

    await buttons[2].trigger('click')
    expect(wrapper.emitted('close')).toHaveLength(1)
  })
})
