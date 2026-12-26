import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const source = readFileSync(resolve(__dirname, '../views/Projects.vue'), 'utf8')
const formSource = readFileSync(resolve(__dirname, '../views/ProjectForm.vue'), 'utf8')

describe('project lifecycle actions', () => {
  it('exposes explicit close and complete actions', () => {
    expect(source).toContain('中途关闭')
    expect(source).toContain('正常结项')
    expect(source).toContain("'CLOSED'")
    expect(source).toContain("'COMPLETED'")
    expect(source).toContain('/api/projects/${project.id}/status')
  })

  it('disables member editing for both terminal statuses in the project form', () => {
    expect(formSource).toContain("['CLOSED', 'COMPLETED'].includes(projectForm.value.status)")
  })

  it('hides lifecycle actions for final statuses and requires project management', () => {
    expect(source).toContain("['COMPLETED', 'CLOSED', 'CANCELLED'].includes(project.status)")
    expect(source).toContain('canManageProject(project) && !isLifecycleFinal(project)')
    expect(source).toContain('canManageProject as canUserManageProject')
    expect(source).toContain('canUserManageProject(userStore.user, project)')
  })
})
