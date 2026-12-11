/**
 * 防抖和节流工具函数
 * 用于优化函数执行频率，提升性能
 */

/**
 * 防抖函数 - 延迟执行，在等待期间再次触发会重置计时器
 * @param {Function} fn - 要防抖的函数
 * @param {number} delay - 延迟时间（毫秒），默认300ms
 * @param {boolean} immediate - 是否立即执行，默认false
 * @returns {Function} 防抖后的函数
 * 
 * @example
 * const debouncedSearch = debounce(() => {
 *   console.log('搜索')
 * }, 300)
 */
export function debounce(fn, delay = 300, immediate = false) {
  let timer = null
  
  return function (...args) {
    const context = this
    
    // 立即执行模式
    if (immediate && !timer) {
      fn.apply(context, args)
    }
    
    // 清除之前的定时器
    if (timer) {
      clearTimeout(timer)
    }
    
    // 设置新的定时器
    timer = setTimeout(() => {
      timer = null
      if (!immediate) {
        fn.apply(context, args)
      }
    }, delay)
  }
}

/**
 * 节流函数 - 在指定时间间隔内只执行一次
 * @param {Function} fn - 要节流的函数
 * @param {number} delay - 时间间隔（毫秒），默认1000ms
 * @returns {Function} 节流后的函数
 * 
 * @example
 * const throttledScroll = throttle(() => {
 *   console.log('滚动事件')
 * }, 200)
 */
export function throttle(fn, delay = 1000) {
  let lastExecTime = 0
  let timer = null
  
  return function (...args) {
    const context = this
    const now = Date.now()
    
    // 如果距离上次执行时间超过delay，立即执行
    if (now - lastExecTime >= delay) {
      lastExecTime = now
      return fn.apply(context, args)
    }
    
    // 否则设置定时器，在剩余时间后执行
    if (timer) clearTimeout(timer)
    timer = setTimeout(() => {
      lastExecTime = Date.now()
      fn.apply(context, args)
      timer = null
    }, delay - (now - lastExecTime))
  }
}

/**
 * 防抖函数 - 专门用于异步函数
 * @param {Function} fn - 要防抖的异步函数
 * @param {number} delay - 延迟时间（毫秒），默认300ms
 * @returns {Function} 防抖后的函数，返回Promise
 * 
 * @example
 * const debouncedSubmit = debounceAsync(async () => {
 *   await api.post('/api/data')
 * }, 500)
 */
export function debounceAsync(fn, delay = 300) {
  let timer = null
  
  return function (...args) {
    const context = this
    
    return new Promise((resolve, reject) => {
      if (timer) clearTimeout(timer)
      
      timer = setTimeout(async () => {
        try {
          const result = await fn.apply(context, args)
          resolve(result)
        } catch (error) {
          reject(error)
        } finally {
          timer = null
        }
      }, delay)
    })
  }
}

/**
 * 节流函数 - 专门用于异步函数
 * @param {Function} fn - 要节流的异步函数
 * @param {number} delay - 时间间隔（毫秒），默认1000ms
 * @returns {Function} 节流后的函数，返回Promise
 * 
 * @example
 * const throttledSubmit = throttleAsync(async () => {
 *   await api.post('/api/data')
 * }, 2000)
 */
export function throttleAsync(fn, delay = 1000) {
  let lastExecTime = 0
  let isExecuting = false
  
  return async function (...args) {
    const context = this
    const now = Date.now()
    
    // 如果正在执行，直接返回
    if (isExecuting) {
      return
    }
    
    // 如果距离上次执行时间不足，直接返回
    if (now - lastExecTime < delay) {
      return
    }
    
    lastExecTime = now
    isExecuting = true
    
    try {
      return await fn.apply(context, args)
    } finally {
      isExecuting = false
    }
  }
}