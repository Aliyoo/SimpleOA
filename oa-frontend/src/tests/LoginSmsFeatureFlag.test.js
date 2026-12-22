import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'

const source = readFileSync(resolve(__dirname, '../views/Login.vue'), 'utf8')

describe('SMS login feature flag', () => {
  it('hides the login-type switch unless SMS login is explicitly enabled', () => {
    expect(source).toContain('v-if="smsLoginEnabled"')
    expect(source).toContain("import.meta.env.VITE_ENABLE_SMS_LOGIN === 'true'")
  })

  it('prevents SMS submission when the feature flag is disabled', () => {
    expect(source).toContain("loginType.value === 'sms' && !smsLoginEnabled")
  })
})
