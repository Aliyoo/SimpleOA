# 项目制请假审批改造实施计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将请假模块的审批人路由从单一部门经理模式改造为“关联项目（可选）优先、软件/硬件侧领导及角色兜底”的项目制两段式审批，同时通过状态机与开关配置原生兼容三段式扩展。

**Architecture:** 在 `LeaveRequest` 中新增可空 `Project` 关联与预留状态 `LeaveStatus.PENDING_LEADER_APPROVAL`，抽取独立的 `LeaveApproverResolver` 组件统一管理第一审、预留侧领导审、终审 HR 的过滤与兜底路由，并放宽 `LeaveCompleteController` 角色拦截由 `ApprovalFlowServiceImpl` 校验节点审批人权限；前端同步增加可选项目选择、展示与状态映射。

**Tech Stack:** Java 17、Spring Boot 3.1.5、Spring Data JPA、JUnit 5 / Mockito、Vue 3、Element Plus、Vitest / Vue Test Utils。

**Spec:** [docs/superpowers/specs/2026-12-18-project-based-leave-approval-design.md](../specs/2026-12-18-project-based-leave-approval-design.md)

## Global Constraints

- `LeaveRequest.project` 允许为空，历史 `project_id IS NULL` 记录必须保持完整读写与审批兼容性。
- 所有节点审批人必须同时满足 `enabled == 1`、`personnelStatus != RESIGNED` 与 `approver.id != applicant.id`（严禁自审）。
- 审批开关 `oa.leave.approval.three-stage-enabled`（环境变量 `LEAVE_THREE_STAGE_ENABLED`）默认为 `false`（两段式）。
- 仅在最终 HR 审批通过进入 `APPROVED` 时扣减年假/病假/事假配额。
- 项目不使用 Flyway，新增手工迁移 SQL 放入 `oa-backend/src/main/resources/db/migration/`。

## Review Focus

- `LeaveApproverResolver` 候选人过滤：`enabled` 为 `null` 或 `0`、已离职、或与申请人同 ID 的项目经理/侧领导必须被跳过并进入下一优先级兜底。
- 传入不存在的 `projectId` 创建/编辑请假或草稿时，接口必须明确返回 `400 Bad Request` 而不是静默忽略或 500。
- `ApprovalFlowRepository` 与 `LeaveRepository` 序列化 `LeaveRequest` 时，`project`（LAZY）必须通过 `LEFT JOIN FETCH` 预加载，防止序列化报错。
- 当三段式开启且第一审审批人与对应侧领导为同一人时，必须跳过重复领导节点直接进入 `PENDING_HR_APPROVAL`。
- 前端编辑草稿、提交申请、详情与审批卡片在 `project` 为 `null` 时不能抛出空指针或渲染 `undefined`。

---

### Task 1: 请假模型、状态枚举、DTO 与手工 SQL 迁移

**Files:**
- Modify: `oa-backend/src/main/java/com/example/simpleoa/model/LeaveStatus.java`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/converter/LeaveStatusConverter.java`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/model/LeaveRequest.java`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/dto/LeaveRequestCreateDTO.java`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/repository/LeaveRepository.java`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/repository/ApprovalFlowRepository.java`
- Create: `oa-backend/src/main/resources/db/migration/V36__add_project_to_leave_request.sql`
- Test: `oa-backend/src/test/java/com/example/simpleoa/repository/LeaveWorkflowRepositoryTest.java`

**Interfaces:**
- Produces:
  - `LeaveStatus.PENDING_LEADER_APPROVAL`
  - `LeaveRequest.getProject()` / `LeaveRequest.setProject(Project)` / `LeaveRequest.getProjectId()` / `LeaveRequest.getProjectName()`
  - `LeaveRequestCreateDTO.getProjectId()` / `LeaveRequestCreateDTO.setProjectId(Long)`

- [ ] **Step 1: Write the failing repository/converter tests**

在 `oa-backend/src/test/java/com/example/simpleoa/repository/LeaveWorkflowRepositoryTest.java` 中新增用例：
- 保存带 `Project` 的 `LeaveRequest` 与 `LeaveStatus.PENDING_LEADER_APPROVAL`，验证 `LeaveRepository.findByApplicantId(...)` 与 `ApprovalFlowRepository.findByApproverIdWithDetails(...)` 能直接读取 `project.getName()` 且 `LeaveStatusConverter` 正确映射 `"待领导审批"` ↔ `PENDING_LEADER_APPROVAL`。

- [ ] **Step 2: Run test to verify it fails**

Run: `cd oa-backend && mvn test -Dtest=LeaveWorkflowRepositoryTest`
Expected: FAIL 编译失败（`PENDING_LEADER_APPROVAL` 与 `setProject` 尚未定义）。

- [ ] **Step 3: Implement model, enum, converter, DTO, repository fetch joins, and V36 SQL**

- `LeaveStatus.java` 增加 `PENDING_LEADER_APPROVAL`。
- `LeaveStatusConverter.java` 补充 `case "待领导审批": return LeaveStatus.PENDING_LEADER_APPROVAL;`。
- `LeaveRequest.java` 增加：
  - `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "project_id", nullable = true) @JsonIgnoreProperties({"members", "tasks", "hibernateLazyInitializer", "handler"}) private Project project;`
  - `@JsonProperty("projectId") public Long getProjectId()` 与 `@JsonProperty("projectName") public String getProjectName()`（判空返回 `null`）。
- `LeaveRequestCreateDTO.java` 增加 `private Long projectId;`。
- `LeaveRepository.java` 的 `findByApplicantId` 与 `findByIdForUpdate`、以及 `ApprovalFlowRepository.java` 中带 `LEFT JOIN FETCH af.leaveRequest lr` 的查询均补充 `LEFT JOIN FETCH lr.project`。
- 创建 `V36__add_project_to_leave_request.sql` 为 `leave_request` 增加可空列 `project_id BIGINT NULL`、索引 `idx_leave_request_project_id` 与外键 `fk_leave_request_project`。

- [ ] **Step 4: Run test to verify it passes**

Run: `cd oa-backend && mvn test -Dtest=LeaveWorkflowRepositoryTest`
Expected: PASS

---

### Task 2: 抽取审批人解析器 `LeaveApproverResolver`

**Files:**
- Create: `oa-backend/src/main/java/com/example/simpleoa/service/impl/LeaveApproverResolver.java`
- Test: `oa-backend/src/test/java/com/example/simpleoa/service/impl/LeaveApproverResolverTest.java`

**Interfaces:**
- Produces:
  - `Optional<User> resolveFirstStageApprover(User applicant, Project project)`
  - `Optional<User> resolveLeaderApprover(User applicant, Long firstApproverId)`
  - `Optional<User> resolveHrApprover(User applicant, Long previousApproverId)`

- [ ] **Step 1: Write the failing unit tests in `LeaveApproverResolverTest`**

覆盖：
1. 关联项目且 `project.manager` 在职非本人 → 返回项目经理；
2. `project.manager` 为申请人本人 / 已禁用 / 已离职 → 跳过项目经理并按 `ROLE_SOFTWARE_STAFF` → `ROLE_SOFTWARE_LEADER`（或 `ROLE_HARDWARE_STAFF` → `ROLE_HARDWARE_LEADER`）兜底；
3. 未选项目且无侧领导 → 依次兜底同部门 `ROLE_MANAGER`/`MANAGER` → `ROLE_PROJECT_MANAGER` → 全局 `ROLE_MANAGER`/`MANAGER` → `ROLE_ADMIN`/`ADMIN`（始终排除申请人本人）；
4. `resolveLeaderApprover` 排除 `applicant.id` 与 `firstApproverId`；
5. `resolveHrApprover` 优先排除 `previousApproverId`，若系统仅有一名非本人 HR 且其恰好充当了第一审则允许其接续终审；全无 HR 时返回 `Optional.empty()`。

- [ ] **Step 2: Run test to verify it fails**

Run: `cd oa-backend && mvn test -Dtest=LeaveApproverResolverTest`
Expected: FAIL（类不存在）。

- [ ] **Step 3: Implement `LeaveApproverResolver`**

在 `LeaveApproverResolver.java` 中注入 `UserRepository`，实现 `resolveFirstStageApprover`、`resolveLeaderApprover`、`resolveHrApprover` 与统一过滤辅助方法 `isEligible(User candidate, Set<Long> excludedUserIds)`（注意 `enabled == null` 在现有测试与存量数据中需谨慎：严格按设计约定 `enabled == null || enabled == 1` 或校验 `enabled != null && enabled == 1`？注意 `LeaveServiceApplicationTest.user(...)` 默认未设置 `enabled`，检查现有 `firstEligibleApprover` 逻辑为 `candidate.getEnabled() == null || candidate.getEnabled() == 1` 以兼容测试与旧库 `NULL`，同时明确过滤 `enabled == 0` 和 `PersonnelStatus.RESIGNED`）。

- [ ] **Step 4: Run test to verify it passes**

Run: `cd oa-backend && mvn test -Dtest=LeaveApproverResolverTest`
Expected: PASS

---

### Task 3: 改造请假申请、流转与权限放行（两段默认 + 三段预留）

**Files:**
- Modify: `oa-backend/src/main/resources/application.yml`
- Modify: `oa-backend/.env.example`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/controller/LeaveCompleteController.java`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/service/impl/LeaveServiceCompleteImpl.java`
- Modify: `oa-backend/src/main/java/com/example/simpleoa/service/impl/ApprovalFlowServiceImpl.java`
- Test: `oa-backend/src/test/java/com/example/simpleoa/service/impl/LeaveServiceApplicationTest.java`
- Test: `oa-backend/src/test/java/com/example/simpleoa/service/impl/ApprovalFlowLeaveWorkflowTest.java`
- Test: `oa-backend/src/test/java/com/example/simpleoa/controller/LeaveCompleteControllerTest.java`

**Interfaces:**
- Consumes: `LeaveApproverResolver`, `LeaveRequestCreateDTO.getProjectId()`, `LeaveStatus.PENDING_LEADER_APPROVAL`
- Produces:
  - `oa.leave.approval.three-stage-enabled` 配置项（默认 `false`）
  - `/api/leave/apply`, `/api/leave/drafts`, `/api/leave/{id}` 支持可选 `projectId`
  - `/api/leave/approval-list`, `/api/leave/approve/{id}`, `/api/leave/reject/{id}` 允许项目经理与侧领导角色通过前置鉴权并由 `ApprovalFlowServiceImpl` 校验节点审批人

- [ ] **Step 1: Write failing tests across service, workflow, and controller suites**

- `LeaveServiceApplicationTest`：新增用例验证关联项目优先路由到 `project.getManager()`、项目经理本人请假回退侧领导/管理员、传入不存在 `projectId` 抛出 `IllegalArgumentException`、以及草稿创建/编辑保留 `project`。
- `ApprovalFlowLeaveWorkflowTest`：新增用例验证 `threeStageEnabled=true` 时 `PENDING_MANAGER_APPROVAL` → `PENDING_LEADER_APPROVAL` → `PENDING_HR_APPROVAL` → `APPROVED`（以及第一审已是侧领导时跳过重复节点），和 `PENDING_LEADER_APPROVAL` 撤回/拒绝分支。
- `LeaveCompleteControllerTest`：新增用例验证 `ROLE_PROJECT_MANAGER` 与 `ROLE_SOFTWARE_LEADER` 调用 `/api/leave/approve/{id}` 与 `/api/leave/reject/{id}` 正常进入服务层（不再被 `@PreAuthorize` 403 阻断），以及带 `projectId` 提交/保存草稿传递 `Project` 引用。

- [ ] **Step 2: Run tests to verify they fail**

Run: `cd oa-backend && mvn test -Dtest=LeaveServiceApplicationTest,ApprovalFlowLeaveWorkflowTest,LeaveCompleteControllerTest`
Expected: FAIL

- [ ] **Step 3: Implement controller, services, and config changes**

- `application.yml` & `.env.example`：新增 `oa.leave.approval.three-stage-enabled: ${LEAVE_THREE_STAGE_ENABLED:false}`。
- `LeaveCompleteController.java`：
  - 将 `applyLeave`、`createLeaveDraft`、`updateDraft` 中的 `request.getProjectId()` 转为轻量 `Project` 引用（`id != null` 时设置 `project`）；
  - `/approval-list`、`/approve/{id}`、`/reject/{id}` 的 `@PreAuthorize` 调整为 `isAuthenticated()`（实际审批人身份与归属严格由 `ApprovalFlowServiceImpl` 校验）。
- `LeaveServiceCompleteImpl.java`：
  - 注入 `ProjectRepository` 与 `LeaveApproverResolver`（构造器兼容单测直接传入或为空时回退 `new LeaveApproverResolver(userRepository)`）；
  - 在 `applyLeave`、`createLeaveDraft`、`updateLeave` 中解析校验 `projectId` 并持久化关联项目；
  - `applyLeave` 使用 `leaveApproverResolver.resolveFirstStageApprover(currentUser, project)`；
  - `cancelLeave`、`getLeaveStatistics`、`getDepartmentStatistics` 均纳入 `LeaveStatus.PENDING_LEADER_APPROVAL`。
- `ApprovalFlowServiceImpl.java`：
  - 注入 `LeaveApproverResolver` 与 `@Value("${oa.leave.approval.three-stage-enabled:false}") boolean threeStageLeaveEnabled`；
  - 在 `updateLeaveState` 中按开关控制两段式（直接 `PENDING_HR_APPROVAL`）或三段式（`PENDING_MANAGER_APPROVAL` → 若存在不同侧领导则 `PENDING_LEADER_APPROVAL`，否则直达 `PENDING_HR_APPROVAL`），并支持 `PENDING_LEADER_APPROVAL` 的审批推进与拒绝分支。

- [ ] **Step 4: Run full backend test suite to verify everything passes**

Run: `cd oa-backend && mvn test`
Expected: `Tests run: ..., Failures: 0, Errors: 0, Skipped: 0` and `BUILD SUCCESS`

---

### Task 4: 前端请假表单、详情、审批列表与状态展示改造

**Files:**
- Modify: `oa-frontend/src/utils/format.js`
- Modify: `oa-frontend/src/utils/axios.js`
- Modify: `oa-frontend/src/views/LeaveApplication.vue`
- Modify: `oa-frontend/src/views/LeaveForm.vue`
- Modify: `oa-frontend/src/views/LeaveManagement.vue`
- Modify: `oa-frontend/src/views/LeaveDetail.vue`
- Modify: `oa-frontend/src/views/Approvals.vue`
- Modify: `oa-frontend/src/components/MobileApprovalCards.vue`
- Test: `oa-frontend/src/tests/LeaveFormat.test.js`
- Test: `oa-frontend/src/tests/LeaveViews.test.js`
- Test: `oa-frontend/src/tests/MobileApprovalCards.test.js`

**Interfaces:**
- Consumes: `projectId`, `projectName`, `PENDING_LEADER_APPROVAL` from `/api/leave/**` & `/api/approval/**`, project options from `/api/projects`

- [ ] **Step 1: Write failing frontend tests**

- `LeaveFormat.test.js`：补充 `PENDING_LEADER_APPROVAL` → `'待领导审批'` 与 `'warning'` 断言。
- `LeaveViews.test.js`：更新 `leaveForm` 默认对象断言包含 `projectId: null`，补充验证 `LeaveForm` / `LeaveApplication` 加载 `/api/projects` 并携带 `projectId` 提交与草稿编辑回显，以及 `LeaveDetail` 展示关联项目与 `PENDING_LEADER_APPROVAL` 可撤回按钮。
- `MobileApprovalCards.test.js`：补充 `PENDING_LEADER_APPROVAL` 卡片状态与操作按钮渲染及关联项目名称展示验证。

- [ ] **Step 2: Run frontend tests to verify they fail**

Run: `cd oa-frontend && ./node_modules/.bin/vitest run src/tests/LeaveFormat.test.js src/tests/LeaveViews.test.js src/tests/MobileApprovalCards.test.js`
Expected: FAIL

- [ ] **Step 3: Implement frontend updates**

- `format.js`：`LEAVE_STATUS_LABELS` 与 `getLeaveStatusTagType` 补充 `PENDING_LEADER_APPROVAL`。
- `axios.js`：错误消息解析兼容 `error.response.data.message || error.response.data.error`。
- `LeaveApplication.vue`、`LeaveForm.vue`、`LeaveManagement.vue`：增加可选「关联项目」`<el-select clearable filterable>`，挂载拉取 `/api/projects`（兼容数组或分页返回结构），表单提交/草稿保存/编辑回显透传 `projectId`；`LeaveManagement.vue`「请假列表」增加「关联项目」列。
- `LeaveDetail.vue`：展示「关联项目」，撤回按钮判断兼容 `PENDING_LEADER_APPROVAL`。
- `Approvals.vue` & `MobileApprovalCards.vue`：请假审批表格与卡片补充展示「关联项目」，`isApprovalActionable` 与 `canAct` 兼容 `PENDING_LEADER_APPROVAL`。

- [ ] **Step 4: Run full frontend tests & production build**

Run: `cd oa-frontend && ./node_modules/.bin/vitest run && ./node_modules/.bin/vite build`
Expected: All test files & tests PASS, `vite build` succeeds.

---

### Task 5: 后端分离打包验证与最终联调核对

**Files:**
- Verify: `oa-backend/target/simple-oa-0.0.1-SNAPSHOT.jar`
- Verify: `oa-backend/target/configs/application.yml`
- Verify: `oa-backend/target/.env.example`

- [ ] **Step 1: Run full backend build & package (preserving existing target JDK zip)**

Run: `cd oa-backend && mvn package`
Expected: All backend tests pass and `target/simple-oa-0.0.1-SNAPSHOT.jar`, `target/configs/application.yml`, `target/.env.example` are updated.

- [ ] **Step 2: Verify separated JAR launch with updated configs**

Run smoke check confirming `configs/application.yml` loads `oa.leave.approval.three-stage-enabled` without errors.
