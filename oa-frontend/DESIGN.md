---
version: alpha
name: 'SimpleOA'
description: '面向企业员工与管理人员的高密度办公系统，在桌面与手机上保持同一套清晰、克制的工作流。'
colors:
  primary: '#409EFF'
  success: '#67C23A'
  warning: '#E6A23C'
  danger: '#F56C6C'
  page: '#F5F7FA'
  surface: '#FFFFFF'
  text-primary: '#303133'
  text-secondary: '#909399'
  border: '#E4E7ED'
typography:
  sans:
    fontFamily: 'PingFang SC, Microsoft YaHei, Arial, sans-serif'
  mono:
    fontFamily: 'ui-monospace, SFMono-Regular, Menlo, monospace'
rounded:
  DEFAULT: '6px'
  sm: '4px'
  md: '8px'
  lg: '12px'
spacing:
  xs: '4px'
  sm: '8px'
  base: '16px'
  lg: '24px'
components:
  button: {}
  card: {}
  dialog: {}
  table: {}
  input: {}
---

# SimpleOA Design System

## Overview

### Creative North Star

界面以企业工作台为参照：信息密度服务于办事效率，手机端通过抽屉菜单、底部快捷入口和完整标签降低误操作，不将桌面表格简单缩小。

### Product context and register

- **Audience and primary job:** 员工提交工时、请假、出差和报销；管理人员处理审批与管理数据。
- **Target market(s) and evidence:** 中国企业内部办公场景；当前界面与 Element Plus 组件库均使用中文。
- **Locale(s) and language policy:** 简体中文，日期与数字由现有 Element Plus 中文包呈现。
- **Usage scene:** 电脑完成管理和批量维护；手机完成查看、提交与审批等碎片化高频操作。
- **Register:** 功能型企业产品。手机导航是唯一的表达性变化，其余界面保持克制。
- **Token ownership/runtime mapping:** 既有 CSS 变量为唯一运行时来源（`src/styles/variables.css`）；本文件镜像已接受的值，不生成 CSS。

## Colors

`primary` 对应 `--oa-primary-color`；状态色对应既有 `--oa-success-color`、`--oa-warning-color`、`--oa-danger-color`。页面、表面、文字和边框均来自 `variables.css`，暗色主题只通过语义变量重映射。

## Typography

正文使用 `sans` 字体栈。手机端不小于 14px 的正文与输入文字；紧凑的底部导航标签可为 11px，但必须与图标和当前态共同表达状态。

## Layout

桌面保留 200px 侧栏和 1200px 内容基线。≤768px 时取消页面最小宽度，侧栏变为左侧模态抽屉，主内容保留底部导航安全空间；表格可横滑，表单与筛选条件纵向排列，页面标题、共享操作栏与分区标题允许换行，主要触控操作保持至少 44px 高，弹窗限制在可视区域内。

## Elevation & Depth

常规卡片使用浅边框和轻阴影。手机抽屉的遮罩与抽屉使用语义层级变量，不使用任意高 z-index。

## Shapes

输入、按钮采用 6px 圆角；卡片 8px；弹窗 12px。移动底部导航保持小圆角的当前态底色，不使用胶囊式大面积装饰。

## Components

### Foundational visual states

所有可点击的移动导航与菜单按钮都具有标签、当前态与键盘焦点。禁用、加载、校验和错误状态继续使用 Element Plus 的既有状态模型。

### Navigation and data display

移动端左侧抽屉提供完整菜单，底部固定入口仅用于首页、工时、审批和个人资料的高频跳转；它不替代权限菜单。宽表格保留横向滚动，避免静默隐藏字段。

### Dashboard density

首页先展示快捷办事和核心数字：窄屏核心指标使用两列，今日与本周工时并列、本月工时独占整行。需要读取坐标、图例或趋势的图表不与其他图表并排，992px 以下保持单列整宽，避免为了信息密度压缩图表可读性。

### Forms and overlays

手机端内联筛选改为纵向，输入控件占满可用宽度。弹窗宽度与高度受视觉视口约束，正文内部滚动，避免键盘或窄屏使操作不可达。

## Do's and Don'ts

- **Do:** 复用 `variables.css` 语义变量和 Element Plus 组件。
- **Do:** 在移动端保留菜单文字、操作标签和完整业务能力。
- **Don't:** 通过缩小到不可触控的图标或隐藏数据列来“适配”手机。
- **Don't:** 为单个页面复制新的颜色、断点或层级体系。
