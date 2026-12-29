import { describe, expect, it } from 'vitest'
import fs from 'node:fs'
import path from 'node:path'

const readSource = (relativePath) =>
  fs.readFileSync(path.resolve(process.cwd(), relativePath), 'utf-8')

describe('P2-C/P2-D contract-linked payment collections', () => {
  const paymentViewSource = readSource('src/views/PaymentManagement.vue')
  const contractManagerSource = readSource('src/components/ProjectContractManager.vue')

  it('PaymentManagement switches from legacy /api/payment to /api/collections', () => {
    expect(paymentViewSource).toContain("api.get('/api/collections'")
    expect(paymentViewSource).toContain("api.post('/api/collections'")
    expect(paymentViewSource).toContain('api.put(`/api/collections/${editingCollectionId.value}`')
    expect(paymentViewSource).toContain('api.post(`/api/collections/${voidTargetId.value}/void`')
    expect(paymentViewSource).toContain("api.get('/api/collections/stats/monthly'")
    expect(paymentViewSource).toContain("api.get('/api/collections/reminders'")
    expect(paymentViewSource).not.toContain('/api/payment/record')
    expect(paymentViewSource).not.toContain('/api/payment/statistics')
    expect(paymentViewSource).not.toContain('/api/payment/reminder-list')
  })

  it('PaymentManagement has no physical delete action and gates writes to finance/admin', () => {
    expect(paymentViewSource).not.toContain('api.delete')
    expect(paymentViewSource).toContain('canManageProjectFinancials(userStore.user)')
    expect(paymentViewSource).toContain('v-if="canWriteCollections"')
    expect(paymentViewSource).toContain('新回款必须关联合同')
    expect(paymentViewSource).toContain('作废原因不能为空')
  })

  it('ProjectContractManager displays collected, pending, and over-collected amounts', () => {
    expect(contractManagerSource).toContain('label="累计回款"')
    expect(contractManagerSource).toContain('label="待回款"')
    expect(contractManagerSource).toContain('row.collectedAmount')
    expect(contractManagerSource).toContain('row.pendingAmount')
    expect(contractManagerSource).toContain('row.overCollected')
    expect(contractManagerSource).toContain('超额')
  })

  it('PaymentManagement includes contract collection report tab and Excel export', () => {
    expect(paymentViewSource).toContain('label="回款统计报表"')
    expect(paymentViewSource).toContain("api.get('/api/collections/reports/summary'")
    expect(paymentViewSource).toContain("api.get('/api/collections/reports/export'")
    expect(paymentViewSource).toContain("responseType: 'blob'")
    expect(paymentViewSource).toContain('label="项目经理"')
    expect(paymentViewSource).toContain('label="合同甲方"')
    expect(paymentViewSource).toContain('label="总共回款额"')
    expect(paymentViewSource).toContain('label="待回款额"')
    expect(paymentViewSource).toContain('label="本时段内回款额"')
  })
})
