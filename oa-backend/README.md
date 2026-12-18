# Simple OA 后端服务

基于 Spring Boot 3 的企业内部 OA 系统后端，提供办公自动化、项目管理、企业管理全量 RESTful API。

## 技术栈

| 领域 | 技术 | 版本 |
|------|------|------|
| 核心框架 | Spring Boot | 3.1.5 |
| 运行环境 | Java | 17 |
| ORM | Spring Data JPA / Hibernate | - |
| 安全 | Spring Security + JJWT | 0.11.5 |
| 数据库 | MySQL（mysql-connector） | 8.0.33 |
| 缓存 | Spring Cache + Spring Data Redis | - |
| Excel 处理 | Apache POI | 5.2.3 |
| 校验 | Spring Boot Validation | - |
| 监控 | Spring Boot Actuator | - |
| 代码简化 | Lombok | - |
| 测试 | JUnit 5 + Spring Boot Test + jqwik（属性测试） + H2 | 1.8.2 |

## 功能模块

系统共 **41 个 JPA 实体、30 个 REST 控制器、34 个服务、39 个仓库接口**。

### OA 管理
- **工时管理**（`WorkTimeRecord`, `Workday`）：工时记录与统计、工作日历、批量工时操作，查询经 DTO 投影与索引优化
- **考勤管理**（`LeaveRequest`, `LeaveBalance`, `Holiday`, `AnnualLeaveRule`）：请假申请审批、年假规则配置、假期余额调整/结转（`LeaveBalanceAdjustment`, `LeaveBalanceCarryover`）、法定节假日
- **出差管理**（`BusinessTripRequest`）：出差申请与审批流，关联项目
- **报销管理**（`ReimbursementRequest`, `ReimbursementItem`）：多阶段审批、财务审核、附件（含 rar，上限 20 个）、出差时间段关联

### 项目管理
- **项目主体**（`Project`, `ProjectStatus`, `Task`, `ProjectMemberHistory`）：全生命周期（含结项 CLOSED 状态）、任务分配、成员变更历史
- **外包分包**（`Outsourcing`, `OutsourcingContract`, `OutsourcingProgress`）：分包商、合同、进度跟踪
- **合同与资金**（`ProjectContract`, `ContractPaymentTerm`, `PaymentCollection`, `PaymentCollectionPlan`, `Payment`）：合同付款条款、回款计划与收款、付款管理
- **预算体系**（`Budget`, `BudgetItem`, `BudgetExpense`, `BudgetAlert`）：预算编制、费用归集、预警
- **绩效奖金**（`PerformanceBonus`, `PerformanceCriteria`, `PerformanceEvaluation`, `PerformanceEvaluationItem`）：考核指标、评估与奖金分配

### 企业管理
- **组织权限**（`User`, `Position`, `PersonnelStatus`, `UserStatusAudit`, `Role`, `Permission`, `RolePermission`, `Menu`）：用户与岗位、人员状态审计、RBAC 权限、菜单管理
- **系统配置**（`SystemConfig`, `LeaveSystemConfig`, `ApprovalFlow`）：系统参数、考勤规则、审批流定义

### 系统能力
- **认证**：JWT（HttpOnly Cookie + Authorization 头双通道），HS256，有效期 24h
- **缓存**：Spring Cache + Redis，6 个服务使用 `@Cacheable`/`@CacheEvict`
- **文件**：上传下载，单文件 50MB / 请求 100MB，存储于 `uploads/`
- **导出**：Excel 导出（Apache POI），报销模板见 `src/main/resources/templates/`
- **定时任务**：`LeaveManagementScheduler`（假期余额结转等）
- **数据修复**：`datafix/BudgetAmountFixRunner`（一次性数据订正）

## 项目结构

```
oa-backend/
├── src/main/java/com/example/simpleoa/
│   ├── controller/        # REST 控制器（30）
│   ├── service/           # 业务逻辑（34）
│   ├── repository/        # JPA 仓库（39）
│   ├── model/             # 实体（41）+ 枚举/状态类
│   ├── dto/               # DTO（含 worktime/ leave/ statistics/ 子包）
│   ├── security/          # JwtTokenProvider、JwtAuthenticationFilter
│   ├── config/            # Security、Redis、Jackson、Web 等配置（6）
│   ├── scheduler/         # 定时任务
│   ├── converter/         # 实体-DTO 转换器
│   ├── exception/         # 全局异常处理
│   ├── datafix/           # 数据修复 Runner
│   ├── util/  common/  constants/
│   └── SimpleOaApplication.java
├── src/main/resources/
│   ├── application.yml        # 主配置（环境变量注入）
│   ├── application-dev.yml    # dev profile（SQL 日志/调试）
│   ├── db/migration/          # 手工迁移参考脚本（36 个，非 Flyway）
│   └── templates/             # 报销导出 Excel 模板
├── sql/                       # 索引优化等运维脚本
├── docs/                      # 后端专题文档（迁移清理、状态修复等）
└── pom.xml
```

## 快速启动

### 1. 准备数据库

```sql
CREATE DATABASE simple_oa
DEFAULT CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;
```

### 2. 注入配置（二选一）

**方式 A：环境变量**

```bash
export DB_HOST=localhost DB_PORT=3306 DB_USERNAME=root DB_PASSWORD=****
export REDIS_HOST=localhost REDIS_PORT=6379 REDIS_PASSWORD=****
export JWT_SECRET=$(openssl rand -hex 32)   # 生产必须足够强
```

**方式 B：本地覆盖文件（推荐开发期）**

创建 `src/main/resources/application-local.yml`（已 gitignore），写入本地连接信息，启动时激活：

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

### 3. 构建运行

```bash
mvn clean install
mvn spring-boot:run
# 或
java -jar target/simple-oa-0.0.1-SNAPSHOT.jar
```

### 4. 验证

- API 入口：`http://localhost:8989/api`
- 健康检查：`http://localhost:8989/actuator/health`

## 数据库 schema 管理

- 表结构由 JPA `ddl-auto: update` 自动创建/演进，**项目未引入 Flyway**
- `db/migration/` 下 36 个 `V*__*.sql` 为历史版本化手工脚本（索引优化、菜单初始化、权限修补、表结构调整），在自动 DDL 无法覆盖的场景（索引、存量数据修复）按需手工执行
- `sql/reimbursement-indexes.sql` 为报销查询的索引优化脚本
- 生产环境建议将 `ddl-auto` 收紧为 `validate`，schema 变更走评审后的手工脚本

## 配置参考

全部支持环境变量覆盖（括号内为默认值）：

| 配置 | 环境变量 | 默认 |
|------|----------|------|
| 数据源 | `DB_HOST` `DB_PORT` `DB_USERNAME` `DB_PASSWORD` | localhost:3306 / root / 空 |
| Redis | `REDIS_HOST` `REDIS_PORT` `REDIS_PASSWORD` `REDIS_DATABASE` | localhost:6379 / 空 / 0 |
| JWT | `JWT_SECRET` `JWT_VALIDITY` | 开发默认值 / 86400000 |
| 端口 | `SERVER_PORT` | 8989 |
| 上传路径 | `FILE_UPLOAD_PATH` | uploads |

其他固定行为：JPA `show-sql: false`（dev profile 开启）、Jackson 时区 `Asia/Shanghai`、上传单文件 50MB / 请求 100MB。

## API 概览

| 域 | 端点示例 |
|----|----------|
| 认证 | `POST /api/auth/login` `POST /api/auth/logout` `GET /api/auth/me` |
| 工时 | `/api/worktime/**` `/api/worktime/batch` `/api/workday/**` |
| 考勤 | `/api/leave/**`（申请/余额/年假规则/节假日） |
| 出差/报销 | `/api/oa/**` `/api/reimbursement/**` |
| 项目 | `/api/projects/**` `/api/tasks/**` |
| 预算/绩效 | `/api/budget/**` `/api/performance/**` |
| 资金 | `/api/payment/**` 回款/付款 |
| 组织 | `/api/users/**` `/api/roles/**` `/api/permissions/**` `/api/departments/**` |
| 系统 | `/api/menu/**` `/api/dashboard/**` `/api/files/**` |

除 `/api/auth/login`、`/api/auth/logout` 外所有端点均需认证。细粒度权限由 RBAC 控制。完整定义见各 Controller。

## 测试

```bash
mvn test                          # 全部测试（24 个测试类）
mvn test -Dtest=ClassName         # 指定测试类
```

jqwik 用于属性化测试（如审批流状态机），H2 提供测试期内存数据库。

## 部署

项目采用 **瘦身 JAR + `lib/` + `configs/` 分离打包策略**：

```bash
mvn clean package -DskipTests
```

打包完成后，`target/` 目录下生成以下部署制品：

- `simple-oa-0.0.1-SNAPSHOT.jar`：应用主包（不含第三方依赖与环境配置文件，已通过 `MANIFEST.MF` 引用 `lib/`）
- `lib/`：运行时第三方依赖 JAR 集合
- `configs/`：外置 Spring 配置文件（`application.yml`、`application-dev.yml`，已排除 `application-local.*`）
- `startup.bat`：Windows 启动脚本
- `.env.example`：环境变量配置模板

### Windows 部署启动

1. 将上述文件/目录复制到服务器部署目录（后续代码更新仅需替换 `simple-oa-*.jar`）
2. 复制 `.env.example` 为 `.env`，填写真实数据库、Redis 与 `JWT_SECRET` 等参数
3. 执行 `startup.bat`（自动读取 `.env` 并加载 `configs/` 与 `lib/`）

### Linux / 通用命令启动

```bash
set -a && source .env && set +a
java -jar simple-oa-0.0.1-SNAPSHOT.jar --spring.config.location=file:./configs/
```

生产 checklist：
1. `JWT_SECRET` 使用强随机值并通过环境变量注入
2. `ddl-auto` 调整为 `validate`
3. 数据库/Redis 密码仅存在于部署环境，不入仓库
4. 前端构建产物经 Nginx 同源反代 `/api` 与 `/uploads`（无需额外 CORS）
5. `uploads/` 目录持久化并定期备份

## 注意事项

- 仓库内 `application-local.yml` 属于本地私有配置，**严禁提交**（已被 gitignore）
- 生产环境请勿暴露 `/actuator` 敏感端点到公网

---

**版本**：0.0.1-SNAPSHOT · **前端仓库**：[../oa-frontend](../oa-frontend)
