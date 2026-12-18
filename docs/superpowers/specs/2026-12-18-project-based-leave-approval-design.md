# 项目制请假审批改造设计规格

- **日期**：2026-12-18
- **状态**：待评审
- **关联模块**：`oa-backend`（请假域、统一审批流、配置与迁移脚本）、`oa-frontend`（请假申请/草稿/详情、审批工作台、通用格式化与请求错误处理）

---

## 1. 背景与目标

当前系统的项目研发与成本核算均按**项目制**运行（例如报销与出差单均支持关联 `Project` 并以项目经理作为第一阶段审批人，再按软件/硬件侧角色路由到对应侧领导），而请假模块仍采用强依赖 `user.department` + `ROLE_MANAGER` 的**部门制**审批人匹配，导致：
1. 仅配置了项目经理（`ROLE_PROJECT_MANAGER`）或软件/硬件侧领导（`ROLE_SOFTWARE_LEADER` / `ROLE_HARDWARE_LEADER`）而未设置部门经理时，员工提交请假直接失败；
2. 部门经理本人或未归属具体部门的账号无法找到非本人审批人；
3. 请假审批链与项目无关，项目经理无法直接审批其负责项目成员的请假单。

本次改造的目标：
1. **将请假模块改造为项目制优先、角色侧领导兜底的审批路由**，与报销模块保持一致的组织协作习惯；
2. **当前默认落地两段式审批**（第一审：项目经理或兜底领导 → 第二审：HR 终审并扣减余额）；
3. **架构与数据模型原生预留三段式扩展能力**（`第一审项目经理 → 第二审软件/硬件侧领导 → 第三审 HR 终审`），未来通过配置开关即可平滑开启，无需再次改动表结构与枚举。

---

## 2. 边界与约束

1. **关联项目为可选项**：员工可在申请/草稿中选填「关联项目（`projectId`）」，不强制绑定项目（兼容职能岗位、未挂靠项目或跨项目员工）；历史 `project_id IS NULL` 的请假记录保持完全兼容。
2. **严禁自审与失效账号参与审批**：所有阶段选出的审批人必须同时满足 `enabled == 1`、`personnelStatus != RESIGNED` 且 `approver.id != applicant.id`。
3. **两段式为主，三段式受控开关保护**：默认 `oa.leave.approval.three-stage-enabled=false`（环境变量 `LEAVE_THREE_STAGE_ENABLED`）。
4. **余额扣减时机不变**：仅在最终 HR 审批通过（进入 `APPROVED`）时扣减年假/病假/事假配额，且继续维持悲观锁与跨年/非整数天防护规则。
5. **项目不使用 Flyway**：表结构由 JPA `ddl-auto` 与 `oa-backend/src/main/resources/db/migration/` 手工参考脚本共同维护，新增手工迁移 SQL 需兼容 `JPA_DDL_AUTO=validate` 生产环境。

---

## 3. 总体架构与方案

采用**实体关联 `Project` + 审批路由策略抽取 + 状态机预留**方案：
- 在 `LeaveRequest` 中增加可空 `project` 外键（与 `ReimbursementRequest`、`BusinessTripRequest` 同构）；
- 在 `LeaveStatus` 中预留 `PENDING_LEADER_APPROVAL`（待领导审批）；
- 抽取统一的请假审批人解析组件 `LeaveApproverResolver`，统一服务于 `LeaveServiceCompleteImpl`（提交与草稿提交）与 `ApprovalFlowServiceImpl`（节点推进），避免两处路由规则漂移。

### 3.1 审批流状态机

```
[DRAFT]
   │ submit
   ▼
[PENDING_MANAGER_APPROVAL] ──── reject ────► [REJECTED]
   │                                            ▲
   ├── approve (two-stage: default)             │
   │        │                                   │
   │        ▼                                   │
   │   [PENDING_HR_APPROVAL] ── reject ─────────┤
   │        │                                   │
   │        └── approve (debit balance)         │
   │                │                           │
   │                ▼                           │
   │            [APPROVED]                      │
   │                                            │
   └── approve (three-stage: when enabled       │
                and distinct leader exists)     │
            │                                   │
            ▼                                   │
       [PENDING_LEADER_APPROVAL] ── reject ─────┘
            │
            └── approve ──► [PENDING_HR_APPROVAL]

注：PENDING_MANAGER_APPROVAL / PENDING_LEADER_APPROVAL / PENDING_HR_APPROVAL 均允许申请人主动撤回至 [CANCELLED]
```

---

## 4. 后端详细设计

### 4.1 数据模型与数据库变更
1. **`LeaveRequest`**（`oa-backend/src/main/java/com/example/simpleoa/model/LeaveRequest.java`）：
   - 新增关联字段：
     ```java
     @ManyToOne(fetch = FetchType.LAZY)
     @JoinColumn(name = "project_id", nullable = true)
     @JsonIgnoreProperties({"members", "tasks", "hibernateLazyInitializer", "handler"})
     private Project project;
     ```
   - 新增只读 `@JsonProperty` 便捷字段 `getProjectId()` 与 `getProjectName()`（在 `project != null` 时安全返回），避免列表与详情页面依赖深度嵌套对象。
2. **`LeaveStatus` 与 `LeaveStatusConverter`**：
   - `LeaveStatus` 新增 `PENDING_LEADER_APPROVAL`；
   - `LeaveStatusConverter` 补充 `"待领导审批"` 中文兼容映射。
3. **`LeaveRequestCreateDTO`**：
   - 新增可空 `private Long projectId;`；
   - `LeaveCompleteController` 在 `applyLeave`、`createLeaveDraft`、`updateDraft` 中校验并装载 `projectId`（若传入非空 `projectId` 但项目不存在，返回 `400 Bad Request`）。
4. **手工迁移脚本**：
   - 新增 `oa-backend/src/main/resources/db/migration/V36__add_project_to_leave_request.sql`：为 `leave_request` 增加可空列 `project_id BIGINT NULL`、索引 `idx_leave_request_project_id` 与外键约束 `fk_leave_request_project`。
5. **仓库查询预加载**：
   - `ApprovalFlowRepository` 中涉及 `af.leaveRequest` 的详情查询（`findByApproverIdWithDetails`、`findByApproverIdAndStatus`、带筛选分页查询等）补充 `LEFT JOIN FETCH lr.project` 与 `LEFT JOIN FETCH lr.applicant`，确保前端序列化不触发 `LazyInitializationException`。

### 4.2 审批人路由策略（`LeaveApproverResolver`）
新增组件 `com.example.simpleoa.service.impl.LeaveApproverResolver`（或同包 `@Component`），集中实现三类节点找人逻辑，所有候选人均经 `isEligibleApprover(candidate, excludeUserIds)` 过滤（启用、`personnelStatus != RESIGNED`、非排除 ID 列表）：

1. **第一阶段审批人 `resolveFirstStageApprover(User applicant, Project project)`**：
   - **优先级 1（项目经理）**：若 `project != null && project.getManager() != null` 且 `manager` 符合条件（含非申请人本人），直接返回 `project.getManager()`；
   - **优先级 2（按申请人角色匹配的侧领导）**：
     - 申请人含 `ROLE_SOFTWARE_STAFF` / `ROLE_PROJECT_MANAGER`：优先查找 `ROLE_SOFTWARE_LEADER`；
     - 申请人含 `ROLE_HARDWARE_STAFF`：优先查找 `ROLE_HARDWARE_LEADER`；
   - **优先级 3（跨侧/项目经理/部门经理兜底）**：
     - 依次查找 `ROLE_SOFTWARE_LEADER`、`ROLE_HARDWARE_LEADER`、同部门（当 `applicant.getDepartment() != null` 时）`ROLE_MANAGER` / `MANAGER`、`ROLE_PROJECT_MANAGER`、`ROLE_MANAGER`、`MANAGER`、`ROLE_ADMIN` / `ADMIN`。
   - **全部未命中**：返回 `Optional.empty()`，由服务层抛出 `IllegalStateException("未找到可处理该申请的审批人，请联系管理员配置审批角色")`。

2. **第二阶段侧领导（三段式开启时）`resolveLeaderApprover(User applicant, Long firstApproverId)`**：
   - 当配置 `oa.leave.approval.three-stage-enabled=true` 时触发；
   - 排除 `applicant.id` 与 `firstApproverId`：
     - 优先按申请人角色匹配 `ROLE_SOFTWARE_LEADER`（软件侧）或 `ROLE_HARDWARE_LEADER`（硬件侧）；
     - 若未配置对应侧领导，可按顺序尝试其他侧领导；
     - 若找不到不同于申请人与第一审人的侧领导（例如第一审本身就是侧领导），两段/三段兼容策略下直接平滑跳过领导节点进入 `PENDING_HR_APPROVAL`。

3. **终审 HR 审批人 `resolveHrApprover(User applicant, Long previousApproverId)`**：
   - 优先排除 `applicant.id` 与 `previousApproverId`，在 `ROLE_HR_MANAGER`、`HR_MANAGER`、`ROLE_HR`、`HR` 中查找首位符合条件的在职启用用户；
   - 若系统中确实仅有一名 HR 且该 HR 恰好在第一阶段已作为兜底经理审批（极少数小团队场景），则**至少仍必须满足 `id != applicant.id`**，优先找其他 HR，若确实没有其他 HR 则允许该 HR 接续终审；若全系统无任何非申请人的 HR，则抛出 `IllegalStateException("未配置可用的人事审批人，审批未能推进")`。

### 4.3 权限与接口同步调整
1. **`LeaveCompleteController` 权限注解放宽**：
   - 原 `/approval-list`、`/approve/{id}`、`/reject/{id}` 仅允许 `hasAnyRole('MANAGER', 'HR_MANAGER', 'HR', 'ADMIN')`，会拦截 `ROLE_PROJECT_MANAGER`、`ROLE_SOFTWARE_LEADER`、`ROLE_HARDWARE_LEADER`；
   - 调整为 `@PreAuthorize("isAuthenticated()")`（或显式包含 `'PROJECT_MANAGER', 'SOFTWARE_LEADER', 'HARDWARE_LEADER', 'MANAGER', 'HR_MANAGER', 'HR', 'ADMIN'`），并保持由 `ApprovalFlowServiceImpl.updateApprovalFlowStatus` 严格校验**仅当前 `PENDING` 节点绑定的 `flow.approver` 本人**可以执行审批/驳回。
   - 若选择 `@PreAuthorize("isAuthenticated()")`，非当前审批人调用仍会被 `ApprovalFlowServiceImpl` 抛出 `AccessDeniedException` 返回 HTTP 403，且避免未来新增审批角色后再次被 `@PreAuthorize` 误杀。
2. **配置项**：
   - `application.yml` 增加：
     ```yaml
     oa:
       leave:
         approval:
           three-stage-enabled: ${LEAVE_THREE_STAGE_ENABLED:false}
     ```
   - `.env.example` 补充 `LEAVE_THREE_STAGE_ENABLED=false` 说明。

---

## 5. 前端详细设计

1. **项目选择控件（`LeaveManagement.vue`、`LeaveApplication.vue`、`LeaveForm.vue`）**：
   - 页面挂载时请求 `/api/projects`（加载失败时降级提示但不阻断无项目请假提交）；
   - 在请假表单与草稿表单中增加「关联项目」`<el-select clearable filterable placeholder="可选，请选择关联项目">`；
   - 提交、保存草稿、编辑保存草稿均携带 `projectId: form.projectId || null`；编辑草稿回显 `item.projectId ?? item.project?.id ?? null`。
2. **请假列表与详情展示（`LeaveManagement.vue`、`LeaveDetail.vue`）**：
   - 「请假列表」表格增加「关联项目」列（展示 `row.projectName || row.project?.name || '无关联项目'`）；
   - `LeaveDetail.vue` 增加「关联项目」展示项，撤回按钮可见条件扩展为 `['PENDING_MANAGER_APPROVAL', 'PENDING_LEADER_APPROVAL', 'PENDING_HR_APPROVAL']`。
3. **审批工作台与移动端卡片（`Approvals.vue`、`MobileApprovalCards.vue`、`format.js`）**：
   - `format.js`：
     - `LEAVE_STATUS_LABELS` 补充 `PENDING_LEADER_APPROVAL: '待领导审批'`；
     - `PENDING_MANAGER_APPROVAL` 标签文案调整为 `'待经理/主管审批'`（兼顾项目经理与部门经理语义）；
     - `getLeaveStatusTagType` 补充 `PENDING_LEADER_APPROVAL: 'warning'`。
   - `Approvals.vue`：
     - 请假审批列表增加「关联项目」列（`row.leaveRequest?.projectName || row.leaveRequest?.project?.name || '无关联项目'`）；
     - `isApprovalActionable` 与 `MobileApprovalCards.vue` 的 `canAct` 兼容 `['PENDING_MANAGER_APPROVAL', 'PENDING_LEADER_APPROVAL', 'PENDING_HR_APPROVAL']`。
4. **全局错误提示优化（`oa-frontend/src/utils/axios.js`）**：
   - 响应拦截器解析错误消息时同时兼容 `error.response.data.message || error.response.data.error`，避免后端返回 `{ "error": "..." }` 时出现多余的「服务器错误」Toast。

---

## 6. 测试与验证策略

### 6.1 后端测试
1. **单元测试（`LeaveApproverResolverTest`、`LeaveServiceApplicationTest`、`ApprovalFlowLeaveWorkflowTest`）**：
   - 关联项目且项目有在职非本人 `manager` → 分配给项目经理；
   - 未关联项目或项目经理本人请假 → 按软件/硬件侧角色路由到侧领导，或依次兜底；
   - 禁止自审与离职/禁用过滤边界；
   - 默认两段式：`PENDING_MANAGER_APPROVAL` → `PENDING_HR_APPROVAL` → `APPROVED`（余额扣减）；
   - 开启 `three-stage-enabled=true`：`PENDING_MANAGER_APPROVAL` → `PENDING_LEADER_APPROVAL` → `PENDING_HR_APPROVAL` → `APPROVED`，以及第一审已是侧领导时智能跳过重复节点。
2. **Controller 与 Repository 测试（`LeaveCompleteControllerTest`、`LeaveWorkflowRepositoryTest`）**：
   - 验证 `ROLE_PROJECT_MANAGER`、`ROLE_SOFTWARE_LEADER`、`ROLE_HARDWARE_LEADER` 作为指定审批人调用 `/api/leave/approve/{id}` 成功，非指定审批人返回 403；
   - 验证 `projectId` 创建/编辑草稿持久化与非法 `projectId` 返回 400；
   - 验证 `ApprovalFlowRepository` 查询含 `project` 的请假记录无懒加载异常。

### 6.2 前端测试
- 更新 `LeaveViews.test.js`、`LeaveFormat.test.js`、`MobileApprovalCards.test.js`：
  - 验证请假表单与草稿提交携带 `projectId`（含不选项目传 `null`）与编辑回显；
  - 验证 `PENDING_LEADER_APPROVAL` 的格式化标签、Tag 颜色及可审批状态判断；
  - 验证列表与卡片渲染关联项目名称。

---

## 7. 上线迁移注意

1. 生产环境若启用 `JPA_DDL_AUTO=validate`，升级前需先在 MySQL 执行 `V36__add_project_to_leave_request.sql`（若为 `update` 则重启时自动建列）。
2. 前后端需同步发版，并提示各项目在「项目管理」中确认已指定正确的 `项目经理`（`manager`），且系统内配置有至少一名在职 `ROLE_HR` / `ROLE_HR_MANAGER` / `HR_MANAGER` 审批人。
