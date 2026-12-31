import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import { createPinia, setActivePinia } from 'pinia'
import ElementPlus from 'element-plus'
import {
  getTimeGreeting,
  formatCurrencyCompact,
  computeProgressPercent,
  getWorktimeStatusMeta,
  getBudgetStatusMeta,
  buildDashboardQuickActions
} from '@/utils/dashboardFormat'
import Dashboard from '@/views/Dashboard.vue'
import { useUserStore } from '@/stores/user'

const mockPush = vi.fn()
const mockChartInstance = {
  setOption: vi.fn(),
  resize: vi.fn(),
  dispose: vi.fn(),
  isDisposed: vi.fn(() => false)
}

vi.mock('vue-router', () => ({
  useRouter: () => ({ push: mockPush })
}))

vi.mock('@/utils/echartsLoader', () => ({
  initEchartsInstance: vi.fn(async () => mockChartInstance)
}))

const mockGet = vi.fn()
vi.mock('@/utils/axios.js', () => ({
  default: {
    get: (...args) => mockGet(...args)
  }
}))

vi.mock('@/utils/storage', () => ({
  getItem: (_key, fallback) => fallback,
  setItem: vi.fn(),
  removeItem: vi.fn(),
  clearUserData: vi.fn()
}))

describe('dashboardFormat utils', () => {
  it('返回对应时段问候语', () => {
    expect(getTimeGreeting(new Date('2026-12-31T07:30:00'))).toBe('早上好')
    expect(getTimeGreeting(new Date('2026-12-31T10:30:00'))).toBe('上午好')
    expect(getTimeGreeting(new Date('2026-12-31T15:30:00'))).toBe('下午好')
    expect(getTimeGreeting(new Date('2026-12-31T20:30:00'))).toBe('晚上好')
  })

  it('紧凑金额格式化与进度百分比边界正确', () => {
    expect(formatCurrencyCompact(0)).toBe('¥0')
    expect(formatCurrencyCompact(9800)).toBe('¥9,800')
    expect(formatCurrencyCompact(125000)).toBe('¥12.5万')
    expect(computeProgressPercent(0, 100)).toBe(0)
    expect(computeProgressPercent(150, 100)).toBe(100)
    expect(computeProgressPercent(50, 0)).toBe(0)
  })

  it('工时状态与预算状态语义正确', () => {
    expect(getWorktimeStatusMeta(8, 8).label).toBe('已达标')
    expect(getWorktimeStatusMeta(4, 8).label).toBe('进行中')
    expect(getWorktimeStatusMeta(0, 8).label).toBe('待填报')
    expect(getBudgetStatusMeta(50).type).toBe('success')
    expect(getBudgetStatusMeta(85).type).toBe('warning')
    expect(getBudgetStatusMeta(98).type).toBe('danger')
  })

  it('快捷操作包含待我审批徽标', () => {
    const actions = buildDashboardQuickActions({ pendingApprovalCount: 7 })
    const approval = actions.find((a) => a.key === 'approvals')
    expect(approval?.badge).toBe(7)
  })
})

describe('Dashboard.vue', () => {
  beforeEach(() => {
    vi.clearAllMocks()
    setActivePinia(createPinia())
  })

  const mountDashboard = async (user, roleApiResponder) => {
    const store = useUserStore()
    store.user = user
    store.permissions = []
    mockGet.mockImplementation(roleApiResponder)

    const wrapper = mount(Dashboard, {
      attachTo: document.body,
      global: {
        plugins: [ElementPlus]
      }
    })
    await flushPromises()
    return wrapper
  }

  it('员工视角渲染个人工时与待办任务，不显示团队切换和财务概览', async () => {
    const wrapper = await mountDashboard(
      { id: 10, username: 'alice', realName: '爱丽丝', roles: [{ name: 'ROLE_USER' }] },
      (url) => {
        if (url.startsWith('/api/dashboard/stats')) {
          return Promise.resolve({
            data: {
              pendingApprovalCount: 0,
              myPendingRequestCount: 2,
              myPendingLeaveCount: 1,
              myPendingReimbursementCount: 1,
              myPendingTripCount: 0,
              myProjectCount: 3,
              myActiveProjectCount: 2,
              todayWorkHours: 4.5,
              weekWorkHours: 22.5,
              monthWorkHours: 96,
              monthWorkdayCount: 22,
              monthTargetHours: 176,
              annualLeaveRemaining: 6,
              annualLeaveUsed: 4,
              pendingTaskCount: 1,
              myTaskCount: 3,
              canViewBudget: false,
              canViewTeamStats: false,
              roleScope: 'EMPLOYEE'
            }
          })
        }
        if (url.startsWith('/api/dashboard/workbench')) {
          return Promise.resolve({
            data: {
              pendingApprovals: [],
              myRecentRequests: [
                {
                  id: 1,
                  category: 'LEAVE',
                  categoryLabel: '请假',
                  title: '年假',
                  summary: '2天',
                  statusLabel: '待经理审批',
                  statusTone: 'warning',
                  createTime: new Date().toISOString(),
                  route: '/leave-management'
                }
              ],
              leaveBalances: [{ leaveType: 'ANNUAL_LEAVE', label: '年假', remainingDays: 6 }],
              myPendingTasks: [{ id: 9, name: '联调首页接口', projectName: 'OA升级', priority: 'HIGH', dueDate: '2026-12-31' }]
            }
          })
        }
        if (url.startsWith('/api/dashboard/worktime-trends')) {
          return Promise.resolve({ data: { dailyTrends: [{ date: '12/31', hours: 4.5 }], totalHours: 4.5 } })
        }
        if (url.startsWith('/api/dashboard/project-stats')) {
          return Promise.resolve({ data: { projectWorkHours: [{ name: 'OA升级', value: 4.5 }], totalHours: 4.5 } })
        }
        return Promise.resolve({ data: { approvalTypeDistribution: [] } })
      }
    )

    expect(wrapper.text()).toContain('爱丽丝')
    expect(wrapper.text()).toContain('96')
    expect(wrapper.text()).toContain('剩余年假')
    expect(wrapper.text()).toContain('联调首页接口')
    expect(wrapper.text()).not.toContain('团队视图')
    expect(wrapper.text()).not.toContain('财务与预算概览')

    wrapper.unmount()
    expect(mockChartInstance.dispose).toHaveBeenCalled()
  })

  it('管理员视角支持切换团队视图并显示财务与预算概览', async () => {
    const wrapper = await mountDashboard(
      { id: 1, username: 'admin', realName: '系统管理员', roles: [{ name: 'ADMIN' }] },
      (url) => {
        if (url.startsWith('/api/dashboard/stats')) {
          return Promise.resolve({
            data: {
              pendingApprovalCount: 4,
              todayApprovalCount: 2,
              projectCount: 12,
              activeProjectCount: 5,
              totalBudget: 200000,
              totalExpenses: 120000,
              budgetUtilization: 60,
              unresolvedBudgetAlertCount: 1,
              monthReimbursementCount: 3,
              monthReimbursementAmount: 8500,
              todayWorkHours: 8,
              weekWorkHours: 40,
              monthWorkHours: 160,
              teamMonthWorkHours: 640,
              monthWorkdayCount: 22,
              monthTargetHours: 176,
              canViewBudget: true,
              canViewTeamStats: true,
              roleScope: 'ADMIN'
            }
          })
        }
        return Promise.resolve({ data: { dailyTrends: [], projectWorkHours: [], approvalTypeDistribution: [] } })
      }
    )

    expect(wrapper.text()).toContain('团队视图')
    expect(wrapper.text()).toContain('财务与预算概览')
    expect(wrapper.text()).toContain('1 条预警未处理')

    const teamBtn = wrapper.findAll('.scope-switch__btn').find((btn) => btn.text() === '团队视图')
    await teamBtn.trigger('click')
    await flushPromises()

    expect(mockGet).toHaveBeenCalledWith(expect.stringContaining('scope=team'))
    wrapper.unmount()
  })

  it('普通角色即使本地含 budget:view:all 权限也不显示团队视图切换', async () => {
    const store = useUserStore()
    store.user = { id: 12, username: 'bob', realName: '鲍勃', roles: [{ name: 'ROLE_USER' }] }
    store.permissions = ['budget:view:all']
    mockGet.mockImplementation((url) => {
      if (url.startsWith('/api/dashboard/stats')) {
        return Promise.resolve({
          data: {
            canViewBudget: true,
            canViewTeamStats: false,
            roleScope: 'EMPLOYEE',
            todayWorkHours: 4,
            weekWorkHours: 20,
            monthWorkHours: 80,
            monthWorkdayCount: 22,
            monthTargetHours: 176
          }
        })
      }
      return Promise.resolve({ data: { dailyTrends: [], projectWorkHours: [], approvalTypeDistribution: [] } })
    })

    const wrapper = mount(Dashboard, {
      attachTo: document.body,
      global: { plugins: [ElementPlus] }
    })
    await flushPromises()

    expect(wrapper.find('.scope-switch').exists()).toBe(false)
    expect(wrapper.text()).not.toContain('团队视图')
    wrapper.unmount()
  })

  it('接口全部失败时显示重试提示且不渲染假数据', async () => {
    const errorSpy = vi.spyOn(console, 'error').mockImplementation(() => {})
    const wrapper = await mountDashboard(
      { id: 10, username: 'alice', roles: [{ name: 'ROLE_USER' }] },
      () => Promise.reject(new Error('network error'))
    )

    expect(wrapper.text()).toContain('仪表盘数据加载失败')
    expect(wrapper.text()).not.toContain('电商平台开发')
    expect(wrapper.text()).not.toContain('156')

    errorSpy.mockRestore()
    wrapper.unmount()
  })
})
