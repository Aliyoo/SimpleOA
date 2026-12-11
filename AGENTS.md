# Repository Guidelines

## Project Structure & Module Organization
本仓库包含后端与前端两个应用：

- `oa-backend/` Spring Boot 服务。主要代码位于 `oa-backend/src/main/java/com/example/simpleoa/`，包含 `controller/`、`service/`、`repository/`、`model/`、`security/` 等子包。资源文件在 `oa-backend/src/main/resources/`。
- `oa-frontend/` Vue 3 + Vite 单页应用。源码位于 `oa-frontend/src/`，包含 `views/`、`components/`、`router/`、`stores/`、`styles/`、`assets/`、`utils/` 等目录。前端测试在 `oa-frontend/src/tests/`。
- `uploads/` 运行期文件上传目录（不属于源码逻辑）。

## Build, Test, and Development Commands
在对应模块目录下运行命令：

后端（`oa-backend/`）：
- `mvn clean install` 构建服务。
- `mvn spring-boot:run` 本地启动 API（默认端口 8989）。
- `mvn test` 运行单元/集成测试。
- `mvn test jacoco:report` 生成覆盖率报告（如需要）。

前端（`oa-frontend/`）：
- `npm install` 安装依赖。
- `npm run dev` 启动 Vite 开发服务器（默认 3000）。
- `npm run build` 生成生产构建到 `dist/`。
- `npm run preview` 本地预览生产构建。
- `npm run lint` / `npm run format` 执行 ESLint 与 Prettier。
- `npm run test`、`npm run test:ui`、`npm run test:run` 运行 Vitest。

## Coding Style & Naming Conventions
- 后端使用 Java 17、Spring Boot、Lombok。遵循 `com.example.simpleoa` 包命名与标准 Java 约定（类名 PascalCase，方法/字段 camelCase）。
- 前端采用 Vue SFC 与模块化组织，组件与文件命名保持清晰并与现有目录对齐。
- 前端格式化由 ESLint + Prettier 约束，提交前运行相关脚本。

## Testing Guidelines
- 后端测试位于 `oa-backend/src/test/java/`，使用 JUnit 5、Spring Boot Test、jqwik。未规定明确覆盖率阈值。
- 前端测试使用 Vitest（见 `oa-frontend/src/tests/`）。新增模块时尽量就近放置测试。

## Commit & Pull Request Guidelines
- 当前仓库暂无 Git 提交历史，因此没有既定的提交规范。建议使用简洁的祈使句标题（如“Add leave balance validation”），行为变更时补充简短说明。
- PR 需说明变更内容与测试方式；涉及 UI 时提供截图；如有相关问题请关联链接。

## Configuration & Security Tips
- 后端配置：`oa-backend/src/main/resources/application.yml` 与 `application-dev.yml`。不要提交敏感信息，数据库账号与 JWT 密钥优先使用环境变量覆盖。
- 前端配置：`oa-frontend/` 下的 `.env`、`.env.development`、`.env.production`。确保 API 基础地址与后端一致。
