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
})
