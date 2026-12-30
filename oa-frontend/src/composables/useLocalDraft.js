import { ref } from 'vue'

/**
 * Lightweight localStorage draft helper with safe JSON & privacy-mode guards.
 */
export function useLocalDraft(storageKey) {
  const resolveKey = () => (typeof storageKey === 'function' ? storageKey() : storageKey)
  const hasDraft = ref(false)
  const draftSavedAt = ref(null)

  const readRaw = () => {
    const key = resolveKey()
    if (!key || typeof window === 'undefined' || !window.localStorage) {
      return null
    }
    try {
      const raw = window.localStorage.getItem(key)
      if (!raw) return null
      const parsed = JSON.parse(raw)
      if (!parsed || typeof parsed !== 'object' || !('payload' in parsed)) {
        window.localStorage.removeItem(key)
        return null
      }
      return parsed
    } catch {
      try {
        window.localStorage.removeItem(key)
      } catch {
        // Ignore storage errors in restricted contexts
      }
      return null
    }
  }

  const refreshDraftStatus = () => {
    const record = readRaw()
    hasDraft.value = Boolean(record)
    draftSavedAt.value = record?.savedAt ?? null
    return hasDraft.value
  }

  const saveDraft = (data) => {
    const key = resolveKey()
    if (!key || typeof window === 'undefined' || !window.localStorage) {
      return false
    }
    try {
      const savedAt = Date.now()
      window.localStorage.setItem(key, JSON.stringify({ savedAt, payload: data }))
      hasDraft.value = true
      draftSavedAt.value = savedAt
      return true
    } catch {
      return false
    }
  }

  const loadDraft = () => {
    const record = readRaw()
    if (!record) {
      hasDraft.value = false
      draftSavedAt.value = null
      return null
    }
    hasDraft.value = true
    draftSavedAt.value = record.savedAt ?? null
    return record.payload
  }

  const clearDraft = () => {
    const key = resolveKey()
    hasDraft.value = false
    draftSavedAt.value = null
    if (!key || typeof window === 'undefined' || !window.localStorage) {
      return
    }
    try {
      window.localStorage.removeItem(key)
    } catch {
      // Ignore storage errors in restricted contexts
    }
  }

  refreshDraftStatus()

  return {
    hasDraft,
    draftSavedAt,
    saveDraft,
    loadDraft,
    clearDraft,
    refreshDraftStatus
  }
}
