-- 清理未使用的数据库表
-- 此脚本删除所有未在代码中使用的表
-- 执行前请确保已备份数据库

-- ============================================
-- 警告：此操作将永久删除表及其数据
-- ============================================

-- 1. 删除 department 表（User表使用department字符串字段代替）
-- 该表虽在V1__init.sql中创建，但没有对应的Entity、Repository和Service
DROP TABLE IF EXISTS department;

-- 2. 删除 permission_function_mapping 表
-- 该表在V1__init.sql中创建，但没有对应的Entity和Repository
DROP TABLE IF EXISTS permission_function_mapping;

-- 3. 删除 permission_data_mapping 表
-- 该表在V1__init.sql中创建，但没有对应的Entity和Repository
DROP TABLE IF EXISTS permission_data_mapping;

-- 4. 删除 reimbursement_request_attachment 表
-- 该表在V1__init.sql中创建，但实际使用的是 reimbursement_attachments
DROP TABLE IF EXISTS reimbursement_request_attachment;

-- 5. 删除 annual_leave_rule_history 表
-- 该表在V17__create_annual_leave_rule_table.sql中创建，但没有对应的Entity和Repository
DROP TABLE IF EXISTS annual_leave_rule_history;

-- ============================================
-- 可选：删除 audit_log 表（根据需要决定是否删除）
-- audit_log表虽未在代码中使用，但可能用于审计功能预留
-- 如需删除，请取消下面的注释
-- ============================================
-- DROP TABLE IF EXISTS audit_log;

-- 验证表已删除
SELECT '清理完成' as message;
SHOW TABLES LIKE 'department';
SHOW TABLES LIKE 'permission_function_mapping';
SHOW TABLES LIKE 'permission_data_mapping';
SHOW TABLES LIKE 'reimbursement_request_attachment';
SHOW TABLES LIKE 'annual_leave_rule_history';
