-- 回滚 V38__add_config_menu_group.sql：
-- 把年假规则配置/假期余额管理/工作日/节假日四个菜单挪回 OA办公(path 'oa')，
-- 恢复原名与排序，删除「配置管理」根菜单，并恢复假期余额菜单的 balance:view 绑定。
-- 幂等，可重复执行；一律按 path/name 定位。
-- 注意：menu.parent_id 外键是 ON DELETE CASCADE，必须先把子菜单挪走再删根菜单。
-- 说明：V38 新增的 workday/holiday 权限行、菜单行与 role_permission/menu_permission
-- 绑定本脚本刻意保留（工作日/节假日菜单挪回 OA办公后仍可用，无害残留，如确需删除请人工执行）。

-- 1. 四个子菜单挪回 OA办公（MySQL 不允许 UPDATE 直接子查询同表，用派生表包一层）
UPDATE menu
SET parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'oa' AND parent_id IS NULL) t),
    sort_order = 7
WHERE path = '/annual-leave-rules';

UPDATE menu
SET parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'oa' AND parent_id IS NULL) t),
    sort_order = 8
WHERE path = '/leave-balance';

UPDATE menu
SET name       = '工作日管理',
    parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'oa' AND parent_id IS NULL) t),
    sort_order = 9
WHERE path = '/workday-management';

UPDATE menu
SET name       = '节假日管理',
    parent_id  = (SELECT id FROM (SELECT id FROM menu WHERE path = 'oa' AND parent_id IS NULL) t),
    sort_order = 10
WHERE path = '/holiday-management';

-- 2. 删除「配置管理」根菜单（此时其下已无子菜单，不触发级联删除）
DELETE FROM menu WHERE path = 'config' AND parent_id IS NULL;

-- 3. 恢复后续根菜单排序（带当前值条件保证幂等）
UPDATE menu SET sort_order = 4 WHERE path = 'sys' AND parent_id IS NULL AND sort_order = 5;
UPDATE menu SET sort_order = 5 WHERE path = '/profile' AND parent_id IS NULL AND sort_order = 6;

-- 4. 恢复「假期余额管理」菜单与 balance:view 的绑定
INSERT IGNORE INTO menu_permission (menu_id, permission_id)
SELECT m.id, p.id
FROM menu m
JOIN permission p ON p.name = 'balance:view'
WHERE m.path = '/leave-balance';
