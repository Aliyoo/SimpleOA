import { throttleAsync } from '@/utils/debounceThrottle.js'

/**
 * 异步节流指令
 * 用于按钮等元素，防止频繁点击导致重复提交
 * 
 * 用法：
 * 1. 基本用法（使用默认延迟2000ms）：
 *    <el-button v-throttle="submitHandler">提交</el-button>
 * 
 * 2. 指定延迟时间（使用参数）：
 *    <el-button v-throttle:1000="submitHandler">提交</el-button>
 *    <el-button v-throttle:3000="submitHandler">提交</el-button>
 * 
 * 注意：使用此指令时，不需要再添加 @click，指令会自动处理点击事件
 * 
 * @param {Function} binding.value - 要执行的异步函数
 * @param {number} binding.arg - 延迟时间（毫秒），可选，默认2000ms
 */
export const throttle = {
  mounted(el, binding) {
    const { value, arg } = binding
    
    // 验证绑定的值是否为函数
    if (typeof value !== 'function') {
      console.warn('v-throttle 指令需要绑定一个函数')
      return
    }
    
    // 获取延迟时间，默认2000ms
    const delay = arg ? parseInt(arg, 10) : 2000
    
    if (isNaN(delay) || delay <= 0) {
      console.warn('v-throttle 指令的延迟时间必须是正整数')
      return
    }
    
    // 创建节流函数
    const throttledFn = throttleAsync(value, delay)
    
    // 创建事件处理函数
    const handler = async (event) => {
      try {
        await throttledFn(event)
      } catch (error) {
        // 错误已在函数内部处理，这里不需要再次抛出
        console.error('节流函数执行错误:', error)
      }
    }
    
    // 绑定点击事件
    el.addEventListener('click', handler, { passive: false })
    
    // 存储处理函数，供unmounted使用
    el._throttleHandler = handler
    el._throttleDelay = delay
  },
  
  updated(el, binding) {
    // 如果绑定的值或参数发生变化，重新设置
    if (binding.value !== binding.oldValue || binding.arg !== binding.oldArg) {
      // 先移除旧的事件监听器
      if (el._throttleHandler) {
        el.removeEventListener('click', el._throttleHandler)
      }
      // 重新挂载
      throttle.mounted(el, binding)
    }
  },
  
  unmounted(el) {
    // 移除事件监听器
    if (el._throttleHandler) {
      el.removeEventListener('click', el._throttleHandler)
      delete el._throttleHandler
      delete el._throttleDelay
    }
  }
}

/**
 * 注册节流指令
 */
export function setupThrottleDirective(app) {
  app.directive('throttle', throttle)
}

export default throttle
