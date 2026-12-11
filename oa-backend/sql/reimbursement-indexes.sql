-- 报销列表性能优化：为 reimbursement_request 添加复合索引
-- 背景：列表页按 状态/申请人 过滤并按 create_time 倒序分页，
--       过去查询走内存分页（HHH000104）已改为 SQL 分页，需要这两个索引支撑。
-- 在生产 MySQL 上执行一次即可（若索引已存在会报 1061，可忽略，或用下面的 EXISTS 判断）。

CREATE INDEX idx_reimb_status_create_time
    ON reimbursement_request (status, create_time);

CREATE INDEX idx_reimb_applicant_create_time
    ON reimbursement_request (applicant_id, create_time);
