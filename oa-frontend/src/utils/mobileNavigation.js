const roleMatches = (roleName, expectedRole) =>
  roleName === expectedRole || roleName.includes(expectedRole)

export const getMobileNavigationKind = (roles = []) => {
  const roleNames = roles.map((role) => typeof role === 'string' ? role : role?.name).filter(Boolean)
  const hasRole = (...expectedRoles) =>
    roleNames.some((roleName) => expectedRoles.some((expectedRole) => roleMatches(roleName, expectedRole)))

  if (hasRole('ROLE_MANAGER', 'MANAGER', '项目经理')) return 'manager'
  if (hasRole('ROLE_SOFTWARE_LEADER', 'ROLE_HARDWARE_LEADER', 'LEADER', '领导')) return 'leader'
  return 'employee'
}
