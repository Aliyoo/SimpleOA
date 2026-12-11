import { describe, expect, it } from 'vitest'
import { useMobileDisclosure } from '../composables/useMobileDisclosure'

describe('useMobileDisclosure', () => {
  it('默认只展开第一项', () => {
    const disclosure = useMobileDisclosure()
    expect(disclosure.isExpanded('first', 0)).toBe(true)
    expect(disclosure.isExpanded('second', 1)).toBe(false)
  })

  it('支持独立展开和收起项目', () => {
    const disclosure = useMobileDisclosure()
    disclosure.toggle('first', 0)
    disclosure.toggle('second', 1)
    expect(disclosure.isExpanded('first', 0)).toBe(false)
    expect(disclosure.isExpanded('second', 1)).toBe(true)
  })
})
