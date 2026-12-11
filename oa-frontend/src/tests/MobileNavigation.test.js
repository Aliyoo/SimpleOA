import { describe, expect, it } from 'vitest'
import { getMobileNavigationKind } from '../utils/mobileNavigation'

describe('getMobileNavigationKind', () => {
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
