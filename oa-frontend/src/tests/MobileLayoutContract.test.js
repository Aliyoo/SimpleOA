import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'

const readSource = (relativePath) => readFileSync(resolve(process.cwd(), 'src', relativePath), 'utf8')

describe('移动端共享布局契约', () => {
  it('日期批量填写在常规手机使用五列、窄屏使用四列', () => {
    const globalCss = readSource('styles/global.css')
    expect(globalCss).toMatch(/max-width:\s*768px[\s\S]*?repeat\(5,\s*minmax\(0,\s*1fr\)\)/)
    expect(globalCss).toMatch(/max-width:\s*430px[\s\S]*?repeat\(4,\s*minmax\(0,\s*1fr\)\)/)
  })

  it('共享页面操作组件在手机端提供最小触控高度', () => {
    const sources = [
      readSource('components/PageHeader.vue'),
      readSource('components/FilterCard.vue'),
      readSource('components/ActionBar.vue'),
      readSource('components/BaseTable.vue')
    ]

    sources.forEach((source) => {
      expect(source).toContain('@media (max-width: 768px)')
      expect(source).toContain('min-height: 44px')
    })
  })

  it('系统配置在手机端取消固定视口高度并改为单列', () => {
    const source = readSource('views/SystemConfig.vue')
    expect(source).toMatch(/@media \(max-width: 768px\)[\s\S]*?\.category-list\s*{[\s\S]*?height:\s*auto/)
    expect(source).toMatch(/\.system-config-container :deep\(\.el-col\)[\s\S]*?flex:\s*0 0 100%/)
  })

  it('审批页在桌面表格和移动卡片之间保持互斥', () => {
    const approvals = readSource('views/Approvals.vue')
    const mobileCards = readSource('components/MobileApprovalCards.vue')

    expect(approvals).toContain('<MobileApprovalCards')
    expect(approvals).toMatch(/@media \(max-width: 768px\)[\s\S]*?\.desktop-approval-table\s*{[\s\S]*?display:\s*none/)
    expect(mobileCards).toMatch(/\.mobile-approval-cards\s*{\s*display:\s*none/)
    expect(mobileCards).toMatch(/@media \(max-width: 768px\)[\s\S]*?\.mobile-approval-cards\s*{\s*display:\s*block/)
  })

  it('首页在窄屏保持双列指标和单列整宽图表', () => {
    const dashboard = readSource('views/Dashboard.vue')

    expect(dashboard.length).toBeGreaterThan(0)
    expect((dashboard.match(/:xs="12" :sm="12" :md="6" :span="6"/g) || []).length).toBe(4)
    expect(
      (dashboard.match(/class="dashboard-chart-column" :xs="24" :sm="24" :md="12" :span="12"/g) || []).length
    ).toBe(2)
    expect(dashboard).toMatch(/grid-template-columns:\s*repeat\(2, minmax\(0, 1fr\)\)/)
    expect(dashboard).toContain('.month-worktime-column')
  })

  it('首页欢迎语读取当前登录用户，避免显示空称呼', () => {
    const dashboard = readSource('views/Dashboard.vue')

    expect(dashboard).toContain('computed(() => userStore.user || {})')
  })

  it('报销列表筛选在手机端保留完整控件和双列操作', () => {
    const reimbursement = readSource('views/Reimbursement.vue')

    expect(reimbursement).toContain('class="reimbursement-filter-row"')
    expect((reimbursement.match(/class="reimbursement-filter-field" :xs="24"/g) || []).length).toBe(3)
    expect(reimbursement).toContain('class="reimbursement-filter-actions"')
    expect(reimbursement).toMatch(/\.reimbursement-filter-actions :deep\(\.el-button\)[\s\S]*?min-height:\s*44px/)
  })

  it('项目管理在手机端以摘要卡代替横向数据表，并保留完整操作', () => {
    const projects = readSource('views/Projects.vue')

    expect(projects).toContain('class="project-filter-form"')
    expect(projects).toContain('class="desktop-project-table"')
    expect(projects).toContain('class="mobile-project-cards"')
    expect(projects).toMatch(/\.desktop-project-table\s*{\s*display:\s*none/)
    expect(projects).toMatch(/\.mobile-project-cards\s*{\s*display:\s*block/)
    expect(projects).toContain('成员详情')
    expect(projects).toContain('成员历史')
    expect(projects).toContain('删除项目')
    expect(projects).toMatch(/\.mobile-project-card__actions :deep\(\.el-button\)[\s\S]*?min-height:\s*44px/)
  })

  it('视口配置、层级顺序与全局防缩放/单列兜底契约有效', () => {
    const indexHtml = readFileSync(resolve(process.cwd(), 'index.html'), 'utf8')
    const variablesCss = readSource('styles/variables.css')
    const globalCss = readSource('styles/global.css')

    expect(indexHtml).toContain('lang="zh-CN"')
    expect(indexHtml).toContain('viewport-fit=cover')

    const topZ = Number(variablesCss.match(/--oa-z-index-top:\s*(\d+)/)?.[1])
    const backdropZ = Number(variablesCss.match(/--oa-z-index-backdrop:\s*(\d+)/)?.[1])
    const drawerZ = Number(variablesCss.match(/--oa-z-index-drawer:\s*(\d+)/)?.[1])
    expect(backdropZ).toBeGreaterThan(topZ)
    expect(drawerZ).toBeGreaterThan(backdropZ)
    expect(variablesCss).toContain('--oa-border-lighter')

    expect(globalCss).toContain('font-size: max(16px, 1rem)')
    expect(globalCss).toContain('.el-descriptions__table.is-bordered tr')
    expect(globalCss).toContain('.el-date-range-picker__content')
    expect(globalCss).not.toMatch(/\.oa-page-content\s*{\s*margin:\s*var\(--oa-spacing-sm\);\s*padding:\s*var\(--oa-spacing-base\);/)
  })

  it('FileUpload 触屏可见删除按钮，Approvals 预算页签接入移动卡片且无未定义方法', () => {
    const fileUpload = readSource('components/FileUpload.vue')
    const approvals = readSource('views/Approvals.vue')

    expect(fileUpload).toMatch(/@media\s*\(hover:\s*none\),\s*\(max-width:\s*768px\)[\s\S]*?\.file-actions\s*{[\s\S]*?opacity:\s*1/)
    expect(fileUpload).toContain('aria-label="删除附件"')
    expect(fileUpload).toContain('capture="environment"')

    expect(approvals).not.toContain('getStatusType(')
    expect(approvals).toContain('request-type="BUDGET"')
    expect(approvals).toContain('mobile-batch-bar')
  })

  it('仪表盘底部、预算详情、项目报表均补充移动端栅格断点', () => {
    const dashboard = readSource('views/Dashboard.vue')
    const budgetDetail = readSource('views/BudgetDetail.vue')
    const projectReport = readSource('views/reports/ProjectReportDashboard.vue')

    expect(dashboard).toContain('class="dashboard-bottom-column"')
    expect(dashboard).toContain(':xs="24"')
    expect(budgetDetail).toContain(':xs="24"')
    expect(budgetDetail).toContain(':xs="12"')
    expect(projectReport).toContain(':xs="24"')
  })

  it('Phase 3 高频场景具备直审、草稿防丢、吸底栏与半天快捷请假能力', () => {
    const reimbursement = readSource('views/Reimbursement.vue')
    const timeManagement = readSource('views/TimeManagement.vue')
    const leaveManagement = readSource('views/LeaveManagement.vue')
    const approvals = readSource('views/Approvals.vue')

    expect(approvals).toContain('handleDialogApprove')
    expect(approvals).toContain('handleDialogReject')

    expect(reimbursement).toContain('useLocalDraft')
    expect(reimbursement).toContain('mobile-draft-banner')
    expect(reimbursement).toContain('mobile-reimbursement-sticky-bar')
    expect(reimbursement).toContain('inputmode="decimal"')

    expect(timeManagement).toContain('mobile-batch-quick-bar')
    expect(timeManagement).toContain('mobile-batch-sticky-bar')
    expect(timeManagement).toContain('batchGrandTotalHours')

    expect(leaveManagement).toContain('mobile-leave-presets')
    expect(leaveManagement).toContain('mobile-half-day-group')
    expect(leaveManagement).toContain('estimatedLeaveDays')
  })

  it('Phase 4 性能瘦身与 PWA Manifest 契约有效', () => {
    const indexHtml = readFileSync(resolve(process.cwd(), 'index.html'), 'utf8')
    const manifestRaw = readFileSync(resolve(process.cwd(), 'public/manifest.webmanifest'), 'utf8')
    const manifest = JSON.parse(manifestRaw)
    const viteConfig = readFileSync(resolve(process.cwd(), 'vite.config.js'), 'utf8')
    const mainLayout = readSource('layouts/MainLayout.vue')

    expect(indexHtml).toContain('manifest.webmanifest')
    expect(manifest.display).toBe('standalone')
    expect(manifest.lang).toBe('zh-CN')
    expect(Array.isArray(manifest.icons) && manifest.icons.length > 0).toBe(true)

    expect(viteConfig).toContain('manualChunks')
    expect(mainLayout).not.toContain('import * as ElementPlusIconsVue')

    const chartViews = [
      'views/Dashboard.vue',
      'views/TimeManagement.vue',
      'views/LeaveManagement.vue',
      'views/TravelManagement.vue',
      'views/PaymentManagement.vue',
      'views/OutsourcingManagement.vue'
    ]
    chartViews.forEach((file) => {
      expect(readSource(file)).not.toContain("import * as echarts from 'echarts'")
    })

    const previewFiles = [
      'views/ReimbursementDetail.vue',
      'views/ReimbursementForm.vue',
      'components/finance/DetailDialog.vue'
    ]
    previewFiles.forEach((file) => {
      const source = readSource(file)
      expect(source).not.toContain("import mammoth from 'mammoth/mammoth.browser'")
      expect(source).not.toContain("import JSZip from 'jszip'")
      expect(source).not.toContain("import * as XLSX from 'xlsx'")
    })

    expect(readSource('utils/reimbursementImport.js')).not.toContain("from 'xlsx'")
    expect(readSource('views/Reimbursement.vue')).not.toContain("import('echarts/charts')")
  })

  it('OaDateRangePicker 在窄屏 (<=430px) 下纵向堆叠起止输入框并隐藏分隔符', () => {
    const picker = readSource('components/OaDateRangePicker.vue')

    expect(picker).toMatch(
      /@media\s*\(max-width:\s*430px\)[\s\S]*?\.oa-date-range-picker__inputs\s*{[\s\S]*?grid-template-columns:\s*minmax\(0,\s*1fr\)/
    )
    expect(picker).toMatch(
      /@media\s*\(max-width:\s*430px\)[\s\S]*?\.oa-date-range-picker__sep\s*{[\s\S]*?display:\s*none/
    )
  })
})
