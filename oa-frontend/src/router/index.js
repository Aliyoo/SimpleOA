import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { findFirstVisibleLeafMenuPath } from '@/utils/navigation'

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: '/login',
      name: 'Login',
      component: () => import('@/views/Login.vue')
    },
    {
      path: '/',
      component: () => import('@/layouts/MainLayout.vue'),
      meta: { requiresAuth: true },
      children: [
        {
          path: '',
          redirect: '/dashboard'
        },
        {
          path: 'dashboard',
          name: 'Dashboard',
          component: () => import('@/views/Dashboard.vue'),
          meta: { requiresAuth: true, pageTitle: '仪表盘' }
        },
        {
          path: 'projects',
          name: 'Projects',
          component: () => import('@/views/Projects.vue'),
          meta: { requiresAuth: true, pageTitle: '项目管理' },
          children: [
            {
              path: 'new',
              name: 'ProjectCreate',
              component: () => import('@/views/ProjectForm.vue'),
              meta: { requiresAuth: true, pageTitle: '新建项目' }
            },
            {
              path: 'edit/:id',
              name: 'ProjectEdit',
              component: () => import('@/views/ProjectForm.vue'),
              meta: { requiresAuth: true, pageTitle: '编辑项目' }
            },
            {
              path: ':id',
              name: 'ProjectDetail',
              component: () => import('@/views/ProjectDetail.vue'),
              meta: { requiresAuth: true, pageTitle: '项目详情' }
            }
          ]
        },
        {
          path: 'tasks',
          name: 'Tasks',
          component: () => import('@/views/Tasks.vue'),
          meta: { requiresAuth: true, pageTitle: '任务管理' }
        },
        {
          path: 'tasks/new',
          redirect: '/tasks'
        },
        {
          path: 'outsourcing-management',
          name: 'OutsourcingManagement',
          component: () => import('@/views/OutsourcingManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '外包管理' }
        },
        {
          path: 'payment-management',
          name: 'PaymentManagement',
          component: () => import('@/views/PaymentManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '回款管理' }
        },
        {
          path: 'project-report-dashboard',
          name: 'ProjectReportDashboard',
          component: () => import('@/views/reports/ProjectReportDashboard.vue'),
          meta: { requiresAuth: true, pageTitle: '项目人力与报销报表' }
        },
        {
          path: 'budget-management',
          name: 'BudgetManagement',
          component: () => import('@/views/BudgetManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '预算管理' }
        },
        {
          path: 'budget-expense-management',
          name: 'BudgetExpenseManagement',
          component: () => import('@/views/BudgetExpenseManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '预算支出管理' }
        },
        {
          path: 'budget-expense-management/new',
          name: 'BudgetCreate',
          component: () => import('@/views/BudgetForm.vue'),
          meta: { requiresAuth: true, pageTitle: '新建预算' }
        },
        {
          path: 'budget-expense-management/:id',
          name: 'BudgetDetail',
          component: () => import('@/views/BudgetDetail.vue'),
          meta: { requiresAuth: true, pageTitle: '预算详情' }
        },
        {
          path: 'budget-expense-management/edit/:id',
          name: 'BudgetEdit',
          component: () => import('@/views/BudgetForm.vue'),
          meta: { requiresAuth: true, pageTitle: '编辑预算' }
        },
        {
          path: 'performance-management',
          name: 'PerformanceManagement',
          component: () => import('@/views/PerformanceManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '绩效管理' },
          children: [
            {
              path: 'new',
              name: 'PerformanceCreate',
              component: () => import('@/views/PerformanceForm.vue'),
              meta: { requiresAuth: true, pageTitle: '新建绩效' }
            },
            {
              path: ':id',
              name: 'PerformanceDetail',
              component: () => import('@/views/PerformanceDetail.vue'),
              meta: { requiresAuth: true, pageTitle: '绩效详情' }
            },
            {
              path: 'edit/:id',
              name: 'PerformanceEdit',
              component: () => import('@/views/PerformanceForm.vue'),
              meta: { requiresAuth: true, pageTitle: '编辑绩效' }
            }
          ]
        },
        {
          path: 'time-management',
          name: 'TimeManagement',
          component: () => import('@/views/TimeManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '我的工时' }
        },
        {
          path: 'project-manager-time',
          name: 'ProjectManagerTime',
          component: () => import('@/views/ProjectManagerTimeManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '项目工时统计' }
        },
        {
          path: 'leave-management',
          name: 'LeaveManagement',
          component: () => import('@/views/LeaveManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '请假管理' },
          children: [
            {
              path: 'new',
              name: 'LeaveCreate',
              component: () => import('@/views/LeaveForm.vue'),
              meta: { requiresAuth: true, pageTitle: '请假申请' }
            },
            {
              path: ':id',
              name: 'LeaveDetail',
              component: () => import('@/views/LeaveDetail.vue'),
              meta: { requiresAuth: true, pageTitle: '请假详情' }
            },
            {
              path: 'edit/:id',
              name: 'LeaveEdit',
              component: () => import('@/views/LeaveForm.vue'),
              meta: { requiresAuth: true, pageTitle: '编辑请假' }
            }
          ]
        },
        {
          path: 'annual-leave-rules',
          name: 'AnnualLeaveRuleManagement',
          component: () => import('@/views/AnnualLeaveRuleManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '年假规则配置' }
        },
        {
          path: 'leave-balance',
          name: 'LeaveBalanceManagement',
          component: () => import('@/views/LeaveBalanceManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '假期余额管理' }
        },
        {
          path: 'travel-management',
          name: 'TravelManagement',
          component: () => import('@/views/TravelManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '出差管理' }
        },
        {
          path: 'reimbursement',
          name: 'Reimbursement',
          component: () => import('@/views/Reimbursement.vue'),
          meta: { requiresAuth: true, pageTitle: '报销管理' },
          children: [
            {
              path: 'new',
              name: 'ReimbursementCreate',
              component: () => import('@/views/ReimbursementForm.vue'),
              meta: { requiresAuth: true, pageTitle: '新建报销' }
            },
            {
              path: ':id',
              name: 'ReimbursementDetail',
              component: () => import('@/views/ReimbursementDetail.vue'),
              meta: { requiresAuth: true, pageTitle: '报销详情' }
            },
            {
              path: 'edit/:id',
              name: 'ReimbursementEdit',
              component: () => import('@/views/ReimbursementForm.vue'),
              meta: { requiresAuth: true, pageTitle: '编辑报销' }
            }
          ]
        },
        {
          path: 'reimbursement/finance-review',
          name: 'ReimbursementFinanceReview',
          component: () => import('@/views/ReimbursementFinanceReview.vue'),
          meta: { requiresAuth: true, pageTitle: '财务审查' }
        },
        {
          path: 'approvals',
          name: 'Approvals',
          component: () => import('@/views/Approvals.vue'),
          meta: { requiresAuth: true, pageTitle: '审批管理' }
        },
        {
          path: 'user-management',
          name: 'UserManagement',
          component: () => import('@/views/UserManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '用户管理' }
        },
        {
          path: 'role-management',
          name: 'RoleManagement',
          component: () => import('@/views/RoleManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '角色管理' }
        },
        {
          path: 'permission-management',
          name: 'PermissionManagement',
          component: () => import('@/views/PermissionManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '权限管理' }
        },
        {
          path: 'log-management',
          name: 'LogManagement',
          component: () => import('@/views/LogManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '日志管理' }
        },
        {
          path: 'notification',
          name: 'Notification',
          component: () => import('@/views/Notification.vue'),
          meta: { requiresAuth: true, pageTitle: '通知管理' },
          children: [
            {
              path: 'new',
              name: 'NotificationCreate',
              component: () => import('@/views/NotificationForm.vue'),
              meta: { requiresAuth: true, pageTitle: '新建通知' }
            },
            {
              path: ':id',
              name: 'NotificationDetail',
              component: () => import('@/views/NotificationDetail.vue'),
              meta: { requiresAuth: true, pageTitle: '通知详情' }
            },
            {
              path: 'edit/:id',
              name: 'NotificationEdit',
              component: () => import('@/views/NotificationForm.vue'),
              meta: { requiresAuth: true, pageTitle: '编辑通知' }
            }
          ]
        },
        {
          path: 'announcement',
          name: 'Announcement',
          component: () => import('@/views/Announcement.vue'),
          meta: { requiresAuth: true, pageTitle: '公告管理' },
          children: [
            {
              path: 'new',
              name: 'AnnouncementCreate',
              component: () => import('@/views/AnnouncementForm.vue'),
              meta: { requiresAuth: true, pageTitle: '新建公告' }
            },
            {
              path: ':id',
              name: 'AnnouncementDetail',
              component: () => import('@/views/AnnouncementDetail.vue'),
              meta: { requiresAuth: true, pageTitle: '公告详情' }
            },
            {
              path: 'edit/:id',
              name: 'AnnouncementEdit',
              component: () => import('@/views/AnnouncementForm.vue'),
              meta: { requiresAuth: true, pageTitle: '编辑公告' }
            }
          ]
        },
        {
          path: 'system-config',
          name: 'SystemConfig',
          component: () => import('@/views/SystemConfig.vue'),
          meta: { requiresAuth: true, pageTitle: '系统配置' }
        },
        {
          path: 'workday-management',
          name: 'WorkdayManagement',
          component: () => import('@/views/WorkdayManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '工作日配置' }
        },
        {
          path: 'holiday-management',
          name: 'HolidayManagement',
          component: () => import('@/views/HolidayManagement.vue'),
          meta: { requiresAuth: true, pageTitle: '节假日配置' }
        },
        {
          path: 'profile',
          name: 'Profile',
          component: () => import('@/views/Profile.vue'),
          meta: { requiresAuth: true, pageTitle: '个人资料' }
        }
      ]
    }
  ]
})

// 路由与权限的映射关系
const routePermissionMap = {
  Dashboard: 'dashboard:view',
  Projects: 'project:view',
  ProjectCreate: 'project:view',
  ProjectEdit: 'project:view',
  ProjectDetail: 'project:view',
  Tasks: 'task:view',
  OutsourcingManagement: 'outsourcing:view',
  PaymentManagement: 'payment:view',
  ProjectReportDashboard: 'budget:view',
  BudgetManagement: 'budget:view',
  BudgetDetail: 'budget:view',
  BudgetCreate: 'budget:view',
  BudgetEdit: 'budget:view',
  BudgetExpenseManagement: 'budget:expense:view',
  PerformanceManagement: 'performance:view',
  TimeManagement: 'time:view',
  ProjectManagerTime: 'manager-time:view',
  LeaveManagement: 'leave:view',
  AnnualLeaveRuleManagement: 'annual-rule:view',
  LeaveBalanceManagement: 'balance:adjust',
  TravelManagement: 'travel:view',
  Reimbursement: 'reimbursement:view',
  ReimbursementFinanceReview: 'reimbursement:finance_review',
  Approvals: 'approval:view',
  UserManagement: 'user:view',
  RoleManagement: 'role:view',
  PermissionManagement: 'permission:view',
  LogManagement: 'log:view',
  Notification: 'notification:view',
  Announcement: 'announcement:view',
  SystemConfig: 'system:view',
  WorkdayManagement: 'workday:view',
  HolidayManagement: 'holiday:view',
  Profile: 'profile:view'
}

// 添加全局状态标记
let isUserRestoring = false

router.beforeEach(async (to, from, next) => {
  const userStore = useUserStore()

  // 检查是否需要登录
  if (to.matched.some((record) => record.meta.requiresAuth)) {
    // 如果没有认证状态且不在恢复过程中，跳转到登录页
    if (!userStore.isAuthenticated && !isUserRestoring) {
      next({ name: 'Login', query: { redirect: to.fullPath } })
      return
    }

    // 如果有认证状态但没有用户信息，尝试获取用户信息
    if (!userStore.user && userStore.isAuthenticated) {
      if (!isUserRestoring) {
        isUserRestoring = true
        try {
          await userStore.fetchUser()
          // 确保权限和菜单也已加载
          if (userStore.permissions.length === 0) {
            await userStore.fetchUserPermissions()
          }
          if (userStore.menus.length === 0) {
            await userStore.fetchUserMenus()
          }
          isUserRestoring = false
          checkPermissionAndNavigate(to, next, userStore)
        } catch (error) {
          console.error('验证用户信息失败:', error)
          isUserRestoring = false
          // 认证失败，跳转到登录页
          next({ name: 'Login', query: { redirect: to.fullPath } })
        }
        return
      } else {
        // 如果正在恢复过程中，等待一段时间再重试
        setTimeout(() => {
          next({ ...to, replace: true })
        }, 100)
        return
      }
    }

    // 已经有用户信息，但可能缺少权限或菜单，尝试补全
    if (userStore.user && (userStore.permissions.length === 0 || userStore.menus.length === 0)) {
      try {
        if (userStore.permissions.length === 0) {
          await userStore.fetchUserPermissions()
        }
        if (userStore.menus.length === 0) {
          await userStore.fetchUserMenus()
        }
      } catch (error) {
        console.warn('补全用户权限或菜单失败:', error)
        // 不阻塞导航，继续执行
      }
    }

    // 检查权限后继续导航
    checkPermissionAndNavigate(to, next, userStore)
    return
  }

  // 如果不需要登录，直接允许访问
  next()
})

// 检查权限并导航的辅助函数
function checkPermissionAndNavigate(to, next, userStore) {
  // 如果是admin用户，允许访问所有路由
  if (userStore.isAdmin) {
    next()
    return
  }

  // 检查是否有权限访问该路由
  if (to.name && routePermissionMap[to.name]) {
    const requiredPermission = routePermissionMap[to.name]
    if (userStore.hasPermission(requiredPermission)) {
      next()
    } else {
      // 如果没有权限，优先保持既有 Dashboard/Profile 回退，再进入用户菜单中第一个可访问页面
      if (userStore.hasPermission('dashboard:view')) {
        next({ name: 'Dashboard' })
        return
      }
      if (userStore.hasPermission('profile:view')) {
        next({ name: 'Profile' })
        return
      }

      const firstMenuPath = findFirstVisibleLeafMenuPath(userStore.menus, (path) => {
        const resolved = router.resolve(path)
        if (resolved.matched.length === 0) return false
        const requiredMenuPermission = resolved.name ? routePermissionMap[resolved.name] : null
        return !requiredMenuPermission || userStore.hasPermission(requiredMenuPermission)
      })

      if (firstMenuPath) {
        next({ path: firstMenuPath })
      } else {
        // 如果没有任何可访问页面，跳转到登录页
        next({ name: 'Login' })
      }
    }
  } else {
    // 如果路由没有配置权限要求，允许访问
    next()
  }
}

export default router
