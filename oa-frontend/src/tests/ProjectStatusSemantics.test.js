import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const projectsSource = readFileSync(resolve(__dirname, '../views/Projects.vue'), 'utf8')
const projectFormSource = readFileSync(resolve(__dirname, '../views/ProjectForm.vue'), 'utf8')

describe('project status semantics', () => {
  it('uses distinct labels for normal completion and mid-way closure', () => {
    for (const source of [projectsSource, projectFormSource]) {
      expect(source).toContain('正常结项')
      expect(source).toContain('中途关闭')
      expect(source).not.toContain("COMPLETED: '已完成'")
      expect(source).not.toContain("CLOSED: '已结项'")
    }
  })

  it('allows filtering by both terminal statuses in the project list', () => {
    expect(projectsSource).toContain('label="正常结项" value="COMPLETED"')
    expect(projectsSource).toContain('label="中途关闭" value="CLOSED"')
  })
})
