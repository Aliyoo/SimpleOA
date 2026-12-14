import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { ElMessage } from 'element-plus'
import UserManagement from '../views/UserManagement.vue'
import RoleManagement from '../views/RoleManagement.vue'
import PermissionManagement from '../views/PermissionManagement.vue'
import ProjectReportDashboard from '../views/reports/ProjectReportDashboard.vue'
import api from '../utils/axios.js'

vi.mock('../utils/axios.js', () => ({
  default: {
    get: vi.fn(),
    put: vi.fn(),
    post: vi.fn(),
    delete: vi.fn()
  }
}))

vi.mock('../stores/user', () => ({
  useUserStore: () => ({ user: { id: 1, roles: [] } })
}))

const BaseTableStub = {
  props: ['data', 'columns'],
  template: `
    <div class="base-table-stub">
      <div v-for="row in data" :key="row.id" class="table-row-stub">
        <slot name="permissionName" :row="row" />
        <slot name="roles" :row="row" />
      </div>
    </div>
  `
}

const commonStubs = {
  BaseTable: BaseTableStub,
  PersonnelFilter: true,
  'el-button': { props: ['type', 'size', 'disabled', 'loading'], template: '<button @click="$emit(\'click\')"><slot /></button>' },
  'el-dialog': { props: ['modelValue', 'title'], template: '<div v-if="modelValue" class="dialog-stub"><div class="dialog-title">{{ title }}</div><slot /><slot name="footer" /></div>' },
  'el-form': {
    methods: {
      validate: (cb) => (typeof cb === 'function' ? cb(true) : Promise.resolve(true)),
      clearValidate: () => {},
      resetFields: () => {},
      validateField: () => {}
    },
    template: '<form><slot /></form>'
  },
  'el-form-item': { props: ['label'], template: '<div class="form-item-stub"><slot /></div>' },
  'el-input': { props: ['modelValue'], template: '<input :value="modelValue" />' },
  'el-select': { props: ['modelValue'], template: '<div class="select-stub"><slot /></div>' },
  'el-option': { props: ['label', 'value'], template: '<div class="option-stub" :data-value="value">{{ label }}<slot /></div>' },
  'el-tag': { props: ['type'], template: '<span class="tag-stub"><slot /></span>' },
  'el-tree': {
    props: ['data'],
    methods: {
      setCheckedKeys: () => {}
    },
    template: `
      <div class="tree-stub">
        <div v-for="node in data" :key="node.id" class="tree-group">
          <slot :data="node" />
          <div v-for="child in node.children || []" :key="child.id" class="tree-leaf">
            <slot :data="child" />
          </div>
        </div>
      </div>
    `
  },
  'el-tabs': { props: ['modelValue'], template: '<div><slot /></div>' },
  'el-tab-pane': { props: ['label'], template: '<div><slot /></div>' },
  'el-descriptions': true,
  'el-descriptions-item': true,
  'el-timeline': true,
  'el-timeline-item': true,
  'el-empty': true,
  'el-switch': true,
  'el-tooltip': true,
  'el-icon': true,
  'el-date-picker': true,
  'el-row': { template: '<div><slot /></div>' },
  'el-col': { template: '<div><slot /></div>' },
  'el-card': { template: '<div><slot name="header" /><slot /></div>' },
  'el-table': { props: ['data'], template: '<div />' },
  'el-table-column': true
}

const mountWithStubs = (component) => mount(component, {
  global: {
    stubs: commonStubs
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

const permissionList = [
  {
    id: 23,
    name: 'user:view',
    description: '查看用户',
    permissionType: 'FUNCTIONAL',
    resource: 'USER',
    action: 'READ',
    isActive: true
  },
  {
    id: 24,
    name: 'budget:approve',
    description: '审批预算',
    permissionType: 'FUNCTIONAL',
    resource: 'BUDGET',
    action: 'APPROVE',
    isActive: true
  }
]

beforeEach(() => {
  vi.clearAllMocks()
  api.get.mockImplementation(async (url) => {
    if (url === '/api/roles') {
      return { data: [{ id: 42, name: 'ROLE_MANAGER', description: '部门管理' }] }
    }
    if (url === '/api/permissions/tree') return { data: permissionTree }
    if (url === '/api/permissions') return { data: permissionList }
    if (url === '/api/users') return { data: [] }
    if (url === '/api/projects') return { data: [{ id: 1, name: '移动办公一期' }] }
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
    await wrapper.vm.$nextTick()

    const option = wrapper.find('.option-stub[data-value="42"]')
    expect(option.exists()).toBe(true)
    expect(option.text()).toContain('部门经理（ROLE_MANAGER）')
    expect(wrapper.vm.roleForm.roles).toEqual([42])
    expect(wrapper.vm.roleList[0].id).toBe(42)

    await wrapper.vm.submitRoleForm()
    expect(api.put).toHaveBeenCalledWith('/api/users/9/roles', [42])
    wrapper.unmount()
  })

  it('角色授权树的本地化展示副本渲染中文与编码，并只提交权限 ID', async () => {
    const wrapper = mountWithStubs(RoleManagement)
    await flushPromises()

    await wrapper.vm.showAddDialog()
    await wrapper.vm.$nextTick()

    expect(wrapper.text()).toContain('用户管理')
    expect(wrapper.text()).toContain('查看用户')
    expect(wrapper.text()).toContain('user:view')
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

  it('权限编辑保留原始字段，且权限搜索支持中文描述、权限码、资源和动作', async () => {
    const wrapper = mountWithStubs(PermissionManagement)
    await flushPromises()

    expect(wrapper.text()).toContain('查看用户')
    expect(wrapper.text()).toContain('user:view')
    expect(wrapper.text()).toContain('审批预算')

    wrapper.vm.permissionSearch = 'user:view'
    expect(wrapper.vm.filteredPermissions.map((p) => p.id)).toEqual([23])

    wrapper.vm.permissionSearch = '审批预算'
    expect(wrapper.vm.filteredPermissions.map((p) => p.id)).toEqual([24])

    wrapper.vm.permissionSearch = 'budget'
    expect(wrapper.vm.filteredPermissions.map((p) => p.id)).toEqual([24])

    wrapper.vm.permissionSearch = 'read'
    expect(wrapper.vm.filteredPermissions.map((p) => p.id)).toEqual([23])

    wrapper.vm.permissionSearch = ''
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

  it('ProjectReportDashboard 权限错误提示使用本地化角色名称', async () => {
    const errorSpy = vi.spyOn(ElMessage, 'error').mockImplementation(() => {})
    api.get.mockImplementation(async (url) => {
      if (url === '/api/projects') return { data: [{ id: 1, name: '移动办公一期' }] }
      throw new Error('403 Forbidden')
    })

    const wrapper = mountWithStubs(ProjectReportDashboard)
    await flushPromises()
    await wrapper.vm.fetchData()

    expect(errorSpy).toHaveBeenCalledTimes(1)
    const msg = errorSpy.mock.calls[0][0]
    expect(msg).toContain('系统管理员（ROLE_ADMIN）')
    expect(msg).toContain('财务管理员（ROLE_FINANCE）')
    expect(msg).toContain('部门经理（ROLE_MANAGER）')

    errorSpy.mockRestore()
    wrapper.unmount()
  })
})
