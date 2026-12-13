import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import UserManagement from '../views/UserManagement.vue'
import RoleManagement from '../views/RoleManagement.vue'
import PermissionManagement from '../views/PermissionManagement.vue'
import api from '../utils/axios.js'

vi.mock('../utils/axios.js', () => ({
  default: {
    get: vi.fn(),
    put: vi.fn(),
    post: vi.fn(),
    delete: vi.fn()
  }
}))

const mountWithStubs = (component) => mount(component, {
  global: {
    stubs: {
      BaseTable: true,
      PersonnelFilter: true,
      'el-button': true,
      'el-dialog': true,
      'el-form': true,
      'el-form-item': true,
      'el-input': true,
      'el-select': true,
      'el-option': true,
      'el-tag': true,
      'el-tree': true,
      'el-tabs': true,
      'el-tab-pane': true,
      'el-switch': true
    }
  }
})

const permissionTree = [
  {
    id: 'resource_USER',
    name: '用户管理',
    isGroup: true,
    children: [{ id: 17, name: '查看用户', permissionCode: 'user:view', isGroup: false }]
  }
]

beforeEach(() => {
  vi.clearAllMocks()
  api.get.mockImplementation(async (url) => {
    if (url === '/api/roles') {
      return { data: [{ id: 42, name: 'ROLE_MANAGER', description: '部门管理' }] }
    }
    if (url === '/api/permissions/tree') return { data: permissionTree }
    if (url === '/api/permissions') return { data: [] }
    if (url === '/api/users') return { data: [] }
    return { data: [] }
  })
  api.put.mockResolvedValue({ data: {} })
  api.post.mockResolvedValue({ data: {} })
})

describe('角色与权限展示改造不改变请求值', () => {
  it('角色分配下拉显示中文，但提交仍使用原 role.id', async () => {
    const wrapper = mountWithStubs(UserManagement)
    await flushPromises()

    const user = { id: 9, username: 'tester', roles: [{ id: 42, name: 'ROLE_MANAGER' }] }
    await wrapper.vm.handleAssignRoles(user)
    expect(wrapper.vm.roleForm.roles).toEqual([42])
    expect(wrapper.vm.roleList[0].id).toBe(42)

    await wrapper.vm.submitRoleForm()
    expect(api.put).toHaveBeenCalledWith('/api/users/9/roles', [42])
    wrapper.unmount()
  })

  it('角色授权树的本地化展示副本保留权限 ID，并只提交权限 ID', async () => {
    const wrapper = mountWithStubs(RoleManagement)
    await flushPromises()

    expect(wrapper.vm.displayPermissionTree[0].id).toBe('resource_USER')
    expect(wrapper.vm.displayPermissionTree[0].children[0]).toMatchObject({
      id: 17,
      permissionCode: 'user:view',
      displayName: '查看用户',
      identifier: 'user:view'
    })
    expect(wrapper.vm.permissionTree).toEqual(permissionTree)

    wrapper.vm.roleFormRef = {
      validate: (callback) => callback(true),
      validateField: () => {}
    }
    wrapper.vm.roleForm.name = 'custom-role'
    wrapper.vm.roleForm.permissions = []
    wrapper.vm.handleCheckChange({}, { checkedKeys: ['resource_USER', 17] })
    expect(wrapper.vm.roleForm.permissions).toEqual([17])

    await wrapper.vm.submitForm()
    expect(api.post).toHaveBeenCalledWith('/api/roles', expect.objectContaining({ permissions: [17] }))
    wrapper.unmount()
  })

  it('权限编辑仍将原权限 ID、权限码、资源码和动作码提交给 API', async () => {
    const wrapper = mountWithStubs(PermissionManagement)
    await flushPromises()

    wrapper.vm.permissionFormRef = { validate: (callback) => callback(true) }
    Object.assign(wrapper.vm.permissionForm, {
      id: 23,
      name: 'user:view',
      description: '查看用户',
      permissionType: 'FUNCTIONAL',
      resource: 'USER',
      action: 'READ',
      dataScope: 'ALL',
      isActive: true
    })

    await wrapper.vm.submitPermissionForm()
    expect(api.put).toHaveBeenCalledWith('/api/permissions/23', expect.objectContaining({
      id: 23,
      name: 'user:view',
      resource: 'USER',
      action: 'READ'
    }))
    wrapper.unmount()
  })
})
