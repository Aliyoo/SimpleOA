import { userHasRole } from './userRoles'

export { getUserRoleNames, userHasRole } from './userRoles'

export const isAdminUser = (user) => userHasRole(user, 'ADMIN')

export const canViewProjectFinancials = (user, project) => {
  if (!user?.id || !project) return false
  if (isAdminUser(user) || userHasRole(user, 'FINANCE')) return true
  return project.manager?.id === user.id
}

export const canManageProjectFinancials = (user) => {
  if (!user?.id) return false
  return isAdminUser(user) || userHasRole(user, 'FINANCE')
}
