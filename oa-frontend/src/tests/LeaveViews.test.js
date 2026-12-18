import { beforeEach, describe, expect, it, vi } from 'vitest'
import { flushPromises, mount } from '@vue/test-utils'
import { ElMessage, ElMessageBox } from 'element-plus'
import LeaveApplication from '../views/LeaveApplication.vue'
import LeaveForm from '../views/LeaveForm.vue'
import LeaveDetail from '../views/LeaveDetail.vue'
import LeaveBalanceManagement from '../views/LeaveBalanceManagement.vue'
import api from '../utils/axios.js'

const { routeState, routerMock } = vi.hoisted(() => ({
  routeState: { params: {} },
  routerMock: {
    push: vi.fn(),
    back: vi.fn()
  }
}))

vi.mock('../utils/axios.js', () => ({
  default: {
    get: vi.fn(),
    post: vi.fn(),
    put: vi.fn(),
    delete: vi.fn()
  }
}))

vi.mock('vue-router', () => ({
  useRoute: () => routeState,
  useRouter: () => routerMock
}))

const createFormStub = (validateImpl) => ({
  props: ['model', 'rules', 'labelWidth'],
  emits: ['submit'],
  methods: {
    validate: validateImpl,
    clearValidate: vi.fn()
  },
  template: '<form @submit.prevent="$emit(\'submit\', $event)"><slot /></form>'
})

const baseStubs = (formValidate = () => Promise.resolve(true)) => ({
  BaseTable: { props: ['data', 'columns'], template: '<div class="base-table-stub" />' },
  'el-form': createFormStub(formValidate),
  'el-form-item': { props: ['label', 'prop'], template: '<div class="form-item"><slot /></div>' },
  'el-select': { props: ['modelValue'], template: '<div><slot /></div>' },
  'el-option': { props: ['label', 'value'], template: '<div>{{ label }}</div>' },
  'el-date-picker': { props: ['modelValue'], template: '<input />' },
  'el-input': { props: ['modelValue'], template: '<input />' },
  'el-input-number': { props: ['modelValue'], template: '<input />' },
  'el-radio-group': { props: ['modelValue'], template: '<div><slot /></div>' },
  'el-radio': { props: ['label'], template: '<label><slot /></label>' },
  'el-button': { props: ['type', 'size', 'loading'], template: '<button @click="$emit(\'click\')"><slot /></button>' },
  'el-alert': { props: ['title', 'type'], template: '<div class="alert">{{ title }}<slot /></div>' },
  'el-skeleton': { template: '<div class="skeleton" />' },
  'el-empty': { props: ['description'], template: '<div class="empty">{{ description }}</div>' },
  'el-descriptions': { template: '<div class="descriptions"><slot /></div>' },
  'el-descriptions-item': { props: ['label'], template: '<div class="desc-item"><span>{{ label }}</span>: <slot /></div>' },
  'el-tag': { props: ['type'], template: '<span class="tag"><slot /></span>' },
  'el-dialog': { props: ['modelValue', 'title'], template: '<div v-if="modelValue"><slot /><slot name="footer" /></div>' },
  'el-icon': { template: '<i><slot /></i>' },
  'el-row': { template: '<div><slot /></div>' },
  'el-col': { template: '<div><slot /></div>' },
  'el-statistic': { props: ['title', 'value'], template: '<div>{{ title }}: {{ value }}</div>' },
  'el-link': { template: '<a><slot /></a>' }
})

beforeEach(() => {
  vi.clearAllMocks()
  routeState.params = {}
  api.get.mockResolvedValue({ data: { content: [], totalElements: 0 } })
  api.post.mockResolvedValue({ data: {} })
  api.put.mockResolvedValue({ data: {} })
})

describe('Leave views integration contracts', () => {
  it('LeaveApplication 不会覆盖 leaveForm 状态并正确执行表单校验、提交与后端报错', async () => {
    const successSpy = vi.spyOn(ElMessage, 'success').mockImplementation(() => {})
    const errorSpy = vi.spyOn(ElMessage, 'error').mockImplementation(() => {})

    // 1. 表单校验失败不提交也不触发 ElMessage.error
    const invalidWrapper = mount(LeaveApplication, {
      global: { stubs: baseStubs(() => Promise.reject(false)) }
    })
    expect(invalidWrapper.vm.leaveForm).toEqual({
      leaveType: '',
      projectId: null,
      startDate: '',
      endDate: '',
      reason: ''
    })
    await invalidWrapper.vm.submitForm()
    expect(api.post).not.toHaveBeenCalled()
    expect(errorSpy).not.toHaveBeenCalled()
    invalidWrapper.unmount()

    // 2. 合法提交 -> POST /api/leave/apply 并重置表单
    const validWrapper = mount(LeaveApplication, {
      global: { stubs: baseStubs(() => Promise.resolve(true)) }
    })
    validWrapper.vm.leaveForm.leaveType = 'ANNUAL_LEAVE'
    validWrapper.vm.leaveForm.projectId = 12
    validWrapper.vm.leaveForm.startDate = '2026-06-01 09:00'
    validWrapper.vm.leaveForm.endDate = '2026-06-02 18:00'
    validWrapper.vm.leaveForm.reason = '年假休整'

    await validWrapper.vm.submitForm()
    expect(api.post).toHaveBeenCalledWith('/api/leave/apply', {
      leaveType: 'ANNUAL_LEAVE',
      projectId: 12,
      startDate: '2026-06-01 09:00',
      endDate: '2026-06-02 18:00',
      reason: '年假休整'
    })
    expect(successSpy).toHaveBeenCalledWith('请假申请提交成功')
    expect(validWrapper.vm.leaveForm.leaveType).toBe('')
    expect(validWrapper.vm.leaveForm.projectId).toBeNull()
    expect(validWrapper.vm.leaveForm.reason).toBe('')

    // 3. 后端返回 error 字段时展示具体错误信息
    api.post.mockRejectedValueOnce({ response: { data: { error: '请假余额不足' } } })
    validWrapper.vm.leaveForm.leaveType = 'ANNUAL_LEAVE'
    validWrapper.vm.leaveForm.startDate = '2026-06-03 09:00'
    validWrapper.vm.leaveForm.endDate = '2026-06-04 18:00'
    validWrapper.vm.leaveForm.reason = '再次申请'

    await validWrapper.vm.submitForm()
    expect(errorSpy).toHaveBeenCalledWith('提交失败：请假余额不足')

    successSpy.mockRestore()
    errorSpy.mockRestore()
    validWrapper.unmount()
  })

  it('LeaveForm 支持创建提交、保存草稿与编辑更新流程', async () => {
    const successSpy = vi.spyOn(ElMessage, 'success').mockImplementation(() => {})
    const errorSpy = vi.spyOn(ElMessage, 'error').mockImplementation(() => {})

    // Element Plus 校验失败会以校验字段对象 reject，不应触发 ElMessage.error
    const invalidFormWrapper = mount(LeaveForm, {
      global: { stubs: baseStubs(() => Promise.reject({ leaveType: [{ message: '请选择请假类型' }] })) }
    })
    await invalidFormWrapper.vm.submit()
    await invalidFormWrapper.vm.saveDraft()
    expect(api.post).not.toHaveBeenCalled()
    expect(errorSpy).not.toHaveBeenCalled()
    invalidFormWrapper.unmount()

    // 创建与保存草稿模式
    const createWrapper = mount(LeaveForm, {
      global: { stubs: baseStubs(() => Promise.resolve(true)) }
    })
    Object.assign(createWrapper.vm.form, {
      leaveType: 'SICK_LEAVE',
      projectId: 18,
      startDate: '2026-07-01 09:00',
      endDate: '2026-07-01 18:00',
      reason: '身体不适'
    })

    await createWrapper.vm.submit()
    expect(api.post).toHaveBeenCalledWith('/api/leave/apply', {
      leaveType: 'SICK_LEAVE',
      projectId: 18,
      startDate: '2026-07-01 09:00',
      endDate: '2026-07-01 18:00',
      reason: '身体不适'
    })
    expect(routerMock.push).toHaveBeenCalledWith({ name: 'LeaveManagement' })

    await createWrapper.vm.saveDraft()
    expect(api.post).toHaveBeenCalledWith('/api/leave/drafts', {
      leaveType: 'SICK_LEAVE',
      projectId: 18,
      startDate: '2026-07-01 09:00',
      endDate: '2026-07-01 18:00',
      reason: '身体不适'
    })
    createWrapper.unmount()

    // 编辑草稿模式
    routeState.params = { id: '5' }
    api.get.mockImplementation(async (url) => {
      if (url === '/api/projects') {
        return { data: [{ id: 18, name: '移动办公' }] }
      }
      return {
        data: [
          {
            id: 5,
            leaveType: 'PERSONAL_LEAVE',
            projectId: 18,
            startDate: '2026-07-05 09:00',
            endDate: '2026-07-05 18:00',
            reason: '家事处理'
          }
        ]
      }
    })

    const editWrapper = mount(LeaveForm, {
      global: { stubs: baseStubs(() => Promise.resolve(true)) }
    })
    await flushPromises()

    expect(editWrapper.vm.form).toEqual({
      leaveType: 'PERSONAL_LEAVE',
      projectId: 18,
      startDate: '2026-07-05 09:00',
      endDate: '2026-07-05 18:00',
      reason: '家事处理'
    })

    editWrapper.vm.form.reason = '修改后的家事原因'
    await editWrapper.vm.submit()
    expect(api.put).toHaveBeenCalledWith('/api/leave/5', {
      leaveType: 'PERSONAL_LEAVE',
      projectId: 18,
      startDate: '2026-07-05 09:00',
      endDate: '2026-07-05 18:00',
      reason: '修改后的家事原因'
    })

    successSpy.mockRestore()
    errorSpy.mockRestore()
    editWrapper.unmount()
  })

  it('LeaveDetail 正确渲染请假信息并支持撤回和提交草稿确认', async () => {
    const confirmSpy = vi.spyOn(ElMessageBox, 'confirm').mockResolvedValue('confirm')
    const successSpy = vi.spyOn(ElMessage, 'success').mockImplementation(() => {})

    // 待审批单 -> 撤回申请
    routeState.params = { id: '5' }
    api.get.mockResolvedValue({
      data: [
        {
          id: 5,
          leaveType: 'ANNUAL_LEAVE',
          projectName: '智慧园区一期',
          startDate: '2026-08-01 09:00',
          endDate: '2026-08-02 18:00',
          leaveDays: 2,
          reason: '旅游休假',
          status: 'PENDING_LEADER_APPROVAL'
        }
      ]
    })

    const pendingWrapper = mount(LeaveDetail, {
      global: { stubs: baseStubs() }
    })
    await flushPromises()

    expect(pendingWrapper.text()).toContain('年假')
    expect(pendingWrapper.text()).toContain('智慧园区一期')
    expect(pendingWrapper.text()).toContain('待领导审批')
    expect(pendingWrapper.text()).toContain('撤回申请')

    await pendingWrapper.vm.cancel()
    expect(confirmSpy).toHaveBeenCalled()
    expect(api.post).toHaveBeenCalledWith('/api/leave/cancel/5')
    pendingWrapper.unmount()

    // 草稿单 -> 提交审批
    api.get.mockResolvedValue({
      data: [
        {
          id: 5,
          leaveType: 'MARRIAGE_LEAVE',
          startDate: '2026-09-01 09:00',
          endDate: '2026-09-03 18:00',
          leaveDays: 3,
          reason: '婚礼',
          status: 'DRAFT'
        }
      ]
    })

    const draftWrapper = mount(LeaveDetail, {
      global: { stubs: baseStubs() }
    })
    await flushPromises()

    expect(draftWrapper.text()).toContain('婚假')
    expect(draftWrapper.text()).toContain('编辑')
    expect(draftWrapper.text()).toContain('提交审批')

    await draftWrapper.vm.submitDraft()
    expect(api.post).toHaveBeenCalledWith('/api/leave/drafts/5/submit')

    confirmSpy.mockRestore()
    successSpy.mockRestore()
    draftWrapper.unmount()
  })

  it('LeaveBalanceManagement 加载余额与初始化状态并传递筛选参数与整数校验规则', async () => {
    const year = new Date().getFullYear()
    api.get.mockImplementation(async (url) => {
      if (url === '/api/leave/balance') {
        return { data: { content: [], totalElements: 0 } }
      }
      if (url === `/api/leave/balance/initialization-status/${year}`) {
        return { data: { totalUsers: 10, initializedUsers: 8, uninitializedUsers: 2 } }
      }
      return { data: {} }
    })

    const wrapper = mount(LeaveBalanceManagement, {
      global: { stubs: baseStubs() }
    })
    await flushPromises()

    expect(api.get).toHaveBeenCalledWith('/api/leave/balance', {
      params: {
        year,
        departmentId: null,
        leaveType: null,
        status: null,
        page: 0,
        size: 10
      }
    })
    expect(api.get).toHaveBeenCalledWith(`/api/leave/balance/initialization-status/${year}`)

    wrapper.vm.queryForm.departmentId = '技术部'
    wrapper.vm.queryForm.status = 'warning'
    wrapper.vm.queryData()
    await flushPromises()

    expect(api.get).toHaveBeenCalledWith('/api/leave/balance', {
      params: expect.objectContaining({
        departmentId: '技术部',
        status: 'warning',
        page: 0
      })
    })

    expect(wrapper.vm.adjustRules.adjustmentDays).toEqual([
      { required: true, message: '请输入调整天数', trigger: 'blur' },
      { type: 'number', required: true, min: 1, max: 30, message: '调整天数应在1-30个整数天之间', trigger: 'blur' }
    ])
    expect(wrapper.vm.getLeaveTypeName('OTHER')).toBe('其他')

    wrapper.unmount()
  })
})
