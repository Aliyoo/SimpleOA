-- V34: 新增费用类别“AI耗材费”（第14类）
-- 实际的费用类别校验在应用层控制（ExpenseCategory 常量类），本脚本同步更新参考表与版本记录

INSERT INTO expense_category_reference (category_name, description, display_order)
VALUES ('AI耗材费', 'AI模型调用、算力租用、AI工具订阅等费用', 14);

-- 更新系统配置中的费用类别版本
INSERT INTO system_config (config_key, config_value, description, created_time)
VALUES ('expense_category_version', 'v2.1', '费用类别版本：新增AI耗材费，共14种类别', CURRENT_TIMESTAMP)
ON DUPLICATE KEY UPDATE
    config_value = 'v2.1',
    description = '费用类别版本：新增AI耗材费，共14种类别',
    updated_time = CURRENT_TIMESTAMP;
