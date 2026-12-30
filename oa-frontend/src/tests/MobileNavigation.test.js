import { describe, expect, it } from 'vitest'
import {
  getMobileNavConfig,
  getMobileNavigationKind,
  getMobileParentPath,
  isMobileSubRoute
} from '../utils/mobileNavigation'

describe('getMobileNavigationKind', () => {
  it('管理员与财务使用专属移动导航分组', () => {
    expect(getMobileNavigationKind([{ name: 'ROLE_ADMIN' }])).toBe('admin')
    expect(getMobileNavigationKind([{ name: '管理员' }])).toBe('admin')
    expect(getMobileNavigationKind([{ name: 'ROLE_FINANCE' }])).toBe('finance')
    expect(getMobileNavigationKind([{ name: '财务' }])).toBe('finance')
  })

  it('项目经理使用项目工时、报销与审批快捷入口', () => {
    expect(getMobileNavigationKind([{ name: 'ROLE_MANAGER' }])).toBe('manager')
    expect(getMobileNavigationKind([{ name: '项目经理' }])).toBe('manager')
  })

  it('领导只使用首页、审批和我的快捷入口', () => {
    expect(getMobileNavigationKind([{ name: 'ROLE_SOFTWARE_LEADER' }])).toBe('leader')
    expect(getMobileNavigationKind([{ name: '领导' }])).toBe('leader')
  })

  it('未匹配角色回退到普通用户快捷入口', () => {
    expect(getMobileNavigationKind([{ name: 'ROLE_EMPLOYEE' }])).toBe('employee')
    expect(getMobileNavigationKind()).toBe('employee')
  })
})

describe('getMobileNavConfig', () => {
  it('按角色返回包含核心业务路径的底部导航', () => {
    expect(getMobileNavConfig([], true).map((i) => i.path)).toEqual([
      '/dashboard',
      '/approvals',
      '/projects',
      '/budget-management',
      '/profile'
    ])
    expect(getMobileNavConfig([{ name: 'ROLE_FINANCE' }]).map((i) => i.path)).toEqual([
      '/dashboard',
      '/approvals',
      '/payment-management',
      '/reimbursement',
      '/profile'
    ])
    expect(getMobileNavConfig([{ name: 'ROLE_MANAGER' }]).map((i) => i.path)).toEqual([
      '/dashboard',
      '/approvals',
      '/project-manager-time',
      '/projects',
      '/profile'
    ])
    expect(getMobileNavConfig([{ name: 'ROLE_LEADER' }]).map((i) => i.path)).toEqual([
      '/dashboard',
      '/approvals',
      '/projects',
      '/profile'
    ])
    expect(getMobileNavConfig([{ name: 'ROLE_EMPLOYEE' }]).map((i) => i.path)).toEqual([
      '/dashboard',
      '/time-management',
      '/reimbursement',
      '/leave-management',
      '/profile'
    ])
  })
})

describe('isMobileSubRoute & getMobileParentPath', () => {
  it('准确识别子路由与回退父路径', () => {
    expect(isMobileSubRoute({ path: '/dashboard', matched: [{}, {}] })).toBe(false)
    expect(isMobileSubRoute({ path: '/projects', matched: [{}, {}] })).toBe(false)
    expect(isMobileSubRoute({ path: '/projects/12', matched: [{}, {}, {}] })).toBe(true)
    expect(isMobileSubRoute({ path: '/reimbursement/new', matched: [{}, {}, {}] })).toBe(true)
    expect(isMobileSubRoute({ path: '/reimbursement/edit/5', matched: [{}, {}, {}] })).toBe(true)
    expect(isMobileSubRoute({ path: '/reimbursement/finance-review', matched: [{}, {}] })).toBe(true)
    expect(isMobileSubRoute({ path: '/project-report-dashboard', matched: [{}, {}] })).toBe(true)

    expect(getMobileParentPath({ path: '/projects/12' })).toBe('/projects')
    expect(getMobileParentPath({ path: '/reimbursement/new' })).toBe('/reimbursement')
    expect(getMobileParentPath({ path: '/project-report-dashboard' })).toBe('/budget-management')
    expect(getMobileParentPath({ path: '/budget-expense-management/9' })).toBe('/budget-expense-management')
    expect(getMobileParentPath({ path: '/unknown' })).toBe('/dashboard')
  })
})
