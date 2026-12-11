# Simple OA System

企业内部管理系统后端服务 - 基于Spring Boot 3构建的现代化办公自动化（OA）系统。

## 项目简介

本系统是一个纯后端服务项目，提供全面的办公自动化、项目管理和企业管理功能的RESTful API。采用前后端分离架构，专注于后端业务逻辑实现和数据管理。

## 核心功能模块

系统包含以下主要业务模块（共44个实体模型，30个控制器）：

### OA管理
- **工时管理** (`WorkTimeRecord`, `Workday`)
  - 工时记录与统计
  - 工作日历管理
  - 批量工时操作
- **考勤管理** (`LeaveRequest`, `LeaveBalance`, `Holiday`)
  - 请假申请与审批
  - 年假规则配置 (`AnnualLeaveRule`)
  - 假期余额管理 (`LeaveBalanceAdjustment`, `LeaveBalanceCarryover`)
  - 法定节假日管理
- **出差管理** (`BusinessTripRequest`)
  - 出差申请与审批流程
- **报销管理** (`ReimbursementRequest`, `ReimbursementItem`)
  - 报销申请与审批
  - 报销项目明细

### 项目管理
- **项目信息** (`Project`, `ProjectStatus`, `Task`)
  - 项目全生命周期管理
  - 项目状态跟踪
  - 任务分配与管理
- **分包管理** (`Outsourcing`, `OutsourcingContract`, `OutsourcingProgress`)
  - 分包商信息管理
  - 分包合同管理
  - 进度跟踪
- **资金管理**
  - 回款管理 (`PaymentCollection`, `PaymentCollectionPlan`)
  - 付款管理 (`Payment`)
- **预算与奖金** (`Budget`, `BudgetItem`, `BudgetExpense`)
  - 预算编制与监控
  - 预算预警 (`BudgetAlert`)
  - 绩效奖金 (`PerformanceBonus`, `PerformanceEvaluation`)

### 企业管理
- **组织架构** (`User`, `Position`, `Role`, `Permission`)
  - 用户与岗位管理
  - 角色权限体系（RBAC）
  - 菜单权限管理 (`Menu`)
- **系统配置** (`SystemConfig`, `LeaveSystemConfig`)
  - 系统参数配置
  - 审批流程配置 (`ApprovalFlow`)
- **通知公告**
  - 系统通知发布

### 系统功能
- **认证授权** (`AuthController`)
  - JWT Token认证
  - Spring Security安全框架
- **文件管理** (`FileUploadController`)
  - 文件上传下载（最大50MB）
- **数据导出** (`ExportController`)
  - Excel导出功能（Apache POI）
- **仪表盘** (`DashboardController`)
  - 数据统计与可视化
- **定时任务** (`@EnableScheduling`)
  - 自动化任务调度

## 技术栈

### 后端框架
- **Spring Boot 3.1.5** - 核心框架
- **Spring Data JPA** - ORM数据访问
- **Spring Security** - 安全认证与授权
- **MySQL 8.0** - 关系型数据库

### 核心依赖
- **JJWT 0.11.5** - JWT Token生成与验证
- **Apache POI 5.2.3** - Excel文件处理
- **Lombok** - 代码简化
- **Spring Boot Actuator** - 应用监控
- **Spring Boot Validation** - 数据校验

### 测试框架
- **JUnit 5** - 单元测试
- **Spring Boot Test** - 集成测试
- **Jqwik 1.8.2** - 基于属性的测试

### 构建工具
- **Maven 3.x** - 项目构建与依赖管理
- **Java 17** - 运行环境

## 项目结构

```
oa-backend/
├── src/main/java/com/example/simpleoa/
│   ├── controller/        # REST API控制器（30个）
│   ├── service/          # 业务逻辑层
│   ├── repository/       # 数据访问层
│   ├── model/            # JPA实体模型（44个）
│   ├── dto/              # 数据传输对象
│   │   ├── worktime/     # 工时相关DTO
│   │   ├── leave/        # 请假相关DTO
│   │   └── statistics/   # 统计相关DTO
│   ├── security/         # 安全配置（JWT、Spring Security）
│   ├── config/           # 系统配置
│   ├── util/             # 工具类
│   ├── converter/        # 数据转换器
│   ├── constants/        # 常量定义
│   ├── scheduler/        # 定时任务
│   ├── datafix/          # 数据修复脚本
│   └── common/           # 公共组件
├── src/main/resources/
│   ├── application.yml           # 主配置文件
│   ├── application-dev.yml       # 开发环境配置
│   └── uploads/                  # 文件上传目录
└── pom.xml                       # Maven配置
```

## 环境要求

- **JDK**: 17 或更高版本
- **Maven**: 3.6+ 
- **MySQL**: 8.0 或更高版本
- **IDE**: IntelliJ IDEA / Eclipse (推荐)

## 快速启动

### 1. 数据库准备

创建MySQL数据库：

```sql
CREATE DATABASE simple_oa 
DEFAULT CHARACTER SET utf8mb4 
COLLATE utf8mb4_unicode_ci;
```

### 2. 配置文件修改

编辑 `src/main/resources/application.yml`，修改数据库连接信息：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/simple_oa?useSSL=false&serverTimezone=Asia/Shanghai&characterEncoding=utf8&allowPublicKeyRetrieval=true
    username: your_username
    password: your_password
```

### 3. 构建并运行

```bash
# 编译项目
mvn clean install

# 运行应用
mvn spring-boot:run

# 或者直接运行JAR包
java -jar target/simple-oa-0.0.1-SNAPSHOT.jar
```

### 4. 访问应用

- **API地址**: `http://localhost:8989`
- **Actuator监控**: `http://localhost:8989/actuator`
- **默认JWT有效期**: 24小时（86400000毫秒）

## 配置说明

### 服务端口配置
- 默认端口: `8989`
- 上下文路径: `/`

### 文件上传配置
- 单文件大小限制: 50MB
- 请求大小限制: 100MB
- 上传目录: `uploads/`（项目根目录下）

### JPA配置
- DDL模式: `update`（自动更新表结构）
- SQL日志: `true`（开发环境显示SQL）
- 时区: `Asia/Shanghai`

### JWT配置
- 密钥: 配置在 `application.yml` 的 `jwt.secret`
- 有效期: 86400000ms（24小时）

## API接口说明

主要REST API端点：

### 认证授权
- `POST /api/auth/login` - 用户登录
- `POST /api/auth/logout` - 用户登出
- `GET /api/auth/user` - 获取当前用户信息

### 工时管理
- `GET /api/worktime` - 获取工时记录
- `POST /api/worktime` - 创建工时记录
- `POST /api/worktime/batch` - 批量操作

### 考勤管理
- `GET /api/leave` - 获取请假记录
- `POST /api/leave` - 提交请假申请
- `GET /api/leave/balance` - 查询假期余额
- `GET /api/holidays` - 获取节假日列表

### 项目管理
- `GET /api/projects` - 获取项目列表
- `POST /api/projects` - 创建项目
- `GET /api/projects/{id}/tasks` - 获取项目任务

### 系统管理
- `GET /api/users` - 获取用户列表
- `GET /api/roles` - 获取角色列表
- `GET /api/permissions` - 获取权限列表

更多API详情请参考具体Controller类的接口定义。

## 开发说明

### 代码规范
- 使用Lombok简化实体类代码
- RESTful API设计规范
- 统一异常处理与响应格式
- DTO对象用于数据传输
- Service层处理业务逻辑

### 安全机制
- Spring Security + JWT认证
- RBAC权限控制模型
- 接口权限注解
- 密码加密存储

### 数据校验
- 使用Spring Boot Validation
- 实体字段校验注解
- 自定义校验器

### 测试
```bash
# 运行所有测试
mvn test

# 运行特定测试类
mvn test -Dtest=YourTestClass

# 生成测试报告
mvn test jacoco:report
```

## 部署指南

### 生产环境配置

1. 创建生产配置文件 `application-prod.yml`
2. 修改数据库连接为生产环境地址
3. 配置JWT密钥为强密码
4. 设置 `spring.jpa.hibernate.ddl-auto=validate`
5. 配置日志级别为 `info` 或 `warn`

### 打包部署

```bash
# 打包
mvn clean package -DskipTests

# 运行
java -jar target/simple-oa-0.0.1-SNAPSHOT.jar --spring.profiles.active=prod
```

### Docker部署（可选）

创建 `Dockerfile`:

```dockerfile
FROM openjdk:17-jdk-slim
WORKDIR /app
COPY target/simple-oa-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8989
ENTRYPOINT ["java", "-jar", "app.jar"]
```

构建并运行：

```bash
docker build -t simple-oa .
docker run -p 8989:8989 -e SPRING_PROFILES_ACTIVE=prod simple-oa
```

## 注意事项

1. **敏感信息**: 生产环境请勿在配置文件中明文存储数据库密码和JWT密钥，建议使用环境变量或配置中心
2. **文件上传**: 生产环境需配置文件上传路径为专门的存储服务或云存储
3. **数据库备份**: 建议配置定期数据库备份策略
4. **日志管理**: 生产环境建议使用ELK或其他日志收集系统
5. **API文档**: 建议集成Swagger或OpenAPI生成在线API文档

## 🔗 相关项目

- **后端项目**: [OA Frontend](../oa-frontend)

## 许可证

本项目仅供内部使用。

## 联系方式

如有问题请联系项目维护者。

---

**版本**: 0.0.1-SNAPSHOT  
**最后更新**: 2025年1月
