# Simple OA 办公自动化系统

面向企业内部的一体化办公自动化（OA）系统，前后端分离架构，单一 Monorepo 维护。

- **后端**：Spring Boot 3.1 + Spring Security + JWT + Spring Data JPA + Redis 缓存，Java 17
- **前端**：Vue 3 + Vite + Element Plus + Pinia + ECharts + FullCalendar
- **数据**：MySQL 8 主存储，Redis 缓存/会话支持

## 仓库结构

```
oa/
├── oa-backend/          # Spring Boot 后端服务（默认端口 8989）
│   ├── src/main/java/com/example/simpleoa/
│   │   ├── controller/  # 30 个 REST 控制器
│   │   ├── service/     # 业务逻辑层（34 个服务）
│   │   ├── repository/  # Spring Data JPA 仓库（39 个）
│   │   ├── model/       # 41 个 JPA 实体 + 枚举
│   │   └── ...
│   └── src/main/resources/
│       ├── application.yml      # 主配置（环境变量注入，不含真实凭证）
│       └── db/migration/        # 手工 SQL 迁移参考脚本（36 个）
├── oa-frontend/         # Vue 3 前端（开发服务器默认端口 3000）
│   └── src/
│       ├── views/       # 40+ 页面视图
│       ├── components/  # 公共组件库（含 finance 财务组件）
│       ├── router/      # 51 条路由 + 权限控制
│       └── stores/      # Pinia 状态管理
├── docs/                # 需求澄清、测试演练、规格设计文档
├── uploads/             # 运行期文件上传目录（gitignored）
├── AGENTS.md            # 仓库协作规范
└── CLAUDE.md            # 架构与开发指南（AI 辅助开发用）
```

## 业务领域

| 领域 | 功能 |
|------|------|
| **OA 管理** | 工时记录与统计、请假审批、年假规则/余额、出差申请、报销多阶段审批与财务审核 |
| **项目管理** | 项目全生命周期、任务、外包分包、合同、回款计划、付款、预算编制与预警、绩效奖金 |
| **企业管理** | 用户/岗位、角色权限（RBAC）、菜单、通知公告、审批流配置、系统参数 |
| **系统能力** | JWT 认证、文件上传下载、Excel 导入导出（Apache POI / xlsx）、仪表盘统计、定时任务 |

## 快速开始

### 前置依赖

- JDK 17+、Maven 3.6+
- Node.js 18+ 与 **pnpm**（仓库锁定文件为 `pnpm-lock.yaml`）
- MySQL 8+、Redis 6+

### 后端

```bash
cd oa-backend
mvn clean install
mvn spring-boot:run        # http://localhost:8989
```

### 前端

```bash
cd oa-frontend
pnpm install
pnpm dev                   # http://localhost:3000
```

开发服务器将 `/api`、`/uploads` 代理到本地后端；指向其他后端时设置环境变量 `VITE_DEV_PROXY_TARGET`（如 `http://192.168.x.x:8989`）。

## 配置说明

后端所有敏感配置通过环境变量注入，**仓库内不含任何真实凭证**：

| 环境变量 | 说明 | 本地默认值 |
|---|---|---|
| `DB_HOST` / `DB_PORT` | MySQL 地址/端口 | `localhost:3306` |
| `DB_USERNAME` / `DB_PASSWORD` | 数据库账号/密码 | `root` / 空 |
| `REDIS_HOST` / `REDIS_PORT` | Redis 地址/端口 | `localhost:6379` |
| `REDIS_PASSWORD` / `REDIS_DATABASE` | Redis 密码/库 | 空 / `0` |
| `JWT_SECRET` | JWT 签名密钥（HS256，≥32 字节） | 开发专用默认值 |
| `SERVER_PORT` | 服务端口 | `8989` |
| `FILE_UPLOAD_PATH` | 文件上传目录 | `uploads` |

**本地覆盖配置（推荐）**：在 `oa-backend/src/main/resources/` 创建 `application-local.yml`（已被 `.gitignore` 排除），启动时激活：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

数据库表结构由 JPA `ddl-auto: update` 自动维护；`db/migration/` 下的版本化 SQL 为历史手工迁移参考脚本（项目未使用 Flyway），涉及数据修复或索引优化时按需手工执行。

## 测试

```bash
# 后端（JUnit 5 + Spring Boot Test + jqwik 属性测试，24 个测试类）
cd oa-backend && mvn test

# 前端（Vitest + Vue Test Utils + happy-dom）
cd oa-frontend && pnpm test:run
```

## 安全须知

- 严禁提交真实数据库密码、Redis 密码、JWT 密钥或内网地址到本仓库
- `application-local.yml`、`.env.local` 等本地文件已被 gitignore，请勿强制添加
- 生产环境建议反向代理同源部署前后端，避免额外 CORS 配置
- 文件上传限制 50MB，存储于 `uploads/` 目录

## 文档导航

| 文档 | 内容 |
|------|------|
| [oa-backend/README.md](oa-backend/README.md) | 后端模块详解、API 概览、部署指南 |
| [oa-frontend/README.md](oa-frontend/README.md) | 前端功能、技术栈、权限系统、Nginx 部署 |
| [CLAUDE.md](CLAUDE.md) | 架构分层、安全模型、关键配置（AI 辅助开发指南） |
| [AGENTS.md](AGENTS.md) | 构建/测试命令、编码规范、协作约定 |
| [docs/](docs/) | 需求澄清清单、配置与测试演练指南、人员管理增强规格 |

## 许可证

本项目仅供内部使用。
