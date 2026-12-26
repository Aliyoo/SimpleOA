import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const componentSource = readFileSync(resolve(__dirname, '../components/ProjectContractManager.vue'), 'utf8')
const detailSource = readFileSync(resolve(__dirname, '../views/ProjectDetail.vue'), 'utf8')

describe('P2-B project contract management UI', () => {
  it('uses the project contract backend endpoints without delete operations', () => {
    expect(componentSource).toContain('api.get(`/api/projects/${props.project.id}/contracts`)')
    expect(componentSource).toContain('api.post(`/api/projects/${props.project.id}/contracts`, payload)')
    expect(componentSource).toContain('api.get(`/api/contracts/${contract.id}`)')
    expect(componentSource).toContain('api.put(`/api/contracts/${editingContractId.value}`, payload)')
    expect(componentSource).not.toContain('api.delete')
    expect(componentSource).not.toContain('删除合同')
  })

  it('preserves payment term ids and only replaces terms after the user edits them', () => {
    expect(componentSource).toContain('paymentTerms: (contract.paymentTerms || []).map(copyTermToForm)')
    expect(componentSource).toContain('payload.paymentTerms = contractForm.value.paymentTerms.map((term, index) => ({')
    expect(componentSource).toContain(
      'serializePaymentTerms(contractForm.value.paymentTerms) !== initialPaymentTermsSnapshot.value'
    )
    expect(componentSource).toContain("(term.termName || '').trim()")
    expect(componentSource).toContain('trimToNull(term.condition)')
    expect(componentSource).toContain('id: term.id ?? undefined')
    expect(componentSource).toContain('termOrder: index + 1')
    expect(componentSource).toContain('movePaymentTerm')
    expect(componentSource).toContain('removePaymentTerm')
  })

  it('keeps contract and payment dates date-only without UTC conversion', () => {
    expect(componentSource).toContain('value-format="YYYY-MM-DD"')
    expect(componentSource).toContain("formatDateOnly(value, '-')")
    expect(componentSource).not.toContain('toISOString')
  })

  it('mirrors backend financial permissions and keeps managers read-only', () => {
    expect(componentSource).toContain('canManageProjectFinancials(userStore.user)')
    expect(componentSource).toContain('合同财务资料只读；仅财务或管理员可维护')
    expect(detailSource).toContain('canViewProjectFinancials(userStore.user, project.value)')
    expect(detailSource).toContain('requiresFinancialView: true')
  })

  it('validates signature and acceptance date rules before submission', () => {
    expect(componentSource).toContain('已签订合同必须填写签订日期')
    expect(componentSource).toContain('未签订合同不能填写签订日期')
    expect(componentSource).toContain('计划终验日期不能早于计划初验日期')
    expect(componentSource).toContain('终验日期不能早于初验日期')
    expect(componentSource).toContain('付款金额必须大于0')
    expect(componentSource).toContain('validatePaymentTerms')
    expect(componentSource).not.toContain(':min="0.01"')
  })

  it('shows payment term validation errors even when table inline errors are clipped', () => {
    const formValidationIndex = componentSource.indexOf('const valid = await contractFormRef.value.validate()')
    const manualValidationIndex = componentSource.indexOf('const paymentTermError = validatePaymentTerms()')
    const invalidReturnIndex = componentSource.indexOf('if (!valid) return', formValidationIndex)
    expect(formValidationIndex).toBeGreaterThan(-1)
    expect(manualValidationIndex).toBeGreaterThan(formValidationIndex)
    expect(manualValidationIndex).toBeLessThan(invalidReturnIndex)
    expect(componentSource).toContain('ElMessage.error(paymentTermError)')
  })

  it('keeps payment term table inputs free from the dialog label indentation', () => {
    expect(componentSource).toContain('.contract-form__cell-form-item :deep(.el-form-item__content)')
    expect(componentSource).toContain('margin-left: 0 !important')
  })
})
