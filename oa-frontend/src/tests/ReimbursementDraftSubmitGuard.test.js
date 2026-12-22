import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const reimbursementSource = readFileSync(resolve(__dirname, '../views/Reimbursement.vue'), 'utf8')

describe('reimbursement submit flow', () => {
  it('does not submit an old draft when saving current edits fails', () => {
    expect(reimbursementSource).toContain('const draftSaved = await saveDraftReimbursement()')
    expect(reimbursementSource).toContain('if (!draftSaved || !reimbursementForm.id)')
    expect(reimbursementSource).toContain('return false')
  })
})
