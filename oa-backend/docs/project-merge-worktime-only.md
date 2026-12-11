# 项目合并 - 工时记录专项操作指南

> 仅将 B、C、D 项目的工时记录合并到 A 项目，不涉及其他业务数据。

## 1. 表结构

```
work_time_record
├── id            BIGINT     主键
├── user_id       BIGINT     用户FK
├── project_id    BIGINT     项目FK（要变更的列）
├── work_type     VARCHAR    工作类型
├── date          DATE       工作日期
├── hours         DOUBLE     工时数
├── description   VARCHAR    描述
├── approved      BOOLEAN    是否审批
└── status        VARCHAR    审批状态
```

## 2. 执行前检查

**将 `2, 3, 4` 替换为 B、C、D 实际项目 ID，`1` 替换为 A 项目 ID。**

```sql
-- 查看各源项目工时记录数量和总工时
SELECT
    project_id   AS 项目ID,
    COUNT(*)     AS 记录数,
    SUM(hours)   AS 总工时,
    MIN(date)    AS 最早日期,
    MAX(date)    AS 最晚日期
FROM work_time_record
WHERE project_id IN (2, 3, 4)
GROUP BY project_id
ORDER BY project_id;

-- 查看目标项目当前工时概况
SELECT
    COUNT(*)   AS 当前记录数,
    SUM(hours) AS 当前总工时
FROM work_time_record
WHERE project_id = 1;
```

## 3. 执行合并

```sql
-- 开启事务
START TRANSACTION;

-- 将 BCD 项目的工时记录全部归属到 A 项目
UPDATE work_time_record
SET project_id = 1
WHERE project_id IN (2, 3, 4);

-- 确认无误后提交
COMMIT;

-- 如有问题，回滚
-- ROLLBACK;
```

## 4. 合并后校验

```sql
-- 确认源项目无残留
SELECT COUNT(*) AS 残留记录数
FROM work_time_record
WHERE project_id IN (2, 3, 4);
-- 预期: 0

-- 确认目标项目数据量 = 原有 + 合并进来
SELECT
    COUNT(*)   AS 合并后记录数,
    SUM(hours) AS 合并后总工时
FROM work_time_record
WHERE project_id = 1;
```

## 5. 注意事项

- **执行前备份数据库**
- `work_time_record` 表中 `project_id` 可为空，UPDATE 仅影响匹配记录
- 合并后前端工时统计、报表中 A 项目的工时会自动包含合并过来的数据
- 如需区分合并前后的工时来源，建议合并前在 `description` 中追加来源标记
