import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const source = readFileSync(resolve(__dirname, '../utils/axios.js'), 'utf8')

describe('axios auth error handling contract', () => {
  it('treats only 401 as login expiration instead of redirecting permission failures', () => {
    expect(source).toContain('if (status === 401) {')
    expect(source).not.toContain('status === 401 || status === 403')
  })
})
