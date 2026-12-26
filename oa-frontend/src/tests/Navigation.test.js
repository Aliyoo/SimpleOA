import { describe, expect, it } from 'vitest'
import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { findFirstVisibleLeafMenuPath } from '@/utils/navigation'

const routerSource = readFileSync(resolve(__dirname, '../router/index.js'), 'utf-8')

describe('navigation menu fallback', () => {
  it('finds the first visible leaf menu path inside nested groups', () => {
    const menus = [
      {
        path: '/pm',
        children: [
          { path: '/projects', isHidden: false },
          { path: '/tasks', isHidden: false }
        ]
      }
    ]

    expect(findFirstVisibleLeafMenuPath(menus)).toBe('/projects')
  })

  it('skips hidden menus and paths rejected by the caller', () => {
    const menus = [
      { path: '/hidden', isHidden: true },
      {
        path: '/pm',
        children: [
          { path: '/projects', isHidden: false },
          { path: '/tasks', isHidden: false }
        ]
      }
    ]

    expect(findFirstVisibleLeafMenuPath(menus, (path) => path !== '/projects')).toBe('/tasks')
  })

  it('returns null when no visible leaf path is available', () => {
    expect(findFirstVisibleLeafMenuPath([{ path: '/pm', children: [{ path: '', isHidden: false }] }])).toBeNull()
    expect(findFirstVisibleLeafMenuPath(null)).toBeNull()
  })

  it('router fallback keeps dashboard/profile then uses the first navigable menu path', () => {
    expect(routerSource).toContain("next({ name: 'Dashboard' })")
    expect(routerSource).toContain("next({ name: 'Profile' })")
    expect(routerSource).toContain('findFirstVisibleLeafMenuPath(userStore.menus')
    expect(routerSource).toContain('router.resolve(path)')
  })
})
