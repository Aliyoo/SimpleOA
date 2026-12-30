import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import BaseTable from '../components/BaseTable.vue'

const originalMatchMedia = window.matchMedia

const setMobileMedia = (isMobile) => {
  window.matchMedia = vi.fn().mockImplementation((query) => ({
    matches: query === '(max-width: 768px)' ? isMobile : false,
    media: query,
    onchange: null,
    addEventListener: vi.fn(),
    removeEventListener: vi.fn(),
    addListener: vi.fn(),
    removeListener: vi.fn(),
    dispatchEvent: vi.fn()
  }))
}

const sampleColumns = [
  { prop: 'name', label: '项目名称' },
  { prop: 'status', label: '状态', slot: 'status' },
  { prop: 'manager.name', label: '负责人' },
  { prop: 'amount', label: '金额', formatter: (_row, _col, val) => `¥${val}` },
  { prop: 'action', label: '操作', slot: 'action' }
]

const sampleData = [
  { id: 1, name: '移动办公升级', status: 'ACTIVE', manager: { name: '张三' }, amount: 5000 },
  { id: 2, name: '财务回款治理', status: 'DONE', manager: { name: '李四' }, amount: 8000 }
]

const mountBaseTable = (props = {}, slots = {}) =>
  mount(BaseTable, {
    props: {
      data: sampleData,
      columns: sampleColumns,
      showPagination: true,
      total: 2,
      ...props
    },
    slots: {
      status: ({ value }) => `状态:${value}`,
      action: ({ row }) => `操作:${row.id}`,
      ...slots
    },
    global: {
      stubs: {
        'el-table': { template: '<div class="el-table-stub"><slot /></div>' },
        'el-table-column': { template: '<div class="el-table-column-stub" />' },
        'el-checkbox': {
          props: ['modelValue', 'disabled'],
          emits: ['change'],
          template:
            '<input class="mobile-checkbox" type="checkbox" :checked="modelValue" :disabled="disabled" @change="$emit(\'change\', $event.target.checked)" />'
        },
        'el-pagination': {
          props: ['layout', 'small', 'total'],
          template: '<div class="el-pagination-stub" :data-layout="layout" :data-small="String(small)" />'
        },
        'el-empty': {
          props: ['description'],
          template: '<div class="el-empty-stub">{{ description }}</div>'
        },
        'el-button': {
          template: '<button @click="$emit(\'click\')"><slot /></button>'
        },
        'el-dialog': { template: '<div />' },
        'el-checkbox-group': { template: '<div><slot /></div>' }
      },
      directives: { loading: {} }
    }
  })

describe('BaseTable 移动端自动卡片模式', () => {
  afterEach(() => {
    window.matchMedia = originalMatchMedia
  })

  it('桌面视口下继续渲染 el-table 且不渲染移动卡片', () => {
    setMobileMedia(false)
    const wrapper = mountBaseTable()
    expect(wrapper.find('.el-table-stub').exists()).toBe(true)
    expect(wrapper.find('.base-table-mobile-cards').exists()).toBe(false)
    expect(wrapper.find('.el-pagination-stub').attributes('data-layout')).toContain('sizes')
  })

  it('移动端自动渲染卡片列表，识别主标题、状态、自定义 slot、formatter 与内联操作列', () => {
    setMobileMedia(true)
    const wrapper = mountBaseTable()

    expect(wrapper.find('.el-table-stub').exists()).toBe(false)
    const cards = wrapper.findAll('.base-table-mobile-card')
    expect(cards).toHaveLength(2)

    expect(cards[0].find('.base-table-mobile-card__title').text()).toBe('移动办公升级')
    expect(cards[0].find('.base-table-mobile-card__status').text()).toBe('状态:ACTIVE')
    expect(cards[0].find('.base-table-mobile-card__details').text()).toContain('负责人')
    expect(cards[0].find('.base-table-mobile-card__details').text()).toContain('张三')
    expect(cards[0].find('.base-table-mobile-card__details').text()).toContain('¥5000')
    expect(cards[0].find('.base-table-mobile-card__actions').text()).toContain('操作:1')

    expect(wrapper.find('.el-pagination-stub').attributes('data-layout')).toBe('prev, pager, next')
    expect(wrapper.find('.el-pagination-stub').attributes('data-small')).toBe('true')
  })

  it('移动端支持多选、selectable 限制及 clearSelection 暴露方法', async () => {
    setMobileMedia(true)
    const wrapper = mountBaseTable({
      showSelection: true,
      selectable: (row) => row.id === 1
    })

    const checkboxes = wrapper.findAll('.mobile-checkbox')
    expect(checkboxes).toHaveLength(2)
    expect(checkboxes[0].attributes('disabled')).toBeUndefined()
    expect(checkboxes[1].attributes('disabled')).toBeDefined()

    await checkboxes[0].setValue(true)
    expect(wrapper.emitted('selection-change').at(-1)[0]).toEqual([sampleData[0]])

    wrapper.vm.clearSelection()
    expect(wrapper.emitted('selection-change').at(-1)[0]).toEqual([])
  })

  it('移动端空数据时渲染空状态提示', () => {
    setMobileMedia(true)
    const wrapper = mountBaseTable({ data: [], emptyText: '暂无记录' })
    expect(wrapper.find('.el-empty-stub').text()).toBe('暂无记录')
  })
})
