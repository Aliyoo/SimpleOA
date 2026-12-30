import { afterEach, describe, expect, it, vi } from 'vitest'
import { mount } from '@vue/test-utils'
import OaDateRangePicker from '../components/OaDateRangePicker.vue'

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

const ElDatePickerStub = {
  name: 'ElDatePicker',
  props: ['modelValue', 'type', 'placeholder', 'format', 'valueFormat'],
  emits: ['update:modelValue'],
  template:
    '<input class="el-date-picker-stub" :data-type="type" :value="Array.isArray(modelValue) ? modelValue.join(\'~\') : (modelValue || \'\')" @input="$emit(\'update:modelValue\', $event.target.value)" />'
}

describe('OaDateRangePicker', () => {
  afterEach(() => {
    window.matchMedia = originalMatchMedia
  })

  it('桌面端透传为单个 daterange el-date-picker', () => {
    setMobileMedia(false)
    const wrapper = mount(OaDateRangePicker, {
      props: { modelValue: ['2026-12-01', '2026-12-10'], type: 'daterange' },
      global: { stubs: { 'el-date-picker': ElDatePickerStub } }
    })

    const pickers = wrapper.findAll('.el-date-picker-stub')
    expect(pickers).toHaveLength(1)
    expect(pickers[0].attributes('data-type')).toBe('daterange')
    expect(wrapper.find('.oa-date-range-picker__shortcuts').exists()).toBe(false)
  })

  it('移动端拆分为两个单日期选择器并自动修正起止顺序', async () => {
    setMobileMedia(true)
    const wrapper = mount(OaDateRangePicker, {
      props: { modelValue: ['2026-12-10', '2026-12-20'], type: 'daterange' },
      global: { stubs: { 'el-date-picker': ElDatePickerStub } }
    })

    const pickers = wrapper.findAll('.el-date-picker-stub')
    expect(pickers).toHaveLength(2)
    expect(pickers[0].attributes('data-type')).toBe('date')
    expect(pickers[1].attributes('data-type')).toBe('date')

    await pickers[1].setValue('2026-12-05')
    expect(wrapper.emitted('update:modelValue')[0][0]).toEqual(['2026-12-05', '2026-12-10'])
    expect(wrapper.emitted('change')[0][0]).toEqual(['2026-12-05', '2026-12-10'])
  })

  it('移动端支持快捷胶囊选择并适配 monthrange', async () => {
    setMobileMedia(true)
    const wrapper = mount(OaDateRangePicker, {
      props: { modelValue: null, type: 'monthrange' },
      global: { stubs: { 'el-date-picker': ElDatePickerStub } }
    })

    const pickers = wrapper.findAll('.el-date-picker-stub')
    expect(pickers[0].attributes('data-type')).toBe('month')

    const chips = wrapper.findAll('.oa-date-range-picker__chip')
    expect(chips.map((c) => c.text())).toEqual(['近3月', '近6月', '今年'])

    await chips[0].trigger('click')
    const emitted = wrapper.emitted('update:modelValue')[0][0]
    expect(emitted).toHaveLength(2)
    expect(emitted[0]).toMatch(/^\d{4}-\d{2}$/)
    expect(emitted[1]).toMatch(/^\d{4}-\d{2}$/)
  })
})
