import { describe, expect, it } from 'vitest'
import fs from 'node:fs'
import path from 'node:path'

const readSource = (relativePath) =>
  fs.readFileSync(path.resolve(process.cwd(), relativePath), 'utf-8')

describe('P3-B budget approval workflow UI', () => {
  const budgetDetailSource = readSource('src/views/BudgetDetail.vue')
  const approvalsSource = readSource('src/views/Approvals.vue')

  it('BudgetDetail supports submitting initial/change approval and displays revision history', () => {
    expect(budgetDetailSource).toContain('提交预算审核')
    expect(budgetDetailSource).toContain('发起变更审核')
    expect(budgetDetailSource).toContain('/api/budgets/${budgetId.value}/submit-approval')
    expect(budgetDetailSource).toContain('/api/budgets/${budgetId.value}/revisions')
    expect(budgetDetailSource).toContain('版本变更留痕')
  })

  it('Approvals view includes BUDGET tab supporting BUDGET_APPROVAL and BUDGET_CHANGE', () => {
    expect(approvalsSource).toContain('label="预算审批"')
    expect(approvalsSource).toContain('name="BUDGET"')
    expect(approvalsSource).toContain('BUDGET_APPROVAL')
    expect(approvalsSource).toContain('BUDGET_CHANGE')
  })
})
