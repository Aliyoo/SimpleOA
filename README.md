# Simple OA 办公自动化系统

企业内部办公自动化（OA）系统，采用前后端分离架构的 Monorepo 仓库。

- **后端**：Spring Boot 3 + MySQL + Redis + JWT + Spring Security（RBAC）
- **前端**：Vue 3 + Vite + Element Plus + Pinia + Vue Router

## 仓库结构

```
oa/
├── oa-backend/          # Spring Boot 后端服务（默认端口 8989）
├── oa-frontend/         # Vue 3 前端应用（开发服务器默认端口 3000）
├── docs/                # 需求与设计文档
├── uploads/             # 运行期文件上传目录（不纳入版本控制）
├── AGENTS.md            # 仓库协作规范
└── CLAUDE.md            # 架构与开发指南
```

## 业务领域

1. **OA 管理**：工时记录、请假审批、出差申请、报销管理
2. **项目管理**：项目、任务、外包、合同、回款、预算、绩效奖金
3. **企业管理**：用户、角色、权限、通知公告、系统配置
4. **系统功能**：认证鉴权、文件上传下载、Excel 导出、仪表盘统计

更详细的模块说明见 [oa-backend/README.md](oa-backend/README.md) 与 [oa-frontend/README.md](oa-frontend/README.md)。

## 快速开始

### 前置依赖

- JDK 17+、Maven 3.6+
- Node.js 18+（推荐 pnpm，也可用 npm）
- MySQL 8+、Redis 6+

### 后端

```bash
cd oa-backend
mvn clean install
mvn spring-boot:run        # 默认 http://localhost:8989
```

### 前端

```bash
cd oa-frontend
npm install
npm run dev                # 默认 http://localhost:3000
```

开发服务器已配置 `/api`、`/uploads` 代理到本地后端；如需指向其他后端，设置环境变量 `VITE_DEV_PROXY_TARGET`。

## 配置说明

后端所有敏感配置均通过环境变量注入，**仓库内不含任何真实凭证**：

| 环境变量 | 说明 | 本地默认值 |
|---|---|---|
| `DB_HOST` / `DB_PORT` | MySQL 地址/端口 | `localhost:3306` |
| `DB_USERNAME` / `DB_PASSWORD` | 数据库账号/密码 | `root` / 空 |
| `REDIS_HOST` / `REDIS_PORT` | Redis 地址/端口 | `localhost:6379` |
| `REDIS_PASSWORD` / `REDIS_DATABASE` | Redis 密码/库 | 空 / `0` |
| `JWT_SECRET` | JWT 签名密钥（HS256，≥32 字节） | 开发专用默认值 |
| `SERVER_PORT` | 服务端口 | `8989` |

**本地覆盖配置（推荐）**：在 `oa-backend/src/main/resources/` 下创建 `application-local.yml`（已被 `.gitignore` 排除），启动时激活：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## 安全须知

- 严禁提交真实数据库密码、Redis 密码、JWT 密钥或内网地址到本仓库
- `application-local.yml`、`.env.local` 等本地文件已被 gitignore，请勿强制添加
- 生产环境建议通过反向代理同源部署前后端，避免额外 CORS 配置
- 文件上传限制 50MB，存储于 `uploads/` 目录

## 测试

```bash
# 后端（JUnit 5 + Spring Boot Test + jqwik）
cd oa-backend && mvn test

# 前端（Vitest + Vue Test Utils）
cd oa-frontend && npm run test
```

## 文档

- [架构与开发指南](CLAUDE.md)
- [仓库协作规范](AGENTS.md)
- [需求与演练文档](docs/)
