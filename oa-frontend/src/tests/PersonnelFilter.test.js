import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import PersonnelFilter from '../components/PersonnelFilter.vue'
import {
  ElForm,
  ElFormItem,
  ElSelect,
  ElOption,
  ElButton,
  ElDatePicker,
  ElInput,
  ElSwitch
} from 'element-plus'

// Mock axios
vi.mock('../utils/axios.js', () => ({
  default: {
    get: vi.fn(() => Promise.resolve({
      data: [
        { id: 1, name: 'ROLE_ADMIN' },
        { id: 2, name: 'ROLE_MANAGER' },
        { id: 3, name: 'HR_MANAGER', description: '人事管理' }
      ]
    }))
  }
}))

describe('PersonnelFilter', () => {
  let wrapper

  beforeEach(() => {
    wrapper = mount(PersonnelFilter, {
      global: {
        components: {
          ElForm,
          ElFormItem,
          ElSelect,
          ElOption,
          ElButton,
          ElDatePicker,
          ElInput,
          ElSwitch
        },
        stubs: {
          'el-icon': { template: '<i><slot /></i>' },
          'el-tag': { props: ['type', 'closable', 'size'], template: '<span class="el-tag"><slot /></span>' },
          'el-descriptions': { props: ['column', 'border', 'size'], template: '<div class="el-descriptions"><slot /></div>' },
          'el-descriptions-item': { props: ['label'], template: '<div class="el-descriptions-item"><slot /></div>' }
        }
      }
    })
  })

  afterEach(() => {
    wrapper?.unmount()
  })

  it('应该正确渲染组件', () => {
    expect(wrapper.exists()).toBe(true)
    expect(wrapper.find('.personnel-filter').exists()).toBe(true)
  })

  it('应该显示快捷预设按钮', () => {
    expect(wrapper.find('.preset-container').exists()).toBe(true)
    expect(wrapper.find('.preset-buttons').exists()).toBe(true)
  })

  it('应该显示筛选表单', () => {
    expect(wrapper.find('.filter-form').exists()).toBe(true)
  })

  it('角色筛选标签显示中文并保留原始 role.name 作为筛选值', async () => {
    await flushPromises()

    expect(wrapper.vm.roleOptions).toEqual([
      { label: '系统管理员（ROLE_ADMIN）', value: 'ROLE_ADMIN' },
      { label: '部门经理（ROLE_MANAGER）', value: 'ROLE_MANAGER' },
      { label: 'HR_MANAGER（映射待确认）', value: 'HR_MANAGER' }
    ])

    wrapper.vm.filterForm.roleName = 'ROLE_MANAGER'
    await wrapper.vm.$nextTick()
    expect(wrapper.vm.getFilterParams().roleName).toBe('ROLE_MANAGER')
    expect(wrapper.vm.activeFilters.find((filter) => filter.key === 'roleName').label)
      .toBe('角色: 部门经理（ROLE_MANAGER）')
  })

  it('应该支持应用预设筛选条件', async () => {
    const preset = {
      key: 'all-active',
      label: '全部在职人员',
      filter: {
        statuses: ['ACTIVE', 'PROBATION'],
        department: '',
        roleName: '',
        hireDateRange: null,
        keyword: '',
        includeResigned: false
      }
    }

    wrapper.vm.applyPreset(preset)
    
    expect(wrapper.vm.activePreset).toBe('all-active')
    expect(wrapper.vm.filterForm.statuses).toEqual(['ACTIVE', 'PROBATION'])
    expect(wrapper.vm.filterForm.includeResigned).toBe(false)
  })

  it('应该正确处理筛选条件变更', async () => {
    wrapper.vm.activePreset = 'all-active'
    wrapper.vm.filterForm.department = '技术部'
    await wrapper.vm.$nextTick()

    wrapper.vm.handleFilterChange()
    await wrapper.vm.$nextTick()

    expect(wrapper.vm.activePreset).toBe('')
    expect(wrapper.emitted('filter-change')).toBeTruthy()
    expect(wrapper.emitted('filter-change')[0][0]).toMatchObject({ department: '技术部' })
    expect(wrapper.emitted('update:modelValue')).toBeTruthy()
    expect(wrapper.emitted('update:modelValue').at(-1)[0]).toMatchObject({ department: '技术部' })
  })

  it('应该正确重置筛选条件', () => {
    // 先设置一些筛选条件
    wrapper.vm.filterForm.statuses = ['ACTIVE']
    wrapper.vm.filterForm.department = '技术部'
    wrapper.vm.filterForm.keyword = '张三'
    wrapper.vm.activePreset = 'all-active'

    // 执行重置
    wrapper.vm.handleReset()

    // 验证重置结果
    expect(wrapper.vm.activePreset).toBe('')
    expect(wrapper.vm.filterForm.statuses).toEqual([])
    expect(wrapper.vm.filterForm.department).toBe('')
    expect(wrapper.vm.filterForm.keyword).toBe('')
    expect(wrapper.vm.filterForm.includeResigned).toBe(false)
  })

  it('应该正确移除单个筛选条件', () => {
    // 设置筛选条件
    wrapper.vm.filterForm.statuses = ['ACTIVE', 'PROBATION']
    wrapper.vm.filterForm.department = '技术部'
    wrapper.vm.filterForm.keyword = '张三'

    // 移除状态筛选
    wrapper.vm.removeFilter('statuses')
    expect(wrapper.vm.filterForm.statuses).toEqual([])

    // 移除部门筛选
    wrapper.vm.removeFilter('department')
    expect(wrapper.vm.filterForm.department).toBe('')

    // 移除关键词筛选
    wrapper.vm.removeFilter('keyword')
    expect(wrapper.vm.filterForm.keyword).toBe('')
  })

  it('应该正确计算活跃筛选条件', async () => {
    // 直接设置组件的响应式数据
    wrapper.vm.filterForm.statuses = ['ACTIVE', 'PROBATION']
    wrapper.vm.filterForm.department = '技术部'
    wrapper.vm.filterForm.roleName = '项目经理'
    wrapper.vm.filterForm.hireDateRange = ['2023-01-01', '2023-12-31']
    wrapper.vm.filterForm.keyword = '张三'
    wrapper.vm.filterForm.includeResigned = true
    
    await wrapper.vm.$nextTick()

    const activeFilters = wrapper.vm.activeFilters
    expect(activeFilters.length).toBeGreaterThan(0)
    
    const statusFilter = activeFilters.find(f => f.key === 'statuses')
    expect(statusFilter).toBeDefined()
    expect(statusFilter.label).toContain('状态')

    const deptFilter = activeFilters.find(f => f.key === 'department')
    expect(deptFilter).toBeDefined()
    expect(deptFilter.label).toContain('部门: 技术部')
  })

  it('应该正确获取筛选参数', () => {
    wrapper.vm.filterForm = {
      statuses: ['ACTIVE'],
      department: '技术部',
      roleName: '项目经理',
      hireDateRange: ['2023-01-01', '2023-12-31'],
      keyword: '张三',
      includeResigned: false
    }

    const params = wrapper.vm.getFilterParams()
    
    expect(params.statuses).toEqual(['ACTIVE'])
    expect(params.department).toBe('技术部')
    expect(params.roleName).toBe('项目经理')
    expect(params.hireDateFrom).toBe('2023-01-01')
    expect(params.hireDateTo).toBe('2023-12-31')
    expect(params.keyword).toBe('张三')
    expect(params.includeResigned).toBe(false)
  })

  it('应该正确设置筛选参数', () => {
    const params = {
      statuses: ['ACTIVE', 'PROBATION'],
      department: '产品部',
      roleName: '产品经理',
      hireDateFrom: '2023-01-01',
      hireDateTo: '2023-12-31',
      keyword: '李四',
      includeResigned: true
    }

    wrapper.vm.setFilterParams(params)

    expect(wrapper.vm.filterForm.statuses).toEqual(['ACTIVE', 'PROBATION'])
    expect(wrapper.vm.filterForm.department).toBe('产品部')
    expect(wrapper.vm.filterForm.roleName).toBe('产品经理')
    expect(wrapper.vm.filterForm.hireDateRange).toEqual(['2023-01-01', '2023-12-31'])
    expect(wrapper.vm.filterForm.keyword).toBe('李四')
    expect(wrapper.vm.filterForm.includeResigned).toBe(true)
  })
})
