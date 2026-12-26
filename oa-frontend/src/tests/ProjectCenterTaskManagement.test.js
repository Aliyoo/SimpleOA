import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const taskManagerSource = readFileSync(resolve(__dirname, '../components/TaskManager.vue'), 'utf8')
const personnelSelectorSource = readFileSync(resolve(__dirname, '../components/PersonnelSelector.vue'), 'utf8')
const tasksSource = readFileSync(resolve(__dirname, '../views/Tasks.vue'), 'utf8')
const detailSource = readFileSync(resolve(__dirname, '../views/ProjectDetail.vue'), 'utf8')
const projectsSource = readFileSync(resolve(__dirname, '../views/Projects.vue'), 'utf8')
const routerSource = readFileSync(resolve(__dirname, '../router/index.js'), 'utf8')

describe('P1-D project center and task management restoration', () => {
  it('restores task create, edit and delete through dialog-based API flows', () => {
    expect(taskManagerSource).toContain('新建任务')
    expect(taskManagerSource).toContain('编辑任务')
    expect(taskManagerSource).toContain("api.post('/api/tasks', payload)")
    expect(taskManagerSource).toContain("api.post('/api/tasks/update', payload)")
    expect(taskManagerSource).toContain("api.post('/api/tasks/delete', { id: task.id })")
    expect(tasksSource).toContain('<TaskManager />')
  })

  it('keeps task write entries tied to project management permission', () => {
    expect(taskManagerSource).toContain(
      'project.manager?.id === currentUserId.value || project.createdBy === currentUserId.value'
    )
    expect(taskManagerSource).toContain('projects.value.filter((project) => canManageProject(project))')
    expect(taskManagerSource).toContain('canManageTask(row)')
  })

  it('uses active personnel selection and validates task dates', () => {
    expect(taskManagerSource).toContain('<PersonnelSelector')
    expect(taskManagerSource).toContain(":include-statuses=\"['ACTIVE', 'PROBATION']\"")
    expect(taskManagerSource).toContain('截止日期不能早于开始日期')
    expect(taskManagerSource).toContain("Array.from(value || '').length > 255")
  })

  it('filters personnel by inline dropdown input without losing employee number search', () => {
    expect(taskManagerSource).toContain(':show-search="false"')
    expect(personnelSelectorSource).toContain('@input="handleSelectInput"')
    expect(personnelSelectorSource).toContain('@keydown.esc.capture="handleSearchEscape"')
    expect(personnelSelectorSource).toContain('searchKeyword.value = event.target.value')
    expect(personnelSelectorSource).toContain('event.target?.blur?.()')
    expect(personnelSelectorSource).toContain('employeeNumber.includes(keyword)')
  })

  it('does not shift date-only values through UTC formatting', () => {
    expect(taskManagerSource).not.toContain('toISOString')
    expect(detailSource).not.toContain('toISOString')
    expect(taskManagerSource).toContain('value.match(/^(\\d{4}-\\d{2}-\\d{2})/)')
    expect(detailSource).toContain('value.match(/^(\\d{4}-\\d{2}-\\d{2})/)')
  })

  it('implements the project center with real modules and embedded contract management', () => {
    expect(detailSource).toContain('<TaskManager :project="project" />')
    expect(detailSource).toContain('<ProjectContractManager :project="project" />')
    expect(detailSource).toContain('项目成员')
    expect(detailSource).toContain('预算管理')
    expect(detailSource).toContain('工时管理')
    expect(detailSource).toContain('报销管理')
    expect(detailSource).toContain('回款管理')
    expect(detailSource).toContain('合同维护')
    expect(detailSource).not.toContain('待 P2 实现')
    expect(detailSource).not.toContain("router.push({ name: 'Contract")
  })

  it('links project list rows to the permission-aware project center', () => {
    expect(projectsSource).toContain('handleViewDetail')
    expect(projectsSource).toContain('router.push(`/projects/${project.id}`)')
    expect(routerSource).toContain("ProjectCreate: 'project:view'")
    expect(routerSource).toContain("ProjectEdit: 'project:view'")
    expect(routerSource).toContain("ProjectDetail: 'project:view'")
    expect(routerSource).toContain("path: 'tasks/new'")
    expect(routerSource).toContain("redirect: '/tasks'")
  })
})
