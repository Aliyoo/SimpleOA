-- 「我的审批」列表性能优化：为 approval_flow 添加复合索引
-- 背景：列表页按 审批人+请求类型+状态 过滤并按 create_time 倒序分页；
--       报销单按 approver + request_type + reimbursement_request 做"仅保留最新一条"去重。
-- 在生产 MySQL 上执行一次即可（若索引已存在会报 1061，可忽略，或用下面的 EXISTS 判断）。

CREATE INDEX idx_af_approver_type_status_ctime
    ON approval_flow (approver_id, request_type, status, create_time);

CREATE INDEX idx_af_approver_type_reimb_ctime
    ON approval_flow (approver_id, request_type, reimbursement_request_id, create_time);
