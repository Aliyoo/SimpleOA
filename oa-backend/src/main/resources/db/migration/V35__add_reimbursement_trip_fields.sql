-- 为报销单增加出差行程信息（地点 + 时间段），差旅报销时填写
ALTER TABLE reimbursement_request
    ADD COLUMN IF NOT EXISTS destination VARCHAR(255) COMMENT '出差地点' AFTER title;

ALTER TABLE reimbursement_request
    ADD COLUMN IF NOT EXISTS trip_start DATE COMMENT '出差开始日期' AFTER destination;

ALTER TABLE reimbursement_request
    ADD COLUMN IF NOT EXISTS trip_end DATE COMMENT '出差结束日期' AFTER trip_start;
