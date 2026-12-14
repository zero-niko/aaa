-- ============================================================
-- 图书管理系统 · MySQL 初始数据
-- 执行：mysql -u root -p library_db < sql/init-mysql.sql
-- 演示账号密码均为 123456
-- ============================================================

USE library_db;
SET NAMES utf8mb4;


INSERT INTO t_category (name, sort_no) VALUES ('计算机', 1);
INSERT INTO t_category (name, sort_no) VALUES ('文学', 2);
INSERT INTO t_category (name, sort_no) VALUES ('历史', 3);
INSERT INTO t_category (name, sort_no) VALUES ('经济', 4);

INSERT INTO t_user (username, password, salt, real_name, role, reader_no, borrow_days, phone, max_borrow, status)
VALUES ('admin', '1adb13e7d9e1ee10bf63f2f7cdde016a08400aa7ca83d4fd705a12e5b26489e3', '00000000000000a1', '王老师', 'ADMIN', NULL, 0, '13800000000', 0, 1);

INSERT INTO t_user (username, password, salt, real_name, role, reader_no, borrow_days, phone, max_borrow, status)
VALUES ('R001', 'd276e551ea848338b42290ed83d99b050252f0493695422e0e0471b47f1315e0', '00000000000000r1', '李明', 'READER', 'R001', 30, '13900000001', 5, 1);

INSERT INTO t_user (username, password, salt, real_name, role, reader_no, borrow_days, phone, max_borrow, status)
VALUES ('R007', '8dbe2f3c8197b39bbfcadc5a3993f1c9870adb08906cdd02b1e7319c08aa69b4', '00000000000000r7', '陈昊', 'READER', 'R007', 30, '13900000007', 5, 1);

INSERT INTO t_user (username, password, salt, real_name, role, reader_no, borrow_days, phone, max_borrow, status)
VALUES ('R014', '8b2f4f50900a93fbf6edc4380413b8955c53219c0407f50599768841a7e04c35', '00000000000000r4', '张倩', 'READER', 'R014', 20, '13900000014', 3, 1);

INSERT INTO t_user (username, password, salt, real_name, role, reader_no, borrow_days, phone, max_borrow, status)
VALUES ('R021', '8e050eea2cf89c2cab7c0bef9ec782d46834b8b0a320894966c80b2ebb122ff3', '00000000000000r2', '周敏', 'READER', 'R021', 30, '13900000021', 5, 1);

INSERT INTO t_user (username, password, salt, real_name, role, reader_no, borrow_days, phone, max_borrow, status)
VALUES ('R033', '7645b7b2cfb28eedf909a514f46b369759944f41190d1fc012b65b8b5ea0444f', '00000000000000r3', '刘洋', 'READER', 'R033', 30, '13900000033', 5, 0);

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787111213826', 'Java 编程思想', 'Bruce Eckel', '机械工业出版社', 1, 108.00, 3, 3, '2007-06-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787111547426', '算法导论', 'Thomas H. Cormen', '机械工业出版社', 1, 128.00, 2, 2, '2013-01-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787115428028', '深入理解计算机系统', 'Randal E. Bryant', '人民邮电出版社', 1, 139.00, 2, 2, '2016-11-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787020002207', '红楼梦', '曹雪芹', '人民文学出版社', 2, 59.70, 5, 5, '1996-12-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787544253994', '百年孤独', '加西亚·马尔克斯', '南海出版公司', 2, 39.50, 2, 2, '2011-06-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787508647357', '人类简史', '尤瓦尔·赫拉利', '中信出版社', 3, 68.00, 3, 3, '2014-11-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787121362217', 'Effective Java', 'Joshua Bloch', '电子工业出版社', 1, 119.00, 1, 1, '2019-01-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787111641247', '设计模式', 'Erich Gamma', '机械工业出版社', 1, 79.00, 1, 1, '2019-03-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787302513735', '数据结构与算法分析', 'Mark Allen Weiss', '清华大学出版社', 1, 89.00, 4, 4, '2016-08-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787532776870', '活着', '余华', '上海文艺出版社', 2, 45.00, 6, 6, '2017-06-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787108009821', '万历十五年', '黄仁宇', '三联书店', 3, 28.00, 4, 4, '1997-05-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787115479990', '重构', 'Martin Fowler', '人民邮电出版社', 1, 99.00, 2, 2, '2019-02-01');

INSERT INTO t_book (isbn, title, author, publisher, category_id, price, total_count, available_count, publish_date)
VALUES ('9787521700000', '经济学原理', '曼昆', '中信出版社', 4, 128.00, 3, 3, '2020-09-01');
