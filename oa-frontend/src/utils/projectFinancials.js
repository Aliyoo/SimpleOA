export const getUserRoleNames = (user) => {
  const roles = user?.roles || []
  return roles
    .map((role) => (typeof role === 'string' ? role : role?.name))
    .filter(Boolean)
    .map((roleName) => roleName.toUpperCase())
}

export const userHasRole = (user, roleName) => {
  if (!roleName) return false
  const expected = roleName.toUpperCase().replace(/^ROLE_/, '')
  return getUserRoleNames(user).some((actual) => actual.replace(/^ROLE_/, '') === expected)
}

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
