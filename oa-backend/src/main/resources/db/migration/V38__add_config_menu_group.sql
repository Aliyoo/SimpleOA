-- V38: 新增「配置管理」菜单分组
-- 将年假规则配置/假期余额管理/工作日配置/节假日配置四个菜单归入新分组，
-- 并补齐工作日/节假日的菜单行、权限与角色绑定（此前仅有路由，DB 无对应数据）。
-- 说明：项目无 Flyway，本脚本手工执行；全部幂等，可重复执行；
-- 不写死任何 id，一律按 path/name 定位（生产库可能有迁移之外的行）。
-- 回滚见 oa-backend/sql/rollback-config-menu-group.sql。

-- ============================================================
-- 1. 插入「配置管理」根菜单（不存在才插入，path 全表唯一）
-- ============================================================
INSERT INTO menu (name, path, component, parent_id, icon, sort_order, is_hidden, description)
SELECT '配置管理', 'config', NULL, NULL, 'SetUp', 4, FALSE, '配置管理模块'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM (SELECT 1 FROM menu WHERE path = 'config') t);

-- ============================================================
-- 2. 其后的根菜单 sort_order 顺延（带当前值条件，重复执行不会越改越大）
-- ============================================================
UPDATE menu SET sort_order = 5 WHERE path = 'sys' AND parent_id IS NULL AND sort_order = 4;
UPDATE menu SET sort_order = 6 WHERE path = '/profile' AND parent_id IS NULL AND sort_order = 5;

-- ============================================================
-- 3. 四个子菜单归入配置管理
--    备注：MySQL 不允许 UPDATE 时直接子查询同表，用派生表包一层
-- ============================================================
-- 年假规则配置（已有菜单行，改归属与排序）
UPDATE menu
SET parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'config' AND parent_id IS NULL) t),
    sort_order = 1
WHERE path = '/annual-leave-rules';

-- 假期余额管理（已有菜单行，改归属与排序）
UPDATE menu
SET parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'config' AND parent_id IS NULL) t),
    sort_order = 2
WHERE path = '/leave-balance';

-- 工作日配置（不存在则插入，已存在则纠正名称/归属/排序/组件/图标）
INSERT INTO menu (name, path, component, parent_id, icon, sort_order, is_hidden, description)
SELECT '工作日配置', '/workday-management', 'WorkdayManagement', c.id, 'Calendar', 3, FALSE, '工作日配置'
FROM (SELECT id FROM menu WHERE path = 'config' AND parent_id IS NULL) c
WHERE NOT EXISTS (SELECT 1 FROM (SELECT 1 FROM menu WHERE path = '/workday-management') t);

UPDATE menu
SET name       = '工作日配置',
    component  = 'WorkdayManagement',
    parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'config' AND parent_id IS NULL) t),
    icon       = 'Calendar',
    sort_order = 3
WHERE path = '/workday-management';

-- 节假日配置（同上）
INSERT INTO menu (name, path, component, parent_id, icon, sort_order, is_hidden, description)
SELECT '节假日配置', '/holiday-management', 'HolidayManagement', c.id, 'Calendar', 4, FALSE, '节假日配置'
FROM (SELECT id FROM menu WHERE path = 'config' AND parent_id IS NULL) c
WHERE NOT EXISTS (SELECT 1 FROM (SELECT 1 FROM menu WHERE path = '/holiday-management') t);

UPDATE menu
SET name       = '节假日配置',
    component  = 'HolidayManagement',
    parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'config' AND parent_id IS NULL) t),
    icon       = 'Calendar',
    sort_order = 4
WHERE path = '/holiday-management';

-- ============================================================
-- 4. 新增工作日/节假日功能权限（permission.name 有唯一约束，INSERT IGNORE 幂等）
-- ============================================================
INSERT IGNORE INTO permission (name, description, permission_type, resource, action, is_active)
VALUES
('workday:view', '查看工作日配置', 'FUNCTIONAL', 'WORKDAY', 'READ', TRUE),
('workday:add', '新增工作日配置', 'FUNCTIONAL', 'WORKDAY', 'CREATE', TRUE),
('workday:edit', '编辑工作日配置', 'FUNCTIONAL', 'WORKDAY', 'UPDATE', TRUE),
('workday:delete', '删除工作日配置', 'FUNCTIONAL', 'WORKDAY', 'DELETE', TRUE),
('holiday:view', '查看节假日配置', 'FUNCTIONAL', 'HOLIDAY', 'READ', TRUE),
('holiday:add', '新增节假日配置', 'FUNCTIONAL', 'HOLIDAY', 'CREATE', TRUE),
('holiday:edit', '编辑节假日配置', 'FUNCTIONAL', 'HOLIDAY', 'UPDATE', TRUE),
('holiday:delete', '删除节假日配置', 'FUNCTIONAL', 'HOLIDAY', 'DELETE', TRUE);

-- ============================================================
-- 5. 权限绑定到对应菜单（menu_permission 主键 (menu_id,permission_id)，INSERT IGNORE 幂等）
-- ============================================================
INSERT IGNORE INTO menu_permission (menu_id, permission_id)
SELECT m.id, p.id
FROM menu m
JOIN permission p ON p.permission_type = 'FUNCTIONAL' AND p.resource = 'WORKDAY'
WHERE m.path = '/workday-management';

INSERT IGNORE INTO menu_permission (menu_id, permission_id)
SELECT m.id, p.id
FROM menu m
JOIN permission p ON p.permission_type = 'FUNCTIONAL' AND p.resource = 'HOLIDAY'
WHERE m.path = '/holiday-management';

-- ============================================================
-- 6. 授权给管理员/HR 类角色（仅匹配实际存在的角色名；
--    role_permission 无 (role_id,permission_id) 唯一约束，用派生表反连接保证幂等）
-- ============================================================
INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM role r
JOIN permission p ON p.permission_type = 'FUNCTIONAL' AND p.resource IN ('WORKDAY', 'HOLIDAY')
LEFT JOIN (SELECT rp.role_id, rp.permission_id FROM role_permission rp) existing
  ON existing.role_id = r.id AND existing.permission_id = p.id
WHERE r.name IN ('ROLE_ADMIN', 'ADMIN', 'ROLE_HR_MANAGER', 'HR_MANAGER', 'ROLE_HR', 'HR')
  AND existing.role_id IS NULL;

-- ============================================================
-- 7. 收窄「假期余额管理」菜单可见性：
--    解除该菜单与 balance:view 的绑定，仅保留 balance:adjust/init/ 等操作权限可见
--    （员工角色的 balance:view 授予保留不动，其他页面/接口可能依赖）
-- ============================================================
DELETE mp FROM menu_permission mp
JOIN menu m ON mp.menu_id = m.id
JOIN permission p ON mp.permission_id = p.id
WHERE m.path = '/leave-balance'
  AND p.name = 'balance:view';

-- ============================================================
-- 验证查询（执行后人工核对，勿取消注释直接跑在生产）
-- ============================================================
-- 根菜单排序：
--   SELECT id, name, path, sort_order FROM menu WHERE parent_id IS NULL ORDER BY sort_order;
-- 配置管理子菜单树：
--   SELECT c.id, c.name, c.path, c.sort_order
--   FROM menu c JOIN menu p ON c.parent_id = p.id
--   WHERE p.path = 'config' ORDER BY c.sort_order;
-- 新权限与菜单绑定：
--   SELECT m.path, p.name FROM menu_permission mp
--   JOIN menu m ON mp.menu_id = m.id JOIN permission p ON mp.permission_id = p.id
--   WHERE m.path IN ('/workday-management', '/holiday-management', '/leave-balance')
--   ORDER BY m.path, p.name;
-- 角色授权情况：
--   SELECT r.name, COUNT(*) AS cnt FROM role_permission rp
--   JOIN role r ON rp.role_id = r.id JOIN permission p ON rp.permission_id = p.id
--   WHERE p.resource IN ('WORKDAY','HOLIDAY') GROUP BY r.name;
