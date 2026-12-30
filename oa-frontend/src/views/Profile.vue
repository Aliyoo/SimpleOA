<template>
  <div class="profile-container oa-page-container">
    <div class="oa-page-content">
      <section class="mobile-profile-summary">
        <div class="mobile-profile-summary__main">
          <el-avatar :size="48" :src="userStore.user?.avatar || defaultAvatar" />
          <div class="mobile-profile-summary__meta">
            <h3>{{ userInfo.name || userStore.user?.realName || userInfo.username || '用户' }}</h3>
            <p>{{ userRoleLabels.length ? userRoleLabels.join(' · ') : '普通成员' }}</p>
          </div>
        </div>
        <div class="mobile-profile-summary__actions">
          <div class="mobile-profile-action-row">
            <span>外观主题</span>
            <ThemeToggle mode="dropdown" />
          </div>
          <el-button type="danger" plain class="mobile-logout-btn" @click="handleLogout">退出登录</el-button>
        </div>
      </section>
      <el-tabs v-model="activeTab">
      <el-tab-pane label="个人信息" name="info">
        <div class="oa-section-card">
          <div class="oa-section-header">
            <h3 class="oa-section-title">个人信息</h3>
          </div>
        <el-form :model="userInfo" label-width="100px" class="info-form">
          <el-form-item label="用户名">
            <el-input v-model="userInfo.username" disabled />
          </el-form-item>

          <el-form-item label="姓名">
            <el-input v-model="userInfo.name" />
          </el-form-item>

          <el-form-item label="邮箱">
            <el-input v-model="userInfo.email" />
          </el-form-item>

          <el-form-item label="手机号">
            <el-input v-model="userInfo.phone" />
          </el-form-item>

          <el-form-item>
            <el-button type="primary" v-throttle:2000="updateProfile">保存修改</el-button>
          </el-form-item>
        </el-form>
        </div>
      </el-tab-pane>

      <el-tab-pane label="修改密码" name="password">
        <div class="oa-section-card">
          <div class="oa-section-header">
            <h3 class="oa-section-title">修改密码</h3>
          </div>
        <el-form
          ref="passwordFormRef"
          :model="passwordForm"
          label-width="100px"
          class="password-form"
          :rules="passwordRules"
        >
          <el-form-item label="原密码" prop="oldPassword">
            <el-input v-model="passwordForm.oldPassword" type="password" show-password />
          </el-form-item>

          <el-form-item label="新密码" prop="newPassword">
            <el-input v-model="passwordForm.newPassword" type="password" show-password />
          </el-form-item>

          <el-form-item label="确认密码" prop="confirmPassword">
            <el-input v-model="passwordForm.confirmPassword" type="password" show-password />
          </el-form-item>

          <el-form-item>
            <el-button type="primary" v-throttle:2000="changePassword">修改密码</el-button>
          </el-form-item>
        </el-form>
        </div>
      </el-tab-pane>
    </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import api from '../utils/axios.js'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import ThemeToggle from '@/components/ThemeToggle.vue'
import defaultAvatar from '@/assets/default-avatar.png'
import { formatRoleLabel } from '@/utils/displayNames'

const activeTab = ref('info')
const router = useRouter()
const userStore = useUserStore()

const userRoleLabels = computed(() =>
  (userStore.user?.roles || [])
    .map((role) => formatRoleLabel(typeof role === 'string' ? role : role?.name))
    .filter(Boolean)
)

const handleLogout = async () => {
  try {
    await userStore.logout()
    router.push('/login')
  } catch (error) {
    console.error('Logout failed:', error)
  }
}

const userInfo = reactive({
  id: null,
  username: '',
  name: '',
  email: '',
  phone: ''
})

const passwordForm = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

const passwordRules = {
  oldPassword: [{ required: true, message: '请输入原密码', trigger: 'blur' }],
  newPassword: [
    { required: true, message: '请输入新密码', trigger: 'blur' },
    { min: 6, message: '密码长度不能少于6位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请确认密码', trigger: 'blur' },
    {
      validator: (rule, value, callback) => {
        if (value !== passwordForm.newPassword) {
          callback(new Error('两次输入密码不一致!'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
}

const passwordFormRef = ref(null)

const fetchUserInfo = async () => {
  try {
    const response = await api.get('/api/auth/profile')
    Object.assign(userInfo, response.data)
  } catch (error) {
    console.error('获取用户信息失败:', error)
    ElMessage.error('获取用户信息失败: ' + (error.response?.data?.message || error.message))
  }
}

const updateProfile = async () => {
  try {
    const response = await api.put('/api/auth/profile', {
      name: userInfo.name,
      email: userInfo.email,
      phone: userInfo.phone
    })

    if (response.data.status === 'success') {
      // 更新用户store中的信息
      if (response.data.user) {
        userStore.user = response.data.user
        // 同步更新本地缓存
        const { setItem } = await import('../utils/storage')
        setItem('user', userStore.user)
      }
      ElMessage.success('个人信息更新成功')
    } else {
      ElMessage.error('更新失败: ' + response.data.message)
    }
  } catch (error) {
    console.error('更新个人信息失败:', error)
    ElMessage.error('更新失败: ' + (error.response?.data?.message || error.message))
  }
}

const changePassword = async () => {
  if (!passwordFormRef.value) {
    ElMessage.error('表单引用未找到，请刷新页面重试')
    return
  }

  try {
    const valid = await passwordFormRef.value.validate()
    if (valid) {
      const response = await api.post('/api/auth/change-password', {
        oldPassword: passwordForm.oldPassword,
        newPassword: passwordForm.newPassword
      })

      if (response.data.status === 'success') {
        ElMessage.success('密码修改成功')
        // 重置表单数据
        passwordForm.oldPassword = ''
        passwordForm.newPassword = ''
        passwordForm.confirmPassword = ''
        // 清除表单验证状态
        passwordFormRef.value.resetFields()
      } else {
        ElMessage.error('密码修改失败: ' + response.data.message)
      }
    }
  } catch (error) {
    console.error('密码修改失败:', error)
    if (error.response?.data?.message) {
      ElMessage.error('密码修改失败: ' + error.response.data.message)
    } else if (error.message) {
      ElMessage.error('密码修改失败: ' + error.message)
    } else {
      ElMessage.error('密码修改失败，请重试')
    }
  }
}

onMounted(() => {
  fetchUserInfo()
})
</script>

<style scoped>
.profile-container {
  padding: 0;
}

.mobile-profile-summary {
  display: none;
}

.info-form,
.password-form {
  max-width: 600px;
  margin-top: 20px;
}

@media (max-width: 768px) {
  .mobile-profile-summary {
    display: flex;
    flex-direction: column;
    gap: 12px;
    margin-bottom: 12px;
    padding: 14px;
    background: var(--oa-bg-card);
    border: 1px solid var(--oa-border-light);
    border-radius: var(--oa-border-radius-base);
    box-shadow: var(--oa-shadow-sm);
  }

  .mobile-profile-summary__main {
    display: flex;
    align-items: center;
    gap: 12px;
    min-width: 0;
  }

  .mobile-profile-summary__meta h3 {
    margin: 0;
    font-size: var(--oa-font-size-md);
    color: var(--oa-text-primary);
  }

  .mobile-profile-summary__meta p {
    margin: 4px 0 0;
    font-size: var(--oa-font-size-sm);
    color: var(--oa-text-secondary);
  }

  .mobile-profile-summary__actions {
    display: flex;
    flex-direction: column;
    gap: 10px;
    padding-top: 10px;
    border-top: 1px solid var(--oa-border-light);
  }

  .mobile-profile-action-row {
    display: flex;
    align-items: center;
    justify-content: space-between;
    font-size: var(--oa-font-size-base);
    color: var(--oa-text-regular);
  }

  .mobile-logout-btn {
    width: 100%;
    min-height: 44px;
  }

  .info-form,
  .password-form {
    max-width: none;
  }

  .info-form :deep(.el-form-item),
  .password-form :deep(.el-form-item) {
    display: block;
  }

  .info-form :deep(.el-form-item__label),
  .password-form :deep(.el-form-item__label) {
    display: block;
    width: auto !important;
    height: auto;
    margin-bottom: 6px;
    line-height: var(--oa-line-height-base);
    text-align: left;
  }

  .info-form :deep(.el-form-item__content),
  .password-form :deep(.el-form-item__content) {
    display: block;
    margin-left: 0 !important;
  }

  .info-form :deep(.el-button),
  .password-form :deep(.el-button) {
    width: 100%;
    min-height: 44px;
  }
}
</style>
