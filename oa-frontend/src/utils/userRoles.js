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
