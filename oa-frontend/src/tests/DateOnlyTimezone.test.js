import { describe, expect, it } from 'vitest'
import { formatDate } from '../utils/format.js'
import { getReimbursementImportCellValue } from '../utils/reimbursementImport.js'

describe('date-only values', () => {
  it('does not move an ISO calendar date to the previous day in a negative timezone', () => {
    expect(formatDate('2026-01-02')).toContain('2026/01/02')
  })

  it('uses an Excel date cell display value instead of its timezone-sensitive Date value', () => {
    const sheet = {
      A1: { v: new Date('2026-01-02T00:00:00.000Z'), w: '2026-01-02' }
    }

    expect(getReimbursementImportCellValue(sheet, 0, 0, 'expenseDate')).toBe('2026-01-02')
  })

  it('supports multi-letter Excel column addressing without loading xlsx', () => {
    const sheet = {
      AA2: { v: '100', w: '100' }
    }

    expect(getReimbursementImportCellValue(sheet, 1, 26, 'amount')).toBe('100')
  })
})
