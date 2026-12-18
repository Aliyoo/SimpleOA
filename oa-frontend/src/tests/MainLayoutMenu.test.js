import { readFileSync } from 'node:fs'
import { resolve } from 'node:path'
import { describe, expect, it } from 'vitest'

const readSource = (relativePath) => readFileSync(resolve(process.cwd(), 'src', relativePath), 'utf8')

const CONFIG_MENU_PATHS = ['/annual-leave-rules', '/leave-balance', '/workday-management', '/holiday-management']

// 提取某个 el-sub-menu 块的模板源码（index 属性定位）
const extractSubMenuBlock = (source, index) => {
  const start = source.indexOf(`<el-sub-menu index="${index}">`)
  if (start === -1) return ''
  const end = source.indexOf('</el-sub-menu>', start)
  return end === -1 ? '' : source.slice(start, end)
}

describe('MainLayout 配置管理菜单分组', () => {
  it('「配置管理」分组存在且按顺序包含 4 个配置菜单', () => {
    const source = readSource('layouts/MainLayout.vue')
    const configBlock = extractSubMenuBlock(source, 'config')

    expect(configBlock).not.toBe('')
    expect(configBlock).toContain('配置管理')
    expect(configBlock).toContain('<SetUp />')

    const positions = CONFIG_MENU_PATHS.map((path) => configBlock.indexOf(`index="${path}"`))
    positions.forEach((pos) => expect(pos).toBeGreaterThan(-1))
    // 子菜单顺序：年假规则配置 → 假期余额管理 → 工作日配置 → 节假日配置
    expect([...positions]).toEqual([...positions].sort((a, b) => a - b))
    expect(configBlock).toContain('工作日配置')
    expect(configBlock).toContain('节假日配置')
  })

  it('OA办公分组不再包含 4 个配置菜单', () => {
    const source = readSource('layouts/MainLayout.vue')
    const oaBlock = extractSubMenuBlock(source, 'oa')

    expect(oaBlock).not.toBe('')
    CONFIG_MENU_PATHS.forEach((path) => {
      expect(oaBlock).not.toContain(`index="${path}"`)
    })
  })

  it('顶级分组顺序为 OA办公 → 项目管理 → 配置管理 → 系统管理', () => {
    const source = readSource('layouts/MainLayout.vue')
    const order = ['oa', 'pm', 'config', 'sys'].map((index) => source.indexOf(`<el-sub-menu index="${index}">`))
    order.forEach((pos) => expect(pos).toBeGreaterThan(-1))
    expect(order).toEqual([...order].sort((a, b) => a - b))
  })

  it('动态菜单图标映射包含 config → SetUp', () => {
    const source = readSource('layouts/MainLayout.vue')
    expect(source).toContain('config: ElementPlusIconsVue.SetUp')
  })

  it('路由 pageTitle 与菜单文案一致，余额管理路由权限收窄为 balance:adjust', () => {
    const router = readSource('router/index.js')
    expect(router).toContain("path: 'workday-management'")
    expect(router).toContain("pageTitle: '工作日配置'")
    expect(router).toContain("pageTitle: '节假日配置'")
    expect(router).toContain("LeaveBalanceManagement: 'balance:adjust'")
    expect(router).not.toContain("LeaveBalanceManagement: 'balance:view'")
  })
})
