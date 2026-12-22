# Simple OA 前端

企业内部 OA 系统前端，基于 Vue 3 + Vite + Element Plus 的单页应用（SPA），覆盖 40+ 业务页面与 51 条路由。

## 主要功能

### OA 管理
- **工时管理**：员工工时填报、项目经理工时管理与统计、批量操作
- **考勤管理**：请假申请、休假管理、年假规则配置、假期余额、节假日与工作日历
- **出差管理**：出差申请与审批流程
- **报销管理**：报销申请（含出差时间段、多附件）、多级审批、财务审核、移动端审批卡片

### 项目管理
- **项目信息**：项目创建/编辑/详情、结项（CLOSED）状态流转
- **任务管理**：任务分配、跟踪与状态更新
- **外包管理**：外包项目、分包商与进度
- **资金管理**：回款计划与收款、付款管理
- **预算管理**：预算编制、费用管理、预算统计与预警
- **绩效管理**：绩效考核与奖金分配
- **项目报表**：项目统计仪表盘（`views/reports/`）

### 企业管理
- **通知公告**：通知发布、详情与查阅
- **审批中心**：统一审批流处理
- **日历视图**：FullCalendar 全日历事件视图
- **模块集成**：跨模块联动入口

### 系统管理
- 用户管理、角色管理、权限管理、日志管理
- 系统配置、工作日/节假日管理、个人中心

## 技术栈

| 领域 | 技术 | 版本 |
|------|------|------|
| 核心框架 | Vue | 3.3+ |
| 构建工具 | Vite | 4.5+ |
| UI 组件 | Element Plus + @element-plus/icons-vue | 2.4+ |
| 状态管理 | Pinia | 2.1+ |
| 路由 | Vue Router | 4.2+ |
| HTTP | Axios（封装实例见 `utils/axios.js`） | 1.6+ |
| 图表 | ECharts | 5.6+ |
| 日历 | FullCalendar | 6.1+ |
| 文件处理 | xlsx / mammoth / jszip（Excel、Word、压缩包） | - |
| 样式 | Sass + Tailwind CSS 4 + 模块化 CSS | - |
| 规范 | ESLint + Prettier | - |
| 测试 | Vitest + Vue Test Utils + happy-dom | - |
| 包管理 | **pnpm**（锁定文件 `pnpm-lock.yaml`） | - |

## 快速启动

### 环境要求

- Node.js 18+（推荐 20+）
- pnpm 8+（`npm install -g pnpm`）
- 后端服务运行于 `http://localhost:8989`

### 安装与开发

```bash
pnpm install
pnpm dev          # http://localhost:3000
```

### 构建与预览

```bash
pnpm build        # 产物输出到 dist/
pnpm preview      # 本地预览生产构建
```

## 配置说明

### 环境变量文件

- `.env` — 全环境默认
- `.env.development` — 开发环境
- `.env.production` — 生产环境
- `.env*.local` — 个人本地覆盖（gitignored）

代码实际读取的变量（见 `src/utils/axios.js`、`vite.config.js`）：

| 变量 | 说明 | 默认 |
|------|------|------|
| `VITE_API_BASE_URL` | API 基础路径（接口路径自身已含 `/api` 前缀） | `/` |
| `VITE_API_TIMEOUT` | 请求超时（毫秒） | `300000`（5 分钟） |
| `VITE_DEV_PROXY_TARGET` | 开发代理目标后端 | `http://127.0.0.1:8989` |
| `VITE_DEV_SERVER_PORT` | 开发服务器端口 | `3000` |
| `VITE_USE_MOCK` | Mock 开关 | `false` |

特殊行为：开发环境下若通过局域网 IP（非 localhost）访问 dev server，axios 会自动按当前主机名推导后端地址，便于手机/他机调试。

### 开发代理

`vite.config.js` 将 `/api`、`/uploads` 代理至 `VITE_DEV_PROXY_TARGET`（默认本地后端）。指向局域网后端示例：

```bash
VITE_DEV_PROXY_TARGET=http://192.168.x.x:8989 pnpm dev
```

## 项目结构

```
oa-frontend/
├── src/
│   ├── views/            # 页面视图（40+，含 reports/ 报表）
│   ├── components/       # 公共组件（BaseTable、FilterCard、PersonnelSelector、
│   │   │                 #   FileUpload、MobileApprovalCards 等，含 finance/ 财务组件）
│   │   └── index.js      # 组件统一出口
│   ├── layouts/          # MainLayout 主布局
│   ├── router/           # 路由与权限映射（51 条路由）
│   ├── stores/           # Pinia（user store：认证、权限、菜单）
│   ├── composables/      # useTheme、useMobileDisclosure
│   ├── directives/       # v-permission 权限指令、v-throttle
│   ├── utils/            # axios 封装与工具函数
│   ├── styles/           # variables/global/components/animations 模块化 CSS
│   ├── tests/            # Vitest 测试（8 个测试文件）
│   ├── assets/           # 静态资源
│   ├── examples/         # 组件用法示例
│   ├── App.vue
│   └── main.js
├── design/               # UI 设计稿（stitch 导出的 html+png）
├── public/
├── index.html
├── vite.config.js
├── .env  .env.development  .env.production
├── .eslintrc.cjs  .prettierrc
└── package.json  pnpm-lock.yaml
```

## 测试与规范

```bash
pnpm test           # Vitest 监听模式
pnpm test:run       # 单次运行（CI）
pnpm test:ui        # UI 模式
pnpm lint           # ESLint 检查并自动修复
pnpm format         # Prettier 格式化
```

提交前请确保 `pnpm lint` 与 `pnpm test:run` 通过。格式化约定：行宽 120、单引号、2 空格缩进。

## 权限系统

- **路由级**：`router/index.js` 中 `meta.requiresAuth` + `routePermissionMap` 权限映射
- **元素级**：`v-permission` 自定义指令控制按钮/区域显隐
- **状态**：`stores/user.js` 集中管理 token、用户信息、权限点与动态菜单
- **认证通道**：HttpOnly Cookie 为主，跨域场景回退 Authorization 头（`withCredentials: true`）；401/403 自动跳转登录

## 部署

```bash
pnpm build
```

Nginx 同源部署示例：

```nginx
server {
    listen 80;
    server_name your-domain.example.com;
    root /path/to/dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api {
        proxy_pass http://127.0.0.1:8989;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }

    location /uploads {
        proxy_pass http://127.0.0.1:8989;
    }
}
```

同源部署无需任何 CORS 配置，Cookie 认证天然可用。

## 相关文档

- 后端服务：[../oa-backend](../oa-backend)
- 设计约定：[DESIGN.md](DESIGN.md)、[UX-CONTRACT.md](UX-CONTRACT.md)
- 组件文档：[src/components/README.md](src/components/README.md)

## 许可证

本项目仅供内部使用。
