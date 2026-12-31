import { describe, expect, it } from 'vitest'
import fs from 'node:fs'
import path from 'node:path'

const readSource = (relativePath) =>
  fs.readFileSync(path.resolve(process.cwd(), relativePath), 'utf-8')

describe('P3-A BudgetDetail and P3-C ProjectReportDashboard', () => {
  const budgetDetailSource = readSource('src/views/BudgetDetail.vue')
  const routerSource = readSource('src/router/index.js')
  const reportDashboardSource = readSource('src/views/reports/ProjectReportDashboard.vue')

  it('BudgetDetail eliminates TODOs, hardcoded user id, raw axios, and invalid edit route', () => {
    expect(budgetDetailSource).not.toContain('TODO')
    expect(budgetDetailSource).not.toContain("import axios from 'axios'")
    expect(budgetDetailSource).not.toContain('const currentUserId = 1')
    expect(budgetDetailSource).not.toContain('/budget-form/')
    expect(budgetDetailSource).toContain("import api from '@/utils/axios'")
    expect(budgetDetailSource).toContain("name: 'BudgetEdit'")
    expect(budgetDetailSource).toContain('userStore.user?.id')
    expect(budgetDetailSource).toContain('itemDialogVisible')
    expect(budgetDetailSource).toContain('expenseDialogVisible')
    expect(budgetDetailSource).toContain('项目协同参考（只读）')
  })

  it('ProjectReportDashboard route is registered and supports Excel export', () => {
    expect(routerSource).toContain("path: 'project-report-dashboard'")
    expect(routerSource).toContain("name: 'ProjectReportDashboard'")
    expect(routerSource).toContain("ProjectReportDashboard: 'budget:view'")
    expect(reportDashboardSource).toContain('/api/reports/project/${selectedProjectId.value}/export')
    expect(reportDashboardSource).toContain("responseType: 'blob'")
    expect(reportDashboardSource).toContain('导出 Excel')
  })

  it('BudgetManagement navigates to standalone BudgetDetail route', () => {
    const budgetManagementSource = readSource('src/views/BudgetManagement.vue')
    expect(budgetManagementSource).not.toContain('查看预算详情功能待实现')
    expect(budgetManagementSource).toContain("name: 'BudgetDetail'")
    expect(routerSource).toContain("path: 'budget-expense-management/:id'")
    expect(routerSource).toContain("BudgetDetail: 'budget:view'")
  })
})
