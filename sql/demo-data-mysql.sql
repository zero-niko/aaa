-- ============================================================
-- 图书管理系统 · 演示用借阅记录（可选）
-- 在 schema-mysql.sql + init-mysql.sql 之后执行：
--   mysql -u root -p < sql/demo-data-mysql.sql
--
-- 作用：让工作台、在借记录、逾期清单、借阅排行有真实数据可看。
-- 不执行也能正常使用，只是这些页面初始为空。
-- 日期按执行当天倒推，逾期天数随日期自动变化。
-- ============================================================

USE library_db;
SET NAMES utf8mb4;

-- R007 借《Java 编程思想》，20 天前借出，已逾期 10 天
INSERT INTO t_borrow_record (user_id, book_id, borrow_date, due_date, status)
VALUES (3, 1, DATE_SUB(CURDATE(), INTERVAL 20 DAY), DATE_SUB(CURDATE(), INTERVAL 10 DAY), 2);

-- R014 借《百年孤独》，5 天前借出，还有 25 天到期
INSERT INTO t_borrow_record (user_id, book_id, borrow_date, due_date, status)
VALUES (4, 5, DATE_SUB(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 25 DAY), 0);

-- R021 借《Effective Java》，45 天前借出，逾期 5 天后归还，罚金 2.00
INSERT INTO t_borrow_record (user_id, book_id, borrow_date, due_date, return_date, status, fine)
VALUES (5, 7, DATE_SUB(CURDATE(), INTERVAL 45 DAY), DATE_SUB(CURDATE(), INTERVAL 15 DAY),
        DATE_SUB(CURDATE(), INTERVAL 5 DAY), 1, 2.00);

-- R033 借《重构》，3 天前借出
INSERT INTO t_borrow_record (user_id, book_id, borrow_date, due_date, status)
VALUES (6, 12, DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_ADD(CURDATE(), INTERVAL 27 DAY), 0);

-- 在借的两本同步扣减可借数
UPDATE t_book SET available_count = available_count - 1 WHERE book_id IN (1, 5, 12);
