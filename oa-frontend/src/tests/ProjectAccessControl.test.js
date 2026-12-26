import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { canCreateProject, canManageProject } from '@/utils/projectAccess'

const projectsSource = readFileSync(resolve(__dirname, '../views/Projects.vue'), 'utf8')
const projectFormSource = readFileSync(resolve(__dirname, '../views/ProjectForm.vue'), 'utf8')

const user = (id, roles = []) => ({ id, roles: roles.map((name) => ({ name })) })
const project = { manager: { id: 2 }, createdBy: 3 }

describe('project write access control', () => {
  it('mirrors backend project creation roles', () => {
    expect(canCreateProject(user(1, ['ROLE_ADMIN']))).toBe(true)
    expect(canCreateProject(user(1, ['ROLE_MANAGER']))).toBe(true)
    expect(canCreateProject(user(1, ['ROLE_PROJECT_MANAGER']))).toBe(true)
    expect(canCreateProject(user(1, ['ROLE_FINANCE']))).toBe(false)
    expect(canCreateProject(user(1, ['ROLE_USER']))).toBe(false)
  })

  it('mirrors backend object-level project management rules', () => {
    expect(canManageProject(user(1, ['ROLE_ADMIN']), project)).toBe(true)
    expect(canManageProject(user(2, ['ROLE_USER']), project)).toBe(true)
    expect(canManageProject(user(3, ['ROLE_USER']), project)).toBe(true)
    expect(canManageProject(user(4, ['ROLE_FINANCE']), project)).toBe(false)
    expect(canManageProject(user(4, ['ROLE_USER']), project)).toBe(false)
  })

  it('hides project write actions that the backend would reject', () => {
    expect(projectsSource).toContain("$route.path === '/projects' && canCreateProject")
    expect(projectsSource).toContain('v-if="canManageProject(row)" size="small" @click="handleEdit(row)"')
    expect(projectsSource).toContain('v-if="canManageProject(project)" size="small" @click="handleEdit(project)"')
  })

  it('blocks direct create/edit form access before the user can fill it', () => {
    expect(projectFormSource).toContain('!route.params.id && !canUserCreateProject(userStore.user)')
    expect(projectFormSource).toContain('canUserManageProject(userStore.user, data)')
    expect(projectFormSource).toContain('v-else-if="!accessChecked"')
    expect(projectFormSource).toContain('您没有权限编辑该项目')
  })
})
