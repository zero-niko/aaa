ALTER TABLE t_book ADD COLUMN IF NOT EXISTS synopsis VARCHAR(2000);
ALTER TABLE t_book ADD COLUMN IF NOT EXISTS call_number VARCHAR(64);
ALTER TABLE t_book ADD COLUMN IF NOT EXISTS shelf VARCHAR(100);
ALTER TABLE t_book ADD COLUMN IF NOT EXISTS book_language VARCHAR(32);
ALTER TABLE t_book ADD COLUMN IF NOT EXISTS page_count INT;
ALTER TABLE t_book ADD COLUMN IF NOT EXISTS cover BLOB;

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
