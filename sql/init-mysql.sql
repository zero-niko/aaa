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

-- 示例书目简介，仅补充原始书目。
UPDATE t_book SET synopsis='从对象、接口与继承讲起，结合示例讨论集合、异常处理、泛型和并发。读者可以沿着代码理解 Java 的设计选择，以及它们如何影响程序的可维护性。' WHERE isbn='9787111213826' AND title='Java 编程思想' AND synopsis IS NULL;
UPDATE t_book SET synopsis='从排序和搜索出发，逐步引入分治、动态规划、贪心策略与图算法。每个主题都围绕三个问题展开：算法为什么正确，需要多少时间，又要占用多少空间？' WHERE isbn='9787111547426' AND title='算法导论' AND synopsis IS NULL;
UPDATE t_book SET synopsis='一段程序从源代码变成运行中的进程，背后经历了什么？本书沿着程序执行的路径介绍机器指令、缓存、链接、虚拟内存和并发编程。' WHERE isbn='9787115428028' AND title='深入理解计算机系统' AND synopsis IS NULL;
UPDATE t_book SET synopsis='以贾府的盛衰为背景，围绕宝玉、黛玉、宝钗等人的际遇，描绘大观园内外的日常生活。诗词、宴饮与家族纷争交织，映照人物命运与礼教的冲突。' WHERE isbn='9787020002207' AND title='红楼梦' AND synopsis IS NULL;
UPDATE t_book SET synopsis='布恩迪亚家族在马孔多小镇繁衍数代。相似的名字与命运反复出现，战争、爱情和奇异事件在家族记忆中交叠，共同构成关于孤独与遗忘的故事。' WHERE isbn='9787544253994' AND title='百年孤独' AND synopsis IS NULL;
UPDATE t_book SET synopsis='从采集狩猎到农业社会，再到科学革命，作者以人类如何组织大规模合作为线索，讨论语言、货币、信仰与技术怎样塑造社会。' WHERE isbn='9787508647357' AND title='人类简史' AND synopsis IS NULL;
UPDATE t_book SET synopsis='通过一系列短小的编程建议，讨论如何设计易用的类和接口、处理对象生命周期、使用泛型，以及避免并发与异常处理中的常见错误。' WHERE isbn='9787121362217' AND title='Effective Java' AND synopsis IS NULL;
UPDATE t_book SET synopsis='围绕对象的创建、结构与协作，介绍常见面向对象设计模式。书中用具体场景解释每种模式解决的问题，以及它带来的灵活性和代价。' WHERE isbn='9787111641247' AND title='设计模式' AND synopsis IS NULL;
UPDATE t_book SET synopsis='将数据结构的实现与算法效率放在一起考察，涵盖线性表、树、散列表、优先队列和图。适合对照不同操作的时间成本，练习选择恰当的数据结构。' WHERE isbn='9787302513735' AND title='数据结构与算法分析' AND synopsis IS NULL;
UPDATE t_book SET synopsis='一位采集民歌的叙述者在田野里遇见老人福贵。随着福贵讲起家道变迁和亲人的离去，小说在平实的讲述中呈现普通人面对苦难时的坚韧。' WHERE isbn='9787532776870' AND title='活着' AND synopsis IS NULL;
UPDATE t_book SET synopsis='选取明代万历十五年这一时间切面，从皇帝、文官、将领和思想家的处境出发，考察个人选择与制度约束之间的张力。' WHERE isbn='9787108009821' AND title='万历十五年' AND synopsis IS NULL;
UPDATE t_book SET synopsis='以一段需要改进的代码为起点，演示如何在保持外部行为的同时逐步调整程序结构。书中介绍识别代码异味、拆分函数和改善命名的方法。' WHERE isbn='9787115479990' AND title='重构' AND synopsis IS NULL;
UPDATE t_book SET synopsis='从日常选择和机会成本切入，解释供给、需求、市场与公共政策，再把视角扩展到通货膨胀、失业和经济增长等宏观议题。' WHERE isbn='9787521700000' AND title='经济学原理' AND synopsis IS NULL;
