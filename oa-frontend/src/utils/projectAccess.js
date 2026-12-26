import { userHasRole } from './userRoles'

const PROJECT_CREATOR_ROLES = ['ADMIN', 'PROJECT_MANAGER', 'MANAGER', '项目经理']

export const canCreateProject = (user) => {
  if (!user?.id) return false
  return PROJECT_CREATOR_ROLES.some((roleName) => userHasRole(user, roleName))
}

export const canManageProject = (user, project) => {
  if (!user?.id || !project) return false
  if (userHasRole(user, 'ADMIN')) return true
  return project.manager?.id === user.id || project.createdBy === user.id
}
