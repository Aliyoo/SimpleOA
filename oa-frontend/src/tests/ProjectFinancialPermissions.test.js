import { describe, expect, it } from 'vitest'
import { canManageProjectFinancials, canViewProjectFinancials, userHasRole } from '../utils/projectFinancials'

const user = (id, roleNames = [], username = 'user') => ({
  id,
  username,
  roles: roleNames.map((name) => ({ name }))
})

const projectManagedBy = (managerId) => ({
  id: 7,
  manager: { id: managerId },
  createdBy: 99,
  members: [{ id: 88 }]
})

describe('project financial permission helpers', () => {
  it('normalizes role names with and without the ROLE_ prefix', () => {
    expect(userHasRole(user(1, ['ROLE_FINANCE']), 'FINANCE')).toBe(true)
    expect(userHasRole(user(1, ['FINANCE']), 'ROLE_FINANCE')).toBe(true)
    expect(userHasRole(user(1, ['ROLE_USER']), 'FINANCE')).toBe(false)
  })

  it('allows admins and finance users to view and manage financials', () => {
    const project = projectManagedBy(42)
    const admin = user(1, ['ROLE_ADMIN'], 'admin')
    const finance = user(2, ['ROLE_FINANCE'])

    expect(canViewProjectFinancials(admin, project)).toBe(true)
    expect(canManageProjectFinancials(admin)).toBe(true)
    expect(canViewProjectFinancials(finance, project)).toBe(true)
    expect(canManageProjectFinancials(finance)).toBe(true)
  })

  it('allows only the responsible project manager to view as read-only', () => {
    const project = projectManagedBy(42)
    const manager = user(42, ['ROLE_USER'])
    const otherManager = user(43, ['ROLE_MANAGER'])

    expect(canViewProjectFinancials(manager, project)).toBe(true)
    expect(canManageProjectFinancials(manager)).toBe(false)
    expect(canViewProjectFinancials(otherManager, project)).toBe(false)
  })

  it('does not grant financial access to project creators or members by itself', () => {
    const project = projectManagedBy(42)
    const creator = user(99, ['ROLE_USER'])
    const member = user(88, ['ROLE_USER'])

    expect(canViewProjectFinancials(creator, project)).toBe(false)
    expect(canViewProjectFinancials(member, project)).toBe(false)
    expect(canManageProjectFinancials(creator)).toBe(false)
    expect(canManageProjectFinancials(member)).toBe(false)
  })
})
