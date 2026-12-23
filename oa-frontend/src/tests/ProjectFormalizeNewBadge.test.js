import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const projectsSource = readFileSync(resolve(__dirname, '../views/Projects.vue'), 'utf8')
const projectFormSource = readFileSync(resolve(__dirname, '../views/ProjectForm.vue'), 'utf8')

describe('project formalization and new badge', () => {
  it('exposes formalization only for manageable temporary non-final projects', () => {
    expect(projectsSource).toContain('转为正式项目')
    expect(projectsSource).toContain('canFormalizeProject(row)')
    expect(projectsSource).toContain('canManageProject(project) && !isLifecycleFinal(project) && project.isFormal !== true')
    expect(projectsSource).toContain('/api/projects/${project.id}/formalize')
    expect(projectsSource).toContain('priority: project.priority ?? null')
    expect(projectsSource).toContain('type: project.type ?? null')
    expect(projectsSource).toContain("startDate: [{ required: true, message: '请选择开始日期', trigger: 'change' }]")
    expect(projectsSource).toContain("endDate: [{ required: true, message: '请选择结束日期', trigger: 'change' }]")
  })

  it('marks projects created in the current natural month with the new badge', () => {
    expect(projectsSource).toContain('【新】')
    expect(projectsSource).toContain('createdAt.getFullYear() === now.getFullYear()')
    expect(projectsSource).toContain('createdAt.getMonth() === now.getMonth()')
    expect(projectsSource).not.toContain('changeTime')
  })

  it('offers total budget backfill through project editing after formalization', () => {
    expect(projectsSource).toContain('总预算可后续补录')
    expect(projectsSource).toContain('if (canManageProject(formalizedProject))')
    expect(projectsSource).toContain('router.push(`/projects/edit/${project.id}`)')
    expect(projectFormSource).toContain('canEditTotalBudget')
    expect(projectFormSource).toContain('projectForm.value.totalBudget = data.totalBudget ?? null')
    expect(projectFormSource).toContain('initialTotalBudget.value = data.totalBudget ?? null')
    expect(projectFormSource).toContain('projectForm.value.totalBudget !== initialTotalBudget.value')
  })
})
