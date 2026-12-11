-- V31: 添加2026年节假日数据
-- 作者：工作日管理系统
-- 日期：2026-01-21
-- 数据来源：国务院办公厅关于2026年部分节假日安排的通知

-- ========================================
-- 2026年法定节假日数据
-- ========================================

-- 元旦：1月1日-1月3日，共3天
INSERT IGNORE INTO holiday (date, name, type, description) VALUES
('2026-01-01', '元旦', 'PUBLIC', '法定节假日'),
('2026-01-02', '元旦', 'PUBLIC', '法定节假日'),
('2026-01-03', '元旦', 'PUBLIC', '法定节假日');

-- 春节：2月15日-2月23日，共9天（农历腊月二十八至正月初七）
INSERT IGNORE INTO holiday (date, name, type, description) VALUES
('2026-02-15', '春节', 'PUBLIC', '法定节假日（农历腊月二十八）'),
('2026-02-16', '春节', 'PUBLIC', '法定节假日（农历腊月二十九）'),
('2026-02-17', '春节', 'PUBLIC', '法定节假日（农历除夕）'),
('2026-02-18', '春节', 'PUBLIC', '法定节假日（农历正月初一）'),
('2026-02-19', '春节', 'PUBLIC', '法定节假日（农历正月初二）'),
('2026-02-20', '春节', 'PUBLIC', '法定节假日（农历正月初三）'),
('2026-02-21', '春节', 'PUBLIC', '法定节假日（农历正月初四）'),
('2026-02-22', '春节', 'PUBLIC', '法定节假日（农历正月初五）'),
('2026-02-23', '春节', 'PUBLIC', '法定节假日（农历正月初六）');

-- 清明节：4月4日-4月6日，共3天
INSERT IGNORE INTO holiday (date, name, type, description) VALUES
('2026-04-04', '清明节', 'PUBLIC', '法定节假日'),
('2026-04-05', '清明节', 'PUBLIC', '法定节假日'),
('2026-04-06', '清明节', 'PUBLIC', '法定节假日');

-- 劳动节：5月1日-5月5日，共5天
INSERT IGNORE INTO holiday (date, name, type, description) VALUES
('2026-05-01', '劳动节', 'PUBLIC', '法定节假日'),
('2026-05-02', '劳动节', 'PUBLIC', '法定节假日'),
('2026-05-03', '劳动节', 'PUBLIC', '法定节假日'),
('2026-05-04', '劳动节', 'PUBLIC', '法定节假日'),
('2026-05-05', '劳动节', 'PUBLIC', '法定节假日');

-- 端午节：6月19日-6月21日，共3天
INSERT IGNORE INTO holiday (date, name, type, description) VALUES
('2026-06-19', '端午节', 'PUBLIC', '法定节假日'),
('2026-06-20', '端午节', 'PUBLIC', '法定节假日'),
('2026-06-21', '端午节', 'PUBLIC', '法定节假日');

-- 中秋节：9月25日-9月27日，共3天
INSERT IGNORE INTO holiday (date, name, type, description) VALUES
('2026-09-25', '中秋节', 'PUBLIC', '法定节假日'),
('2026-09-26', '中秋节', 'PUBLIC', '法定节假日'),
('2026-09-27', '中秋节', 'PUBLIC', '法定节假日');

-- 国庆节：10月1日-10月7日，共7天
INSERT IGNORE INTO holiday (date, name, type, description) VALUES
('2026-10-01', '国庆节', 'PUBLIC', '法定节假日'),
('2026-10-02', '国庆节', 'PUBLIC', '法定节假日'),
('2026-10-03', '国庆节', 'PUBLIC', '法定节假日'),
('2026-10-04', '国庆节', 'PUBLIC', '法定节假日'),
('2026-10-05', '国庆节', 'PUBLIC', '法定节假日'),
('2026-10-06', '国庆节', 'PUBLIC', '法定节假日'),
('2026-10-07', '国庆节', 'PUBLIC', '法定节假日');

-- ========================================
-- 2026年调休补班工作日数据
-- ========================================

-- 元旦调休：1月4日（周日）上班
INSERT IGNORE INTO workday (date, description, work_type) VALUES
('2026-01-04', '元旦调休补班', 'MAKEUP');

-- 春节调休：2月14日（周六）、2月28日（周六）上班
INSERT IGNORE INTO workday (date, description, work_type) VALUES
('2026-02-14', '春节调休补班', 'MAKEUP'),
('2026-02-28', '春节调休补班', 'MAKEUP');

-- 劳动节调休：5月9日（周六）上班
INSERT IGNORE INTO workday (date, description, work_type) VALUES
('2026-05-09', '劳动节调休补班', 'MAKEUP');

-- 国庆节调休：9月20日（周日）、10月10日（周六）上班
INSERT IGNORE INTO workday (date, description, work_type) VALUES
('2026-09-20', '国庆节调休补班', 'MAKEUP'),
('2026-10-10', '国庆节调休补班', 'MAKEUP');
