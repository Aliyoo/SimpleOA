import { ref } from 'vue'

export const useMobileDisclosure = ({ defaultFirstOpen = true } = {}) => {
  const explicitStates = ref(new Map())

  const isExpanded = (key, index = 0) => {
    if (explicitStates.value.has(key)) return explicitStates.value.get(key)
    return defaultFirstOpen && index === 0
  }

  const toggle = (key, index = 0) => {
    const nextStates = new Map(explicitStates.value)
    nextStates.set(key, !isExpanded(key, index))
    explicitStates.value = nextStates
  }

  return { isExpanded, toggle }
}
