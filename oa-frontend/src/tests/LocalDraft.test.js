import { beforeEach, describe, expect, it } from 'vitest'
import { useLocalDraft } from '../composables/useLocalDraft'

describe('useLocalDraft', () => {
  beforeEach(() => {
    window.localStorage.clear()
  })

  it('支持保存、读取、刷新状态与清空本地草稿', () => {
    const draft = useLocalDraft('test-draft-key')
    expect(draft.hasDraft.value).toBe(false)
    expect(draft.loadDraft()).toBeNull()

    const payload = { title: '差旅报销', items: [{ amount: 120 }] }
    expect(draft.saveDraft(payload)).toBe(true)
    expect(draft.hasDraft.value).toBe(true)
    expect(draft.draftSavedAt.value).toBeTypeOf('number')

    const fresh = useLocalDraft('test-draft-key')
    expect(fresh.hasDraft.value).toBe(true)
    expect(fresh.loadDraft()).toEqual(payload)

    fresh.clearDraft()
    expect(fresh.hasDraft.value).toBe(false)
    expect(fresh.loadDraft()).toBeNull()
  })

  it('遇到损坏 JSON 或非法结构时自动清理并返回 null', () => {
    window.localStorage.setItem('corrupt-key', '{not valid json')
    const draft = useLocalDraft('corrupt-key')
    expect(draft.hasDraft.value).toBe(false)
    expect(draft.loadDraft()).toBeNull()
    expect(window.localStorage.getItem('corrupt-key')).toBeNull()

    window.localStorage.setItem('bad-shape-key', JSON.stringify({ foo: 'bar' }))
    const badShape = useLocalDraft('bad-shape-key')
    expect(badShape.hasDraft.value).toBe(false)
    expect(window.localStorage.getItem('bad-shape-key')).toBeNull()
  })
})
