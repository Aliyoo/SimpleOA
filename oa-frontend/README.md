# OA系统前端

企业内部管理系统的前端应用，基于 Vue 3 + Vite + Element Plus 构建的现代化单页面应用。

## ✨ 主要功能

本系统包含以下核心模块：

### OA管理
- **工时管理**: 员工工时记录、项目经理工时管理与统计
- **考勤管理**: 请假申请、休假管理、年假规则配置、假期余额管理
- **出差管理**: 出差申请与审批流程
- **报销管理**: 报销申请、财务审核、明细查询

### 项目管理
- **项目信息**: 项目创建、编辑、查看与详情管理
- **任务管理**: 任务分配、跟踪与状态更新
- **分包管理**: 外包项目与分包商管理
- **回款付款**: 付款记录与财务管理
- **预算管理**: 预算编制、费用管理与统计分析
- **奖金管理**: 绩效考核与奖金分配

### 企业管理
- **通知公告**: 系统通知与公告发布
- **日历视图**: 全日历事件管理与视图
- **审批中心**: 统一审批流程管理

### 系统管理
- **用户管理**: 用户信息维护与管理
- **角色管理**: 角色配置与权限分配
- **权限管理**: 系统权限点配置
- **日志管理**: 操作日志查询与审计
- **系统配置**: 系统参数配置
- **工作日管理**: 工作日历配置
- **节假日管理**: 节假日设置与管理
- **个人中心**: 个人信息与偏好设置

## 🛠️ 技术栈

| 领域 | 技术栈 |
|:---|:---|
| **核心框架** | Vue 3.3+ |
| **构建工具** | Vite 4.5+ |
| **UI组件** | Element Plus 2.4+ |
| **状态管理** | Pinia 2.1+ |
| **路由管理** | Vue Router 4.2+ |
| **HTTP客户端** | Axios 1.6+ |
| **图表可视化** | ECharts 5.6+ |
| **日历组件** | FullCalendar 6.1+ |
| **代码规范** | ESLint + Prettier |
| **测试框架** | Vitest + Vue Test Utils |

## 🚀 快速启动

### 环境要求

- **Node.js**: 20.x 或更高版本
- **npm**: 7.x 或更高版本
- **后端服务**: 需要配合后端API服务（默认运行在 `http://localhost:8989`）

### 安装依赖

```bash
npm install
```

### 开发模式

```bash
npm run dev
```

应用将启动在 `http://localhost:3000`

### 生产构建

```bash
npm run build
```

构建产物将输出到 `dist` 目录

### 预览构建

```bash
npm run preview
```

## 🔧 配置说明

### 环境变量

项目包含以下环境配置文件：

- `.env` - 默认环境配置
- `.env.development` - 开发环境配置
- `.env.production` - 生产环境配置

主要配置项：

```bash
# API基础URL
VITE_API_BASE_URL=http://localhost:8989

# 开发服务器配置
VITE_DEV_SERVER_PORT=3000

# Mock数据开关
VITE_USE_MOCK=true

# API超时时间（毫秒）
VITE_API_TIMEOUT=300000
```

### API代理配置

开发环境下，Vite配置了以下代理规则（`vite.config.js`）：

```javascript
proxy: {
  '/api': {
    target: 'http://localhost:8989',
    changeOrigin: true
  },
  '/uploads': {
    target: 'http://localhost:8989',
    changeOrigin: true
  }
}
```

## 📁 项目结构

```
oa-fronted/
├── src/
│   ├── assets/           # 静态资源
│   ├── components/       # 公共组件
│   │   └── finance/      # 财务相关组件
│   ├── composables/      # 组合式函数
│   ├── directives/       # 自定义指令
│   ├── layouts/          # 布局组件
│   ├── router/           # 路由配置
│   ├── stores/           # Pinia状态管理
│   ├── styles/           # 全局样式
│   ├── tests/            # 单元测试
│   ├── utils/            # 工具函数
│   ├── views/            # 页面组件
│   ├── App.vue           # 根组件
│   └── main.js           # 入口文件
├── .env                  # 环境变量
├── .eslintrc.cjs         # ESLint配置
├── .prettierrc           # Prettier配置
├── vite.config.js        # Vite配置
└── package.json          # 项目配置
```

## 🧪 测试

```bash
# 运行测试
npm run test

# 运行测试（UI模式）
npm run test:ui

# 运行测试（命令行模式）
npm run test:run
```

## 📝 代码规范

### Lint检查

```bash
npm run lint
```

### 格式化代码

```bash
npm run format
```

项目使用 ESLint 和 Prettier 进行代码规范检查和格式化，配置文件：
- `.eslintrc.cjs` - ESLint规则配置
- `.prettierrc` - Prettier格式化配置

## 🔐 权限系统

项目实现了基于路由的权限控制系统：

- 路由级权限控制（`router/index.js`）
- 自定义权限指令（`directives/permission.js`）
- 用户状态管理（`stores/user.js`）

权限映射关系在路由配置中定义，支持细粒度的功能权限控制。

## 🎨 样式系统

全局样式采用模块化管理（`src/styles/`）：

- `variables.css` - CSS变量定义
- `global.css` - 全局样式
- `components.css` - 组件样式
- `animations.css` - 动画效果

## 📦 部署

### 构建生产版本

```bash
npm run build
```

### Nginx配置示例

```nginx
server {
    listen 80;
    server_name your-domain.com;
    root /path/to/dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api {
        proxy_pass http://backend-server:8989;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }

    location /uploads {
        proxy_pass http://backend-server:8989;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }
}
```

## 🔗 相关项目

- **后端项目**: [OA Backend](../oa-backend) 

## 🤝 贡献指南

欢迎提交 Issue 和 Pull Request！

提交代码前请确保：
1. 通过 ESLint 检查：`npm run lint`
2. 通过测试：`npm run test`
3. 遵循项目的代码规范

## 许可证

本项目仅供内部使用。
