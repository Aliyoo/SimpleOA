import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const source = readFileSync(resolve(__dirname, '../views/Tasks.vue'), 'utf8')

describe('Tasks read-only P0 stop-loss', () => {
  it('does not expose pseudo-functional task write entries', () => {
    expect(source).not.toContain('/tasks/new')
    expect(source).not.toContain('/tasks/edit/')
    expect(source).not.toContain('api.delete')
    expect(source).not.toContain('新建任务')
  })

  it('explains that the task page is read-only', () => {
    expect(source).toContain('任务创建、编辑和删除暂未开放')
  })
})
