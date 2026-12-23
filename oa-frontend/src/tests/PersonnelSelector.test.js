import { describe, it, expect, vi, beforeEach } from 'vitest'
import { mount, flushPromises } from '@vue/test-utils'
import PersonnelSelector from '../components/PersonnelSelector.vue'
import { ElSelect, ElOption, ElInput, ElTag, ElButton } from 'element-plus'

// Mock axios
vi.mock('../utils/axios.js', () => ({
  default: {
    get: vi.fn(() => Promise.resolve({
      data: [
        {
          id: 1,
          username: 'user1',
          realName: '张三',
          employeeNumber: 'EMP001',
          department: '技术部',
          personnelStatus: 'ACTIVE'
        },
        {
          id: 2,
          username: 'user2',
          realName: '李四',
          employeeNumber: 'EMP002',
          department: '产品部',
          personnelStatus: 'PROBATION'
        },
        {
          id: 3,
          username: 'user3',
          realName: '王五',
          employeeNumber: 'EMP003',
          department: '技术部',
          personnelStatus: 'RESIGNED'
        }
      ]
    }))
  }
}))

describe('PersonnelSelector', () => {
  let wrapper

  beforeEach(() => {
    wrapper = mount(PersonnelSelector, {
      global: {
        components: {
          ElSelect,
          ElOption,
          ElInput,
          ElTag,
          ElButton
        }
      }
    })
  })

  it('应该正确渲染组件', () => {
    expect(wrapper.exists()).toBe(true)
    expect(wrapper.find('.personnel-selector').exists()).toBe(true)
  })

  it('应该显示搜索框', () => {
    expect(wrapper.find('.search-input').exists()).toBe(true)
  })

  it('应该显示状态筛选器', () => {
    expect(wrapper.find('.status-filter').exists()).toBe(true)
  })

  it('应该支持单选模式', async () => {
    await wrapper.setProps({ multiple: false })
    expect(wrapper.vm.multiple).toBe(false)
  })

  it('应该支持多选模式', async () => {
    await wrapper.setProps({ multiple: true })
    expect(wrapper.vm.multiple).toBe(true)
  })

  it('应该正确格式化用户标签', () => {
    const user = {
      id: 1,
      realName: '张三',
      employeeNumber: 'EMP001',
      department: '技术部'
    }
    
    const label = wrapper.vm.formatUserLabel(user)
    expect(label).toBe('张三 (EMP001) - 技术部')
  })

  it('应该正确获取状态显示名称', () => {
    expect(wrapper.vm.getStatusDisplayName('ACTIVE')).toBe('在职')
    expect(wrapper.vm.getStatusDisplayName('PROBATION')).toBe('试用期')
    expect(wrapper.vm.getStatusDisplayName('SUSPENDED')).toBe('停职')
    expect(wrapper.vm.getStatusDisplayName('RESIGNED')).toBe('离职')
  })

  it('应该正确获取状态标签类型', () => {
    expect(wrapper.vm.getStatusTagType('ACTIVE')).toBe('success')
    expect(wrapper.vm.getStatusTagType('PROBATION')).toBe('warning')
    expect(wrapper.vm.getStatusTagType('SUSPENDED')).toBe('danger')
    expect(wrapper.vm.getStatusTagType('RESIGNED')).toBe('info')
  })

  it('应该支持清空选择', async () => {
    await wrapper.setProps({ multiple: true, modelValue: [1, 2] })
    wrapper.vm.clearSelection()
    expect(wrapper.vm.selectedValue).toEqual([])
  })

  it('应该支持移除单个用户', async () => {
    await wrapper.setProps({ multiple: true, modelValue: [1, 2] })
    wrapper.vm.removeUser(1)
    expect(wrapper.vm.selectedValue).toEqual([2])
  })

  it('禁用时不提供已选成员删除入口', async () => {
    await wrapper.setProps({
      multiple: true,
      modelValue: [1, 2],
      showSelectedInfo: true,
      disabled: true
    })
    await flushPromises()

    expect(wrapper.findAll('.selected-user-tag .el-tag__close')).toHaveLength(0)
    expect(wrapper.find('.selected-header .el-button').exists()).toBe(false)

    wrapper.vm.removeUser(1)
    expect(wrapper.vm.selectedValue).toEqual([1, 2])
  })
})