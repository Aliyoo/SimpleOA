# 项目合并数据库操作指南

> 将多个项目（如 B、C、D）的历史数据合并到目标项目（A），涵盖工时、任务、预算、付款、外包等全部业务数据。

## 1. 影响范围分析

### 1.1 数据库表与 project_id 关系

| 表名 | 列名 | 可空 | 业务说明 |
|------|------|------|----------|
| `work_time_record` | `project_id` | YES | 工时记录（核心） |
| `task` | `project_id` | YES | 项目任务 |
| `budget` | `project_id` | NO | 项目预算 |
| `budget_item` | 间接（通过 budget_id） | - | 预算明细项 |
| `budget_expense` | 间接（通过 budget_id） | - | 预算支出 |
| `budget_alert` | 间接（通过 budget_id） | - | 预算预警 |
| `payment` | `project_id` | YES | 付款记录 |
| `payment_collection` | `project_id` | NO | 回款记录 |
| `payment_collection_plan` | `project_id` | NO | 回款计划 |
| `payment_collection_plan_item` | 间接（通过 payment_collection_plan_id） | - | 回款计划明细 |
| `outsourcing` | `project_id` | YES | 外包记录 |
| `outsourcing_contract` | 间接（通过 outsourcing_id） | - | 外包合同 |
| `outsourcing_progress` | 间接（通过 outsourcing_id） | - | 外包进度 |
| `business_trip_request` | `project_id` | YES | 出差申请 |
| `reimbursement_request` | `project_id` | YES | 报销申请 |
| `reimbursement_item` | 间接（通过 reimbursement_request_id） | - | 报销明细 |
| `project_member_history` | `project_id` | YES | 项目成员变更历史 |
| `project_user` | `project_id` | NO | 项目-成员多对多关联 |

### 1.2 间接关联说明

以下表通过父表间接关联项目，父表 project_id 变更后自动归属新项目，**无需单独处理**：

```
budget_item           → budget.project_id
budget_expense        → budget.project_id
budget_alert          → budget.project_id
outsourcing_contract  → outsourcing.project_id
outsourcing_progress  → outsourcing.project_id
payment_collection_plan_item → payment_collection_plan.project_id
reimbursement_item    → reimbursement_request.project_id
```

## 2. 执行前检查

**替换 `2, 3, 4` 为实际的 B、C、D 项目 ID。**

```sql
-- ============================================================
-- 检查每个源项目的数据量，评估影响范围
-- ============================================================
SELECT
    '工时记录' AS 业务, project_id AS 项目ID, COUNT(*) AS 记录数
FROM work_time_record WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '任务', project_id, COUNT(*) FROM task WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '预算', project_id, COUNT(*) FROM budget WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '付款', project_id, COUNT(*) FROM payment WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '回款', project_id, COUNT(*) FROM payment_collection WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '回款计划', project_id, COUNT(*) FROM payment_collection_plan WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '外包', project_id, COUNT(*) FROM outsourcing WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '出差申请', project_id, COUNT(*) FROM business_trip_request WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '报销申请', project_id, COUNT(*) FROM reimbursement_request WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '成员历史', project_id, COUNT(*) FROM project_member_history WHERE project_id IN (2, 3, 4) GROUP BY project_id
UNION ALL
SELECT '项目成员', project_id, COUNT(*) FROM project_user WHERE project_id IN (2, 3, 4) GROUP BY project_id;
```

## 3. 合并操作 SQL

### 3.0 准备工作

```sql
-- ============================================================
-- 设置变量（替换为实际项目 ID）
-- ============================================================
-- @target_project_id: 目标项目 A 的 ID
-- 2, 3, 4: 被合并项目 B、C、D 的 ID（后续所有 SQL 中需统一替换）

SET @target_project_id = 1;  -- A项目ID
```

### 3.1 合并工时记录

```sql
-- 工时记录：将 BCD 项目的工时全部归属到 A 项目
UPDATE work_time_record
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.2 合并任务

```sql
-- 任务：将 BCD 项目的任务全部归属到 A 项目
UPDATE task
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.3 合并预算

```sql
-- 预算：将 BCD 项目的预算全部归属到 A 项目
-- 注意：合并后需检查预算金额汇总是否合理
UPDATE budget
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.4 合并付款

```sql
-- 付款记录
UPDATE payment
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.5 合并回款及回款计划

```sql
-- 回款记录
UPDATE payment_collection
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);

-- 回款计划
UPDATE payment_collection_plan
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.6 合并外包

```sql
-- 外包记录
UPDATE outsourcing
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.7 合并出差申请

```sql
-- 出差申请（project_id 可为空，仅更新有项目关联的记录）
UPDATE business_trip_request
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.8 合并报销申请

```sql
-- 报销申请（project_id 可为空，仅更新有项目关联的记录）
UPDATE reimbursement_request
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.9 合并项目成员历史

```sql
-- 项目成员变更历史
UPDATE project_member_history
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.10 合并项目成员关联（多对多中间表）

```sql
-- 先删除目标项目中已存在的成员关联，避免唯一约束冲突
DELETE pu_target
FROM project_user pu_target
INNER JOIN project_user pu_source
    ON pu_target.user_id = pu_source.user_id
    AND pu_target.project_id = @target_project_id
    AND pu_source.project_id IN (2, 3, 4);

-- 将 BCD 项目成员迁移到 A 项目
UPDATE project_user
SET project_id = @target_project_id
WHERE project_id IN (2, 3, 4);
```

### 3.11 更新目标项目信息

```sql
-- 扩展 A 项目的起止日期范围，覆盖 BCD 项目的时间跨度
UPDATE project
SET start_date = (
        SELECT MIN(start_date)
        FROM (SELECT start_date FROM project WHERE id = @target_project_id OR id IN (2, 3, 4)) t
    ),
    end_date = (
        SELECT MAX(end_date)
        FROM (SELECT end_date FROM project WHERE id = @target_project_id OR id IN (2, 3, 4)) t
    ),
    updated_at = NOW()
WHERE id = @target_project_id;
```

### 3.12 处理被合并项目

**推荐方案：标记为已合并（保留记录，不删除）**

```sql
UPDATE project
SET status     = 'CANCELLED',
    description = CONCAT(IFNULL(description, ''), ' [已合并到项目ID:', @target_project_id, ']'),
    updated_at  = NOW()
WHERE id IN (2, 3, 4);
```

## 4. 合并后校验

```sql
-- ============================================================
-- 校验：确认源项目不再有残留数据
-- ============================================================
SELECT
    '工时记录' AS 业务, COUNT(*) AS 残留数
FROM work_time_record WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '任务', COUNT(*) FROM task WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '预算', COUNT(*) FROM budget WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '付款', COUNT(*) FROM payment WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '回款', COUNT(*) FROM payment_collection WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '回款计划', COUNT(*) FROM payment_collection_plan WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '外包', COUNT(*) FROM outsourcing WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '出差申请', COUNT(*) FROM business_trip_request WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '报销申请', COUNT(*) FROM reimbursement_request WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '成员历史', COUNT(*) FROM project_member_history WHERE project_id IN (2, 3, 4)
UNION ALL
SELECT '项目成员', COUNT(*) FROM project_user WHERE project_id IN (2, 3, 4);

-- 预期：所有残留数均为 0

-- ============================================================
-- 校验：确认目标项目数据量正确
-- ============================================================
SELECT
    '工时记录' AS 业务, COUNT(*) AS 记录数
FROM work_time_record WHERE project_id = 1
UNION ALL
SELECT '任务', COUNT(*) FROM task WHERE project_id = 1
UNION ALL
SELECT '预算', COUNT(*) FROM budget WHERE project_id = 1
UNION ALL
SELECT '项目成员', COUNT(*) FROM project_user WHERE project_id = 1;
```

## 5. 注意事项

1. **执行前务必备份整个数据库**
2. **建议在事务中执行**，合并失败可 ROLLBACK
3. **先运行第 2 节检查 SQL**，确认影响范围
4. **预算合并后**需检查 A 项目的 `used_amount` / `remaining_amount` 是否需要重新汇总计算
5. **project_member_history** 的 `is_current` 字段合并后需评估当前成员状态是否正确
6. **performance_bonus**（绩效奖金）表中没有 project_id 字段，不受影响
7. 建议先在**测试环境**验证全流程后再操作生产库
