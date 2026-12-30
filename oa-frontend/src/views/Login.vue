<template>
  <div class="login-container">
    <!-- 主题切换按钮 -->
    <div class="theme-toggle-wrapper">
      <ThemeToggle mode="button" />
    </div>
    <el-form
      ref="loginFormRef"
      :model="loginForm"
      :rules="currentLoginRules"
      class="login-form"
      auto-complete="on"
      label-position="left"
    >
      <h3 class="title">SimpleOA 登录</h3>
      <p class="subtitle">SuperOA By AI Coding</p>

      <!-- 账号密码登录 -->
      <template v-if="loginType === 'password'">
        <el-form-item prop="username">
          <el-input
            ref="usernameInput"
            v-model="loginForm.username"
            name="username"
            type="text"
            placeholder="用户名"
            autocomplete="username"
            autocorrect="off"
            autocapitalize="none"
            spellcheck="false"
            enterkeyhint="next"
            :disabled="loading"
            @keyup.enter="handleLogin"
          ></el-input>
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="loginForm.password"
            name="password"
            type="password"
            placeholder="密码"
            autocomplete="current-password"
            enterkeyhint="done"
            show-password
            :disabled="loading"
            @keyup.enter="handleLogin"
          ></el-input>
        </el-form-item>
      </template>

      <!-- 手机号验证码登录 -->
      <template v-else>
        <el-form-item prop="phone">
          <el-input
            ref="phoneInput"
            v-model="loginForm.phone"
            name="phone"
            type="tel"
            inputmode="tel"
            autocomplete="tel"
            enterkeyhint="next"
            placeholder="手机号"
            :disabled="loading"
            maxlength="11"
            @keyup.enter="handleLogin"
          ></el-input>
        </el-form-item>
        <el-form-item prop="code">
          <div class="code-input-wrapper">
            <el-input
              v-model="loginForm.code"
              name="code"
              type="text"
              inputmode="numeric"
              autocomplete="one-time-code"
              enterkeyhint="done"
              placeholder="验证码"
              :disabled="loading"
              maxlength="6"
              @keyup.enter="handleLogin"
            ></el-input>
            <el-button
              :disabled="!canSendCode || countdown > 0"
              :loading="sendingCode"
              class="send-code-btn"
              @click="handleSendCode"
            >
              {{ countdown > 0 ? `${countdown}秒后重试` : '发送验证码' }}
            </el-button>
          </div>
        </el-form-item>
      </template>

      <el-form-item>
        <el-button :loading="loading" type="primary" class="login-button" @click="handleLogin">
          {{ loading ? '登录中...' : '登录' }}
        </el-button>
      </el-form-item>
      <div v-if="smsLoginEnabled" style="cursor: pointer" @click="handleLoginTypeChange">切换登录方式</div>
    </el-form>
  </div>
</template>

<script setup>
import { ref, onMounted, computed, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { useTheme } from '@/composables/useTheme'
import ThemeToggle from '@/components/ThemeToggle.vue'
import api from '@/utils/axios'
import { ElMessage } from 'element-plus'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()

// 初始化主题
const { initTheme } = useTheme()

// 登录方式：password 账号密码，sms 手机验证码
// SMS 后端接口尚未实现，默认隐藏入口；后端完成后通过 VITE_ENABLE_SMS_LOGIN=true 开启
const smsLoginEnabled = import.meta.env.VITE_ENABLE_SMS_LOGIN === 'true'
const loginType = ref('password')

const loginForm = ref({
  username: '',
  password: '',
  phone: '',
  code: ''
})

// 验证手机号格式
const validatePhone = (rule, value, callback) => {
  if (!value) {
    callback(new Error('请输入手机号'))
  } else if (!/^1[3-9]\d{9}$/.test(value)) {
    callback(new Error('请输入正确的手机号'))
  } else {
    callback()
  }
}

// 验证码验证
const validateCode = (rule, value, callback) => {
  if (!value) {
    callback(new Error('请输入验证码'))
  } else if (!/^\d{6}$/.test(value)) {
    callback(new Error('请输入6位数字验证码'))
  } else {
    callback()
  }
}

// 根据登录方式动态设置验证规则
const currentLoginRules = computed(() => {
  if (loginType.value === 'password') {
    return {
      username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
      password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
    }
  } else {
    return {
      phone: [{ validator: validatePhone, trigger: 'blur' }],
      code: [{ validator: validateCode, trigger: 'blur' }]
    }
  }
})

const loading = ref(false)
const loginFormRef = ref()
const usernameInput = ref()
const phoneInput = ref()

// 验证码相关
const sendingCode = ref(false)
const countdown = ref(0)
let countdownTimer = null

// 是否可以发送验证码
const canSendCode = computed(() => {
  return /^1[3-9]\d{9}$/.test(loginForm.value.phone)
})

// 发送验证码
const handleSendCode = async () => {
  if (!canSendCode.value || countdown.value > 0 || sendingCode.value) return

  sendingCode.value = true
  try {
    await api.post('/api/auth/send-sms-code', {
      phone: loginForm.value.phone
    })
    ElMessage.success('验证码已发送')
    // 开始倒计时
    countdown.value = 60
    countdownTimer = setInterval(() => {
      countdown.value--
      if (countdown.value <= 0) {
        clearInterval(countdownTimer)
        countdownTimer = null
      }
    }, 1000)
  } catch (error) {
    const message = error.response?.data?.message || '发送验证码失败，请稍后重试'
    ElMessage.error(message)
  } finally {
    sendingCode.value = false
  }
}

// 切换登录方式
const handleLoginTypeChange = () => {
  if (loginType.value === 'password') {
    loginType.value = 'sms'
  } else {
    loginType.value = 'password'
  }
  // 清空表单
  loginForm.value = {
    username: '',
    password: '',
    phone: '',
    code: ''
  }
  // 清除验证状态
  loginFormRef.value?.clearValidate()
  // 清除倒计时
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
    countdown.value = 0
  }
  // 聚焦输入框
  if (loginType.value === 'password') {
    setTimeout(() => {
      usernameInput.value?.focus()
    }, 100)
  } else {
    setTimeout(() => {
      phoneInput.value?.focus()
    }, 100)
  }
}

const handleLogin = () => {
  if (loading.value) return
  if (loginType.value === 'sms' && !smsLoginEnabled) {
    loginType.value = 'password'
    return
  }

  loginFormRef.value?.validate(async (valid) => {
    if (valid) {
      loading.value = true
      try {
        if (loginType.value === 'password') {
          await userStore.login(loginForm.value)
        } else {
          await userStore.loginBySms(loginForm.value)
        }
        // 获取跳转地址，如果没有则跳转到仪表盘页面
        const redirect = route.query.redirect || '/dashboard'
        router.push(redirect)
      } finally {
        loading.value = false
      }
    }
  })
}

onMounted(() => {
  // 初始化主题
  initTheme()

  // 仅桌面端自动聚焦用户名输入框，避免移动端打开页面强弹软键盘
  if (typeof window !== 'undefined' && window.innerWidth > 768) {
    usernameInput.value?.focus()
  }
})

onUnmounted(() => {
  // 清理倒计时
  if (countdownTimer) {
    clearInterval(countdownTimer)
    countdownTimer = null
  }
})
</script>

<style scoped>
.login-container {
  min-height: 100vh;
  min-height: 100dvh;
  width: 100%;
  background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 20px;
  box-sizing: border-box;
  position: relative;
  transition: all var(--oa-transition-base);
}

.theme-dark .login-container {
  background: linear-gradient(135deg, #2c3e50 0%, #34495e 100%);
}

.theme-toggle-wrapper {
  position: absolute;
  top: 20px;
  right: 20px;
  z-index: 10;
}

.login-form {
  position: relative;
  width: 400px;
  max-width: 100%;
  padding: 40px 35px;
  margin: 0;
  overflow: hidden;
  background: var(--oa-bg-card);
  box-shadow: var(--oa-shadow-dark);
  border-radius: var(--oa-border-radius-lg);
  border: 1px solid var(--oa-border-light);
  transition: all var(--oa-transition-base);
  backdrop-filter: blur(10px);
}

.title {
  font-size: 26px;
  color: var(--oa-text-primary);
  margin: 0 auto 10px auto;
  text-align: center;
  font-weight: var(--oa-font-weight-bold);
  transition: color var(--oa-transition-base);
}

.subtitle {
  font-size: 12px;
  color: var(--oa-text-secondary);
  margin: 0 auto 30px auto;
  text-align: center;
  font-weight: var(--oa-font-weight-normal);
  transition: color var(--oa-transition-base);
}

.login-button {
  width: 100%;
  background-color: var(--oa-primary-color);
  border-radius: var(--oa-border-radius-base);
  color: var(--oa-bg-white);
  border: none;
  font-weight: var(--oa-font-weight-medium);
  min-height: 44px;
  height: 44px;
  font-size: var(--oa-font-size-base);
  transition: all var(--oa-transition-fast);
}

.login-button:hover {
  background-color: var(--oa-primary-light-1);
  transform: translateY(-1px);
  box-shadow: var(--oa-shadow-light);
}

/* 登录方式切换 */
.login-type-switch {
  margin-bottom: 20px;
  display: flex;
  justify-content: center;
}

.login-type-switch :deep(.el-radio-group) {
  width: 100%;
}

.login-type-switch :deep(.el-radio-button) {
  flex: 1;
}

.login-type-switch :deep(.el-radio-button__inner) {
  width: 100%;
  border-radius: var(--oa-border-radius-base);
}

/* 验证码输入框容器 */
.code-input-wrapper {
  display: flex;
  gap: 10px;
  width: 100%;
}

.code-input-wrapper :deep(.el-input) {
  flex: 1;
}

.send-code-btn {
  white-space: nowrap;
  min-width: 120px;
  flex-shrink: 0;
}

/* 登录表单内的输入框样式 */
.login-form :deep(.el-input__wrapper) {
  background-color: var(--oa-bg-white);
  border: 1px solid var(--oa-border-base);
  transition: all var(--oa-transition-fast);
}

.login-form :deep(.el-input__wrapper:hover) {
  border-color: var(--oa-primary-light-3);
}

.login-form :deep(.el-input__wrapper.is-focus) {
  border-color: var(--oa-primary-color);
  box-shadow: 0 0 0 2px var(--oa-primary-light-9);
}

.login-form :deep(.el-input__inner) {
  color: var(--oa-text-primary);
  background-color: transparent;
}

.login-form :deep(.el-input__inner::placeholder) {
  color: var(--oa-text-placeholder);
}

/* 响应式设计 */
@media (max-width: 480px) {
  .login-form {
    width: 90%;
    padding: 30px 25px;
  }

  .theme-toggle-wrapper {
    top: 15px;
    right: 15px;
  }

  .title {
    font-size: 22px;
  }
}
</style>
