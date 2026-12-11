import { describe, expect, it } from 'vitest'
import { buildUserPayload } from '../utils/userPayload'

describe('用户管理请求参数', () => {
  it('编辑用户时将新密码传给后端 password 字段', () => {
    const payload = buildUserPayload(
      {
        id: 7,
        username: 'tester',
        password: '',
        newPassword: 'new-secret',
        enabled: '1'
      },
      true
    )

    expect(payload).toMatchObject({
      id: 7,
      username: 'tester',
      password: 'new-secret',
      enabled: 1
    })
    expect(payload).not.toHaveProperty('newPassword')
  })

  it('编辑用户留空新密码时不传 password 字段', () => {
    const payload = buildUserPayload(
      {
        id: 7,
        password: '',
        newPassword: '   ',
        enabled: 1
      },
      true
    )

    expect(payload).not.toHaveProperty('password')
    expect(payload).not.toHaveProperty('newPassword')
  })
})
