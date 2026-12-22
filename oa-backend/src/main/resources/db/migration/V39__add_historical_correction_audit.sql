-- 终态项目历史补录审计字段：只有管理员显式补录时才应写入 historical_correction=true 和原因。
ALTER TABLE work_time_record
ADD COLUMN historical_correction BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为终态项目历史补录',
ADD COLUMN correction_reason VARCHAR(500) NULL COMMENT '历史补录原因';

ALTER TABLE reimbursement_request
ADD COLUMN historical_correction BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为终态项目历史补录',
ADD COLUMN correction_reason VARCHAR(500) NULL COMMENT '历史补录原因';
