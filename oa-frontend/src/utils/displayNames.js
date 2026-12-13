const ROLE_DISPLAY_NAMES = Object.freeze({
  ROLE_ADMIN: '系统管理员',
  ROLE_USER: '普通用户',
  ROLE_MANAGER: '部门经理',
  ROLE_FINANCE: '财务管理员',
  ROLE_SOFTWARE_STAFF: '软件侧人员',
  ROLE_HARDWARE_STAFF: '硬件侧人员',
  ROLE_SOFTWARE_LEADER: '软件侧领导',
  ROLE_HARDWARE_LEADER: '硬件侧领导'
})

const PENDING_ROLE_MAPPINGS = new Set([
  'HR_MANAGER',
  'ROLE_HR_MANAGER',
  'HR',
  'ROLE_HR',
  'EMPLOYEE',
  'ROLE_PROJECT_MANAGER'
])

const RESOURCE_DISPLAY_NAMES = Object.freeze({
  DASHBOARD: '仪表盘',
  WORKTIME: '工时管理',
  MANAGER_WORKTIME: '项目工时',
  LEAVE: '请假管理',
  TRAVEL: '出差管理',
  REIMBURSEMENT: '报销管理',
  APPROVAL: '审批管理',
  PROJECT: '项目管理',
  TASK: '任务管理',
  OUTSOURCING: '外包管理',
  PAYMENT: '付款管理',
  BUDGET: '预算管理',
  PERFORMANCE: '绩效管理',
  USER: '用户管理',
  ROLE: '角色管理',
  PERMISSION: '权限管理',
  LOG: '日志管理',
  NOTIFICATION: '通知管理',
  ANNOUNCEMENT: '公告管理',
  SYSTEM: '系统配置',
  PROFILE: '个人资料'
})

const ACTION_DISPLAY_NAMES = Object.freeze({
  READ: '读取',
  CREATE: '创建',
  UPDATE: '更新',
  DELETE: '删除',
  ALL: '全部',
  APPROVE: '审批',
  BATCH: '批量操作',
  MANAGE: '管理',
  PROCESS: '处理',
  EXPORT: '导出',
  SEND: '发送',
  PUBLISH: '发布',
  EVALUATE: '评估',
  ASSIGN: '分配'
})

const PERMISSION_ACTION_ALIASES = Object.freeze({
  view: 'READ',
  add: 'CREATE',
  edit: 'UPDATE',
  delete: 'DELETE',
  approve: 'APPROVE',
  batch: 'BATCH',
  manage: 'MANAGE',
  process: 'PROCESS',
  export: 'EXPORT',
  send: 'SEND',
  publish: 'PUBLISH',
  evaluate: 'EVALUATE',
  assign: 'ASSIGN'
})

const asText = (value) => (typeof value === 'string' ? value : '')

export const getRoleDisplayName = (roleOrName) => {
  const role = typeof roleOrName === 'string' ? { name: roleOrName } : roleOrName || {}
  const name = asText(role.name)
  if (Object.hasOwn(ROLE_DISPLAY_NAMES, name)) return ROLE_DISPLAY_NAMES[name]
  if (PENDING_ROLE_MAPPINGS.has(name)) return name
  return asText(role.description).trim() || name
}

export const isRoleMappingPending = (roleOrName) => {
  const name = typeof roleOrName === 'string' ? roleOrName : asText(roleOrName?.name)
  return PENDING_ROLE_MAPPINGS.has(name)
}

export const formatRoleLabel = (roleOrName) => {
  const role = typeof roleOrName === 'string' ? { name: roleOrName } : roleOrName || {}
  const name = asText(role.name)
  const displayName = getRoleDisplayName(role)
  if (isRoleMappingPending(role)) return `${name}（映射待确认）`
  if (!name || displayName === name) return displayName
  return `${displayName}（${name}）`
}

export const toRoleOption = (role) => ({
  label: formatRoleLabel(role),
  value: role?.name
})

export const getResourceDisplayName = (resource) => {
  const rawValue = asText(resource)
  return RESOURCE_DISPLAY_NAMES[rawValue] || rawValue
}

export const getActionDisplayName = (action) => {
  const rawValue = asText(action)
  return ACTION_DISPLAY_NAMES[rawValue] || rawValue
}

const getActionFromPermissionName = (name) => {
  const segments = asText(name).split(':').slice(1)
  for (const segment of segments) {
    const action = PERMISSION_ACTION_ALIASES[segment.toLowerCase()] || segment.toUpperCase()
    if (Object.hasOwn(ACTION_DISPLAY_NAMES, action)) return action
  }
  return ''
}

export const getPermissionDisplayName = (permission = {}, fallbackResource = '') => {
  const description = asText(permission.description).trim()
  if (description) return description

  const rawName = asText(permission.name || permission.permissionCode)
  const resource = asText(permission.resource || fallbackResource)
  const action = asText(permission.action) || getActionFromPermissionName(rawName)
  const resourceName = getResourceDisplayName(resource)
  const actionName = getActionDisplayName(action)

  if (resourceName && actionName && resourceName !== resource && actionName !== action) {
    return `${resourceName} · ${actionName}`
  }

  return rawName || resource || action
}

export const getPermissionIdentifier = (permission = {}) =>
  asText(permission.permissionCode || permission.name)
