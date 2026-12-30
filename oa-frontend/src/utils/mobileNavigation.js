const roleMatches = (roleName, expectedRole) =>
  roleName === expectedRole || roleName.includes(expectedRole)

export const getMobileNavigationKind = (roles = []) => {
  const roleNames = (roles || [])
    .map((role) => (typeof role === 'string' ? role : role?.name))
    .filter(Boolean)
  const hasRole = (...expectedRoles) =>
    roleNames.some((roleName) =>
      expectedRoles.some((expectedRole) => roleMatches(roleName, expectedRole))
    )

  if (hasRole('ROLE_ADMIN', 'ADMIN', '管理员')) return 'admin'
  if (hasRole('ROLE_FINANCE', 'FINANCE', '财务')) return 'finance'
  if (hasRole('ROLE_MANAGER', 'MANAGER', '项目经理')) return 'manager'
  if (hasRole('ROLE_SOFTWARE_LEADER', 'ROLE_HARDWARE_LEADER', 'LEADER', '领导')) return 'leader'
  return 'employee'
}

export const getMobileNavConfig = (roles = [], isAdmin = false) => {
  const kind = isAdmin ? 'admin' : getMobileNavigationKind(roles)
  const home = { path: '/dashboard', label: '首页', iconName: 'Odometer' }
  const approvals = { path: '/approvals', label: '审批', iconName: 'Document' }
  const projects = { path: '/projects', label: '项目', iconName: 'Tickets' }
  const profile = { path: '/profile', label: '我的', iconName: 'User' }
  const reimbursement = { path: '/reimbursement', label: '报销', iconName: 'Wallet' }

  if (kind === 'admin') {
    return [
      home,
      approvals,
      projects,
      { path: '/budget-management', label: '预算', iconName: 'Coin' },
      profile
    ]
  }

  if (kind === 'finance') {
    return [
      home,
      approvals,
      { path: '/payment-management', label: '回款', iconName: 'Money' },
      reimbursement,
      profile
    ]
  }

  if (kind === 'manager') {
    return [
      home,
      approvals,
      { path: '/project-manager-time', label: '项目工时', iconName: 'Clock' },
      projects,
      profile
    ]
  }

  if (kind === 'leader') {
    return [home, approvals, projects, profile]
  }

  return [
    home,
    { path: '/time-management', label: '工时', iconName: 'Clock' },
    reimbursement,
    { path: '/leave-management', label: '请假', iconName: 'Calendar' },
    profile
  ]
}

const STANDALONE_SUB_ROUTES = ['/project-report-dashboard', '/calendar', '/setting']
const SUB_ROUTE_PATTERN = /\/(new|edit\/[^/]+|finance-review|\d+)$/

export const isMobileSubRoute = (route) => {
  const path = route?.path || ''
  if (!path || path === '/' || path === '/dashboard') return false
  if (STANDALONE_SUB_ROUTES.includes(path)) return true
  if (SUB_ROUTE_PATTERN.test(path)) return true
  if (Array.isArray(route?.matched) && route.matched.length > 2) return true
  return false
}

export const getMobileParentPath = (route) => {
  const path = route?.path || ''
  if (path === '/project-report-dashboard') return '/budget-management'
  if (path === '/calendar' || path === '/setting') return '/dashboard'
  if (path.startsWith('/reimbursement/')) return '/reimbursement'
  if (path.startsWith('/projects/')) return '/projects'
  if (path.startsWith('/budget-expense-management/')) return '/budget-expense-management'
  if (path.startsWith('/leave-management/')) return '/leave-management'
  if (path.startsWith('/performance-management/')) return '/performance-management'
  if (path.startsWith('/announcement/')) return '/announcement'
  if (path.startsWith('/notification/')) return '/notification'
  return '/dashboard'
}
