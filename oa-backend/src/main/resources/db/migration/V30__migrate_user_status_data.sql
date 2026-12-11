-- 人员管理增强 - 数据迁移脚本
-- Requirements: 8.1, 8.2

-- 迁移用户状态数据
-- 将 enabled=1 的用户迁移为 ACTIVE 状态
UPDATE user 
SET personnel_status = 'ACTIVE' 
WHERE enabled = 1 AND personnel_status IS NULL;

-- 将 enabled=0 的用户迁移为 RESIGNED 状态
-- 同时设置离职日期为迁移执行日期
UPDATE user 
SET personnel_status = 'RESIGNED',
    resignation_date = CURRENT_DATE,
    resignation_reason = '系统迁移：原enabled=0用户'
WHERE enabled = 0 AND personnel_status IS NULL;

-- 确保所有用户都有状态值（处理可能的NULL情况）
UPDATE user 
SET personnel_status = 'ACTIVE' 
WHERE personnel_status IS NULL;

-- 初始化项目成员历史数据
-- 从现有的 project_user 关联表迁移数据
INSERT INTO project_member_history (project_id, user_id, join_date, is_current, created_at)
SELECT 
    pu.project_id,
    pu.user_id,
    COALESCE(p.start_date, CURRENT_DATE) AS join_date,
    TRUE AS is_current,
    CURRENT_TIMESTAMP AS created_at
FROM project_user pu
JOIN project p ON pu.project_id = p.id
WHERE NOT EXISTS (
    SELECT 1 FROM project_member_history pmh 
    WHERE pmh.project_id = pu.project_id 
    AND pmh.user_id = pu.user_id
);
