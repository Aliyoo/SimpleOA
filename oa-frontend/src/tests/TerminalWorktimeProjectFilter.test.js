import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const timeManagementSource = readFileSync(resolve(__dirname, '../views/TimeManagement.vue'), 'utf8')

describe('terminal project worktime entry', () => {
  it('filters both closed and completed projects from worktime entry', () => {
    expect(timeManagementSource).toContain("!['CLOSED', 'COMPLETED'].includes(project.status)")
    expect(timeManagementSource).toContain('v-for="project in worktimeEntryProjects"')
    expect(timeManagementSource).toContain('batchProjects.value = worktimeEntryProjects.value.map')
    expect(timeManagementSource).toContain('terminalProjectDailyHours.value[date]')
    expect(timeManagementSource).toContain('terminalHoursByProject[projectId][date] = Math.max')
    expect(timeManagementSource).toContain('Object.entries(terminalProjectDailyHours.value)')
    expect(timeManagementSource).toContain('const affectedDates = new Set(records.map((record) => record.date))')
    expect(timeManagementSource).toContain('if (!affectedDates.has(date)) return')
  })
})
