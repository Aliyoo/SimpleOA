import { readonly, ref } from 'vue'

const MOBILE_QUERY = '(max-width: 768px)'
const COMPACT_QUERY = '(max-width: 430px)'
const TOUCH_QUERY = '(pointer: coarse)'

const isMobileRef = ref(false)
const isCompactRef = ref(false)
const isTouchRef = ref(false)

let boundQueries = null

const queryMatches = (query) => {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    return false
  }
  const mql = window.matchMedia(query)
  return Boolean(mql?.matches)
}

const syncFromMedia = () => {
  isMobileRef.value = queryMatches(MOBILE_QUERY)
  isCompactRef.value = queryMatches(COMPACT_QUERY)
  isTouchRef.value = queryMatches(TOUCH_QUERY)
}

const ensureListeners = () => {
  if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
    isMobileRef.value = false
    isCompactRef.value = false
    isTouchRef.value = false
    return
  }

  // Test environments may replace window.matchMedia between tests; always re-sync values.
  const currentMatchMedia = window.matchMedia
  if (boundQueries && boundQueries.matchMedia === currentMatchMedia) {
    syncFromMedia()
    return
  }

  if (boundQueries) {
    boundQueries.items.forEach(({ mql, handler }) => {
      mql?.removeEventListener?.('change', handler)
      mql?.removeListener?.(handler)
    })
  }

  const entries = [
    [MOBILE_QUERY, isMobileRef],
    [COMPACT_QUERY, isCompactRef],
    [TOUCH_QUERY, isTouchRef]
  ].map(([query, targetRef]) => {
    const mql = window.matchMedia(query)
    targetRef.value = Boolean(mql?.matches)
    const handler = (event) => {
      targetRef.value = Boolean(event?.matches ?? mql?.matches)
    }
    if (mql?.addEventListener) {
      mql.addEventListener('change', handler)
    } else if (mql?.addListener) {
      mql.addListener(handler)
    }
    return { mql, handler }
  })

  boundQueries = {
    matchMedia: currentMatchMedia,
    items: entries
  }
}

export function useViewport() {
  ensureListeners()
  return {
    isMobile: readonly(isMobileRef),
    isCompact: readonly(isCompactRef),
    isTouch: readonly(isTouchRef)
  }
}
