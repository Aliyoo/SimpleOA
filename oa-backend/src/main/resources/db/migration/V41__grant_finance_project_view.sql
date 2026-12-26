-- P2-B: 允许财务角色进入项目菜单/项目中心维护合同
-- 前置：V2 已创建 project:view 权限，V10 已创建 ROLE_FINANCE，V3 已建立项目菜单与 project:view 的映射。
-- project:view 只开放前端项目入口；合同财务资料的读写仍由后端对象级权限控制。

INSERT INTO role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM role r, permission p
WHERE r.name = 'ROLE_FINANCE'
AND p.name = 'project:view'
AND NOT EXISTS (
    SELECT 1 FROM role_permission rp
    WHERE rp.role_id = r.id AND rp.permission_id = p.id
);
