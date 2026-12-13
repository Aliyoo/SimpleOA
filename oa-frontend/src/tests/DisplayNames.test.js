import { describe, expect, it } from 'vitest'
import {
  formatRoleLabel,
  getActionDisplayName,
  getPermissionDisplayName,
  getResourceDisplayName,
  getRoleDisplayName,
  toRoleOption
} from '../utils/displayNames'

describe('角色与权限展示名解析', () => {
  it('仅翻译已确认的角色标识，并在标签中保留原码', () => {
    const confirmedRoles = {
      ROLE_ADMIN: '系统管理员',
      ROLE_USER: '普通用户',
      ROLE_MANAGER: '部门经理',
      ROLE_FINANCE: '财务管理员',
      ROLE_SOFTWARE_STAFF: '软件侧人员',
      ROLE_HARDWARE_STAFF: '硬件侧人员',
      ROLE_SOFTWARE_LEADER: '软件侧领导',
      ROLE_HARDWARE_LEADER: '硬件侧领导'
    }

    for (const [code, label] of Object.entries(confirmedRoles)) {
      expect(getRoleDisplayName(code)).toBe(label)
      expect(formatRoleLabel(code)).toBe(`${label}（${code}）`)
    }
  })

  it('未确认的角色别名保留原码并标注待确认，自定义角色优先用描述', () => {
    for (const code of ['HR_MANAGER', 'ROLE_HR_MANAGER', 'HR', 'ROLE_HR', 'EMPLOYEE', 'ROLE_PROJECT_MANAGER']) {
      expect(getRoleDisplayName({ name: code, description: '不得用于别名推断' })).toBe(code)
      expect(formatRoleLabel(code)).toBe(`${code}（映射待确认）`)
    }

    expect(getRoleDisplayName({ name: 'CUSTOM_SUPPORT', description: '内部支持' })).toBe('内部支持')
    expect(formatRoleLabel({ name: 'CUSTOM_SUPPORT', description: '内部支持' })).toBe('内部支持（CUSTOM_SUPPORT）')
    expect(getRoleDisplayName('ROLE_NOT_LISTED')).toBe('ROLE_NOT_LISTED')
  })

  it('筛选选项展示中文但仍提交原 role.name', () => {
    const role = { id: 42, name: 'ROLE_MANAGER' }
    expect(toRoleOption(role)).toEqual({ label: '部门经理（ROLE_MANAGER）', value: 'ROLE_MANAGER' })
    expect(role.name).toBe('ROLE_MANAGER')
  })

  it('优先采用已有权限描述，缺少描述时映射已确认的资源和动作', () => {
    expect(getPermissionDisplayName({
      name: 'user:view',
      description: '查看用户目录',
      resource: 'USER',
      action: 'READ'
    })).toBe('查看用户目录')
    expect(getPermissionDisplayName({ name: 'project:view', resource: 'PROJECT', action: 'READ' }))
      .toBe('项目管理 · 读取')
    expect(getPermissionDisplayName({ name: 'time:approve', permissionCode: 'time:approve' }, 'WORKTIME'))
      .toBe('工时管理 · 审批')
  })

  it('未知资源、动作和权限码原样回退，不产生伪造标签', () => {
    expect(getResourceDisplayName('CUSTOM_RESOURCE')).toBe('CUSTOM_RESOURCE')
    expect(getActionDisplayName('CUSTOM_ACTION')).toBe('CUSTOM_ACTION')
    expect(getPermissionDisplayName({
      name: 'custom:perform',
      resource: 'CUSTOM_RESOURCE',
      action: 'CUSTOM_ACTION'
    })).toBe('custom:perform')
  })
})
