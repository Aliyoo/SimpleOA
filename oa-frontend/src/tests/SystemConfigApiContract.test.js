import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const source = readFileSync(resolve(__dirname, '../views/SystemConfig.vue'), 'utf8')
const productionEnv = readFileSync(resolve(__dirname, '../../.env.production'), 'utf8')

describe('SystemConfig API contract', () => {
  it('uses the backend /api/system-config routes', () => {
    expect(source).toContain("api.get('/api/system-config')")
    expect(source).toContain("api.post('/api/system-config'")
    expect(source).toContain('api.put(`/api/system-config/${payload.id}`')
    expect(source).toContain('api.delete(`/api/system-config/${config.id}`')
    expect(source).not.toContain('/api/system/configs')
  })

  it('uses a production API base that does not duplicate the /api prefix', () => {
    expect(productionEnv).toMatch(/^VITE_API_BASE_URL=\/$/m)
  })


  it('refreshes category form values when configs reload', () => {
    expect(source).toContain('[selectedCategory, configs]')
  })

  it('uses PATCH for batch updates to match the backend', () => {
    expect(source).toContain("api.patch('/api/system-config/batch', updates)")
    expect(source).toContain('const updates = {}')
    expect(source).toContain('updates[config.configKey] = formValueAsString')
  })
})
