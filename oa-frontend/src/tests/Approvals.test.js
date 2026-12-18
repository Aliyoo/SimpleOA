import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { ElMessage } from 'element-plus'
import Approvals from '../views/Approvals.vue'
import api from '../utils/axios.js'

vi.mock('../utils/axios.js', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn()
  }
}))

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: vi.fn() })
}))

const BaseTableStub = {
  name: 'BaseTable',
  props: ['data', 'total', 'columns', 'currentPage', 'pageSize', 'loading'],
  emits: ['page-change', 'size-change', 'selection-change'],
  template:
    '<div class="base-table-stub">' +
    '<div v-for="(row, i) in data" :key="row.id || i" class="stub-row"><slot name="action" :row="row" /></div>' +
    '</div>'
}

const ElTabsStub = {
  name: 'ElTabs',
  emits: ['tab-change'],
  template: '<div><slot /></div>'
}

const ApprovalDetailDialogStub = {
  name: 'ApprovalDetailDialog',
  props: ['visible', 'approval'],
  template: '<div v-if="visible" class="approval-detail-stub" />'
}

const mountPage = () =>
  mount(Approvals, {
    global: {
      stubs: {
        BaseTable: BaseTableStub,
        MobileApprovalCards: { template: '<div class="mobile-cards" />' },
        ReimbursementDetail: {
          props: ['visible', 'reimbursement'],
          template: '<div v-if="visible" class="reimb-detail-stub" />'
        },
        ApprovalDetailDialog: ApprovalDetailDialogStub,
        'el-form': { template: '<form><slot /></form>' },
        'el-form-item': { template: '<div><slot /></div>' },
        'el-date-picker': { template: '<input />' },
        'el-select': { template: '<div><slot /></div>' },
        'el-option': { template: '<div />' },
        'el-button': { template: '<button @click="$emit(\'click\')"><slot /></button>' },
        'el-tabs': ElTabsStub,
        'el-tab-pane': { props: ['label', 'name', 'lazy'], template: '<div><slot /></div>' },
        'el-tag': { template: '<span><slot /></span>' }
      },
      directives: { loading: {} }
    }
  })

describe('Approvals 我的审批', () => {
  beforeEach(() => {
    vi.clearAllMocks()
  })

  it('项目下拉数据走轻量 options 接口', async () => {
    api.get.mockImplementation((url) => {
      if (url === '/api/projects/options') {
        return Promise.resolve({ data: [{ id: 1, name: '项目甲' }] })
      }
      return Promise.resolve({ data: { content: [], totalElements: 0 } })
    })

    mountPage()
    await flushPromises()

    expect(api.get).toHaveBeenCalledWith('/api/projects/options')
    expect(api.get).not.toHaveBeenCalledWith('/api/projects')
  })

  it('并发请求时丢弃过期响应，只保留最新数据', async () => {
    // 收集每个请求的 resolver，手动控制返回顺序
    const resolvers = []
    api.get.mockImplementation((url) => {
      if (url === '/api/projects/options') {
        return Promise.resolve({ data: [] })
      }
      return new Promise((resolve) => resolvers.push(resolve))
    })

    const wrapper = mountPage()
    await flushPromises()
    // onMounted: resolvers[0] = 首次审批列表请求
    expect(resolvers).toHaveLength(1)

    // 翻页触发第二次审批列表请求
    const table = wrapper.findComponent(BaseTableStub)
    table.vm.$emit('page-change', 2)
    await flushPromises()
    expect(resolvers).toHaveLength(2)

    const freshRows = [{ id: 2, requestType: 'WORKTIME', status: 'PENDING' }]
    // 先返回最新请求（seq=2）
    resolvers[1]({ data: { content: freshRows, totalElements: 1 } })
    await flushPromises()
    expect(table.props('data')).toEqual(freshRows)
    expect(table.props('total')).toBe(1)

    // 再返回过期请求（seq=1），应被丢弃且不覆盖数据
    resolvers[0]({ data: { content: [{ id: 1, requestType: 'WORKTIME' }], totalElements: 99 } })
    await flushPromises()
    expect(table.props('data')).toEqual(freshRows)
    expect(table.props('total')).toBe(1)
  })

  it('工时行点击「查看」打开通用详情弹窗，不发详情请求也不告警', async () => {
    const warnSpy = vi.spyOn(ElMessage, 'warning').mockImplementation(() => {})
    api.get.mockImplementation((url) => {
      if (url === '/api/projects/options') {
        return Promise.resolve({ data: [] })
      }
      return Promise.resolve({
        data: {
          content: [
            {
              id: 1,
              requestType: 'WORKTIME',
              status: 'PENDING',
              workTimeRecord: {
                id: 9,
                date: '2025-01-10',
                hours: 8,
                workType: '开发',
                description: '接口联调',
                user: { realName: '张三' },
                project: { name: '项目甲' }
              }
            }
          ],
          totalElements: 1
        }
      })
    })

    const wrapper = mountPage()
    await flushPromises()

    const viewButton = wrapper.findAll('button').find((button) => button.text() === '查看')
    expect(viewButton).toBeTruthy()
    await viewButton.trigger('click')
    await flushPromises()

    // 不发起报销详情等额外请求
    expect(api.get.mock.calls.some(([url]) => url.startsWith('/api/oa/reimbursement'))).toBe(false)
    expect(warnSpy).not.toHaveBeenCalled()

    const dialog = wrapper.findComponent(ApprovalDetailDialogStub)
    expect(dialog.exists()).toBe(true)
    expect(dialog.props('visible')).toBe(true)
    expect(dialog.props('approval').id).toBe(1)
    warnSpy.mockRestore()
  })

  it('报销行缺少 reimbursementRequest 时不渲染「查看」按钮', async () => {
    api.get.mockImplementation((url) => {
      if (url === '/api/projects/options') {
        return Promise.resolve({ data: [] })
      }
      return Promise.resolve({
        data: { content: [{ id: 1, requestType: 'REIMBURSEMENT', status: 'PENDING' }], totalElements: 1 }
      })
    })

    const wrapper = mountPage()
    await flushPromises()

    // 切到报销 Tab 触发重新加载
    wrapper.findComponent(ElTabsStub).vm.$emit('tab-change', 'REIMBURSEMENT')
    await flushPromises()

    const reimbTable = wrapper.findAllComponents(BaseTableStub)[3]
    expect(reimbTable.props('data')).toHaveLength(1)
    const buttons = reimbTable.findAll('button')
    expect(buttons.some((button) => button.text() === '查看')).toBe(false)
    // 同意/拒绝等其他按钮不受影响
    expect(buttons.some((button) => button.text() === '同意')).toBe(true)
  })

  it('报销行正常时点击「查看」仍请求报销详情接口', async () => {
    api.get.mockImplementation((url) => {
      if (url === '/api/projects/options') {
        return Promise.resolve({ data: [] })
      }
      if (url === '/api/oa/reimbursement/5') {
        return Promise.resolve({ data: { data: { id: 5, title: '差旅报销' } } })
      }
      return Promise.resolve({
        data: {
          content: [{ id: 1, requestType: 'REIMBURSEMENT', status: 'PENDING', reimbursementRequest: { id: 5 } }],
          totalElements: 1
        }
      })
    })

    const wrapper = mountPage()
    await flushPromises()

    wrapper.findComponent(ElTabsStub).vm.$emit('tab-change', 'REIMBURSEMENT')
    await flushPromises()

    const reimbTable = wrapper.findAllComponents(BaseTableStub)[3]
    const viewButton = reimbTable.findAll('button').find((button) => button.text() === '查看')
    expect(viewButton).toBeTruthy()
    await viewButton.trigger('click')
    await flushPromises()

    expect(api.get).toHaveBeenCalledWith('/api/oa/reimbursement/5')
  })
})
