# UX Contract

## Product context

- Audience: 企业内部员工、审批人和管理人员。
- Primary jobs: 提交办公申请、查询个人事项、处理审批、维护管理数据。
- Active locales: 简体中文。
- Accessibility target: WCAG 2.2 AA 基线。

## Business-context sources

| Domain / scope | Authoritative source            | Source type | Reviewed date |
| -------------- | ------------------------------- | ----------- | ------------- |
| 功能范围       | `../OA需求记录-20260420.txt`    | 需求记录    | 2026-08-30    |
| 已确认业务处理 | `../OA需求澄清清单-20260420.md` | 需求澄清    | 2026-08-30    |
| 权限与菜单     | `src/stores/user.js`            | 运行时实现  | 2026-08-30    |

## Visual contract

- Project `DESIGN.md`: `DESIGN.md`
- Token ownership model: existing runtime canonical。
- Runtime design-system/token source: `src/styles/variables.css`。
- Mapping/export/adapters: `DESIGN.md` 记录语义变量到运行时变量的映射。
- Supported themes: `theme-light`、`theme-dark` 与跟随系统。

## Canonical UI Map

| Capability     | Canonical owner               | Source of truth     | Allowed variants                   | Verification         |
| -------------- | ----------------------------- | ------------------- | ---------------------------------- | -------------------- |
| Navigation     | `layouts/MainLayout.vue`      | 路由与用户菜单      | 桌面侧栏 / 移动抽屉 + 底部快捷入口 | 窄屏键盘与路由跳转   |
| Table          | `components/BaseTable.vue`    | Element Plus 表格   | 宽表横滑                           | 窄屏横滑与固定操作列 |
| Select/Listbox | Element Plus `el-select`      | Element Plus        | 已有组件变体                       | 键盘与弹层           |
| Date           | Element Plus `el-date-picker` | Element Plus 中文包 | 现有日期组件                       | 手机视口与键盘       |
| Toast          | Element Plus `ElMessage`      | 既有调用            | success / warning / error          | 提交与失败路径       |
| Dialog         | Element Plus `el-dialog`      | 既有调用            | 窄屏受限宽高                       | 窄屏、Escape 和滚动  |

## Navigation and responsive behavior

- 桌面（>768px）：侧栏、顶部栏和内容滚动维持当前行为。
- 手机（≤768px）：侧栏为带遮罩的左侧抽屉；路由变更与宽屏恢复时关闭抽屉；底部快捷入口只服务高频路由，完整导航仍在抽屉内。项目经理默认“首页、项目工时、报销、审批、我的”；软件侧/硬件侧领导默认“首页、审批、我的”；其他用户默认“首页、工时、报销、我的”。运行时仍以服务端菜单权限过滤，无权入口不显示。
- 宽表：允许表格容器横向滚动，不删除字段；表单、筛选、页面工具栏纵向重排。
- 触控：底部导航、菜单触发器、共享页面标题操作、筛选操作、表格工具栏和表单操作栏保持最小 44px 操作高度；多按钮在窄屏允许两列或换行，不以缩小文字换取单行布局。
- 低频管理页：继续使用共享宽表横滑方案；共享页面标题、筛选卡、操作栏、表格工具栏、表单分区和标签页统一在 ≤768px 重排。系统配置的分类导航与配置正文改为上下单列，分类列表使用有界内部滚动，不继承桌面固定视口高度。
- 审批：手机使用审批卡片呈现状态、关键字段与单条操作；待审批项可勾选并保留批量通过/拒绝能力，桌面继续使用多列数据表。
- 工时批量填写：手机按项目折叠呈现，默认仅展开首个项目；项目独立展开/收起，常规手机每行 5 个日期输入，≤430px 每行 4 个，保留一键填写、校验和项目合计；桌面继续使用矩阵表格。
- 项目工时：手机按“项目 → 成员 → 日期”卡片填报，项目默认仅展开首项并可独立折叠；常规手机每行 5 个日期输入，≤430px 每行 4 个，每个日期均可直接输入并保留一键填写、日历填写和项目提交；桌面继续使用矩阵表格。
- 工时记录：手机使用项目、日期、类型、工时和状态卡片呈现记录，并保留审批、删除、详情与分页操作；桌面继续使用数据表。
- 报销明细：手机按单条费用卡片编辑日期、类别、说明、预算、金额、替票和备注，不依赖横向滚动；桌面继续使用明细表格。
- 报销记录：手机按状态、项目、金额和操作卡片呈现历史记录，并保留查看、编辑、提交、复制、删除和分页；桌面继续使用数据表。
- 报销列表筛选：手机将状态、日期范围和标题关键词按完整控件纵向排列，重置与查询保持两列操作区；不得压缩为仅图标或截断占位文字。
- 项目管理：桌面保留项目数据表；手机将每个项目呈现为状态、经理、成员和项目周期摘要卡，并完整保留编辑、成员详情、成员历史与管理员删除操作。筛选项采用标签在上、全宽控件的单列布局，查询与重置保持两列操作区。
- 报销详情：手机使用全宽受限高度弹窗、单列摘要和费用明细卡片；附件预览保持可滚动，桌面继续使用双列摘要和表格。
- 首页：手机以高频操作、核心指标、今日/周/月工时为首屏信息；快捷操作保持 44px 最小高度，核心指标采用紧凑双列，今日/本周工时并列、本月工时独占一行；趋势与分布图表在 992px 以下均为单列整宽并缩短高度，桌面双图布局不受影响。

## Overlays and feedback

- 层级：内容 < 移动导航（400） < 遮罩（500） < 抽屉（700） < Element Plus 消息。
- 窄屏弹窗：`calc(100% - 24px)` 宽，正文内部滚动；不使用浏览器原生确认框。

## Migration status

- Canonical primitives and owners: CSS 变量（视觉）、`MainLayout.vue`（导航）、`BaseTable.vue`（表格）、Element Plus（表单/弹层/反馈）。
- Current risk-prioritized slices: 移动框架、全局表单/表格适配，以及工时、请假、出差、报销、审批和个人资料的页面级内容布局；后续以项目、预算与系统管理页为低频管理切片逐步迁移。

## Verification

- Required static commands: `npm run test:run`、`npm run build`、前端设计审计。
- Browser matrix: 375px、390px、768px，以及桌面基线；亮/暗主题。
- Canonical sibling flow: 当前登录、审批、报销与个人资料页面。
