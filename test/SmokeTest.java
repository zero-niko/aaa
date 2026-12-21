package com.hznu.library;

import com.hznu.library.dao.BorrowRecordDao;
import com.hznu.library.dao.impl.BorrowRecordDaoImpl;
import com.hznu.library.entity.Book;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.BorrowStatus;
import com.hznu.library.entity.Message;
import com.hznu.library.entity.MessageType;
import com.hznu.library.entity.Reader;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.service.BookQuery;
import com.hznu.library.service.BookService;
import com.hznu.library.service.BorrowService;
import com.hznu.library.service.MessageService;
import com.hznu.library.service.ReminderScheduler;
import com.hznu.library.service.UserService;
import com.hznu.library.util.DBUtil;
import com.hznu.library.util.BookCovers;
import com.hznu.library.util.LikePattern;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 冒烟测试：不依赖界面，直接验证业务层与数据访问层的规则。
 * 独立进程内使用临时 H2 内存库，退出后自动释放。
 *
 * 运行：java -cp "build;src/main/resources;lib/h2.jar" com.hznu.library.SmokeTest
 */
public class SmokeTest {

    private static int passed;
    private static int failed;
    private static final BookService bookService = new BookService();
    private static final BorrowService borrowService = new BorrowService();
    private static final BorrowRecordDao recordDao = new BorrowRecordDaoImpl();

    public static void main(String[] args) {
        DBUtil.initTestDatabase();
        UserService userService = new UserService();

        System.out.println("=== 1. 登录与密码 ===");
        User admin = userService.login("admin", "123456");
        check("管理员登录成功", admin != null && "ADMIN".equals(admin.getRole()));
        check("多态：管理员可借天数为 0", admin.getBorrowDays() == 0);
        expectFail("密码错误被拒绝", () -> userService.login("admin", "wrong"));
        expectFail("空用户名被拒绝", () -> userService.login("", "123456"));
        check("库中不存明文密码", !admin.getPassword().contains("123456"));

        User reader = userService.login("R001", "123456");
        check("读者登录返回 Reader 子类", reader instanceof Reader);
        check("读者可借天数 30", reader.getBorrowDays() == 30);

        System.out.println("=== 2. 通配符转换 ===");
        check("java* -> java%", "java%".equals(LikePattern.toLike("java*")));
        check("*编程* -> %编程%", "%编程%".equals(LikePattern.toLike("*编程*")));
        check("无通配符补前后 %", "%Java 编程%".equals(LikePattern.toLike("Java 编程")));
        check("100% 被转义", "%100\\%%".equals(LikePattern.toLike("100%")));
        check("a_b 被转义", "%a\\_b%".equals(LikePattern.toLike("a_b")));
        check("空输入返回 null", LikePattern.toLike("  ") == null);

        System.out.println("=== 3. 图书检索 ===");
        List<Book> r1 = bookService.search(new BookQuery("java*"));
        check("前缀查询只命中以 java 开头的书（" + r1.size() + " 条）",
                r1.size() == 1 && r1.get(0).getTitle().startsWith("Java"));
        List<Book> r2 = bookService.search(new BookQuery("*编程*"));
        check("包含查询命中 1 条", r2.size() == 1);
        List<Book> r3 = bookService.search(new BookQuery("%"));
        check("输入 % 不会返回全库", r3.size() == 0);
        check("count 与 list 一致", bookService.count(new BookQuery("*"))
                == bookService.search(new BookQuery("*").setPageSize(100)).size());
        check("大小写不敏感：JAVA* 也能命中", bookService.search(new BookQuery("JAVA*")).size() == 1);

        check("书名允许跳字", bookService.count(new BookQuery("红梦")) == 1);
        check("混合中英文且忽略大小写", bookService.count(new BookQuery("jAvA思想")) == 1);
        check("跨字段组合检索", bookService.count(new BookQuery("  曹雪芹　红楼  ")) == 1);
        check("组合词必须同时命中", bookService.count(new BookQuery("红楼 余华")) == 0);
        check("作者与出版社片段", bookService.count(new BookQuery("eck 机械")) == 1);
        check("带分隔符的 ISBN", bookService.count(new BookQuery("978-7-111 21382-6")) == 1);
        check("模糊查询分页", bookService.count(new BookQuery("算法")) == 2
                && bookService.search(new BookQuery("算法").setPageSize(1).setPage(2)).size() == 1);
        check("保留单字通配符", bookService.count(new BookQuery("红?梦")) == 1);
        check("下划线仍是普通字符", bookService.count(new BookQuery("红_梦")) == 0);
        expectFail("多本匹配时不自动借出", () -> bookService.resolveForLoan("算法"));
        check("唯一模糊结果可定位", "红楼梦".equals(bookService.resolveForLoan("红梦").getTitle()));

        check("默认模糊匹配", bookService.count(new BookQuery("红楼")) == 1);
        check("精确模式排除片段", bookService.count(new BookQuery("红楼").setFuzzy(false)) == 0);
        check("精确模式保留内部空格并忽略大小写", bookService.search(
                new BookQuery(" java 编程思想 ").setFuzzy(false)).size() == 1);
        check("精确模式作者全名", bookService.count(new BookQuery("曹雪芹").setFuzzy(false)) == 1);
        check("精确模式不解释通配符", bookService.count(new BookQuery("红*").setFuzzy(false)) == 0);
        check("空查询保留全部书目", bookService.count(new BookQuery("").setFuzzy(false))
                == bookService.count(new BookQuery()));
        System.out.println("=== 4. 借书 ===");
        Book javaBook = r1.get(0);
        int readerId = reader.getUserId();
        int stockBefore = bookService.findById(javaBook.getBookId()).getAvailableCount();
        BorrowRecord rec = borrowService.borrow(readerId, javaBook.getBookId());
        check("借出后库存 -1", bookService.findById(javaBook.getBookId()).getAvailableCount() == stockBefore - 1);
        check("记录状态为借阅中", rec.getBorrowStatus() == BorrowStatus.BORROWED);
        check("应还日 = 借出日 + 30 天", rec.getDueDate().equals(LocalDate.now().plusDays(30)));
        expectFail("同一本书不能重复借", () -> borrowService.borrow(readerId, javaBook.getBookId()));

        System.out.println("=== 5. 借阅上限 ===");
        User limited = userService.login("R014", "123456");   // 上限 3 册
        int filled = borrowService.listByUser(limited.getUserId(), true).size();
        while (filled < limited.getMaxBorrow()) {
            Book target = firstBorrowable(limited.getUserId());
            if (target == null) {
                break;
            }
            borrowService.borrow(limited.getUserId(), target.getBookId());
            filled++;
        }
        check("读者已借满 " + limited.getMaxBorrow() + " 册", filled == limited.getMaxBorrow());
        Book extra = firstBorrowable(limited.getUserId());
        if (extra != null) {
            expectFail("超过上限被拒绝", () -> borrowService.borrow(limited.getUserId(), extra.getBookId()));
        }

        System.out.println("=== 6. 还书与罚金 ===");
        int beforeReturn = bookService.findById(javaBook.getBookId()).getAvailableCount();
        BigDecimal fine = borrowService.returnBook(rec.getRecordId(), readerId);
        check("还书后库存 +1", bookService.findById(javaBook.getBookId()).getAvailableCount() == beforeReturn + 1);
        check("按期归还罚金为 0", fine.compareTo(BigDecimal.ZERO) == 0);
        expectFail("重复还书被拒绝", () -> borrowService.returnBook(rec.getRecordId(), readerId));

        System.out.println("=== 7. 逾期与罚金 ===");
        BorrowRecord overdue = borrowService.borrow(readerId, javaBook.getBookId());
        overdue.setBorrowDate(LocalDate.now().minusDays(40));
        overdue.setDueDate(LocalDate.now().minusDays(10));
        recordDao.update(overdue);   // 改成 10 天前应还，模拟逾期
        BorrowRecord loaded = recordDao.findByRecordId(overdue.getRecordId());
        check("逾期天数 = 10", loaded.overdueDays() == 10);
        check("罚金 = 2.00", loaded.calcFine().compareTo(new BigDecimal("2.00")) == 0);
        check("逾期扫描更新了记录", borrowService.markOverdue() >= 1);
        check("状态已置为逾期",
                recordDao.findByRecordId(overdue.getRecordId()).getBorrowStatus() == BorrowStatus.OVERDUE);
        BorrowRecord scanned = recordDao.findByRecordId(overdue.getRecordId());
        scanned.setFine(new BigDecimal("0.20"));
        recordDao.update(scanned);
        BigDecimal preview = recordDao.findByRecordId(scanned.getRecordId()).displayFine();
        check("跨日预览实时计费，忽略旧罚金", preview.compareTo(new BigDecimal("2.00")) == 0);
        BigDecimal overdueFine = borrowService.returnBook(overdue.getRecordId(), readerId);
        check("逾期归还罚金 2.00", overdueFine.compareTo(new BigDecimal("2.00")) == 0);

        check("预览、结算与历史记录金额相同", preview.compareTo(overdueFine) == 0
                && recordDao.findByRecordId(overdue.getRecordId()).displayFine().compareTo(preview) == 0);

        Book another = firstBorrowable(readerId);
        BorrowRecord longOverdue = borrowService.borrow(readerId, another.getBookId());
        longOverdue.setBorrowDate(LocalDate.now().minusDays(300));
        longOverdue.setDueDate(LocalDate.now().minusDays(200));
        recordDao.update(longOverdue);
        check("罚金封顶 20.00", recordDao.findByRecordId(longOverdue.getRecordId())
                .calcFine().compareTo(new BigDecimal("20.00")) == 0);
        check("管理员可代读者归还", borrowService.returnBook(longOverdue.getRecordId(), admin.getUserId())
                .compareTo(new BigDecimal("20.00")) == 0);

        System.out.println("=== 8. 图书增删改 ===");
        Book newBook = new Book("9780000000001", "测试图书", "测试作者", "测试出版社", 1,
                new BigDecimal("10.00"), 2);
        var catalog = bookService.search(new BookQuery().setPageSize(100));
        check("示例书目均有简介", catalog.size() == 13 && catalog.stream()
                .allMatch(b -> b.getSynopsis() != null && !b.getSynopsis().isBlank()));
        check("详情包含分类", bookService.findById(javaBook.getBookId()).getCategoryName() != null);
        newBook.setCallNumber("TP312/A-01");
        newBook.setShelf("二楼 A 架");
        newBook.setLanguage("中文");
        newBook.setPages(256);
        newBook.setSynopsis("第一段\n第二段");
        String generated = BookCovers.dataUrl(newBook);
        byte[] jpeg = BookCovers.normalize(java.util.Base64.getDecoder()
                .decode(generated.substring(generated.indexOf(',') + 1)));
        newBook.setCover(jpeg);
        bookService.addBook(newBook);
        Book detail = bookService.findById(newBook.getBookId());
        check("按索书号查找", bookService.count(new BookQuery("TP312/A-01")) == 1);
        check("简介与位置保存", detail.getSynopsis().equals(newBook.getSynopsis())
                && detail.getShelf().equals(newBook.getShelf()));
        check("语种、页数与索书号保存", detail.getPages() == 256
                && "中文".equals(detail.getLanguage()) && "TP312/A-01".equals(detail.getCallNumber()));
        check("封面保存与读取", java.util.Arrays.equals(jpeg, detail.getCover()));
        expectFail("拒绝无效图片", () -> BookCovers.normalize(new byte[]{1, 2}));
        detail.setPages(-1);
        expectFail("拒绝负数页数", () -> bookService.updateBook(detail));
        detail.setPages(120);
        detail.setSynopsis("长".repeat(2001));
        expectFail("拒绝过长简介", () -> bookService.updateBook(detail));
        check("新增图书成功", newBook.getBookId() > 0);
        expectFail("ISBN 重复被拒绝", () -> bookService.addBook(
                new Book("9780000000001", "另一本", "x", "y", 1, BigDecimal.ONE, 1)));

        newBook.setTotalCount(4);
        bookService.updateBook(newBook);
        Book updated = bookService.findById(newBook.getBookId());
        check("改总册数后可借数同步为 4", updated.getAvailableCount() == 4 && updated.getTotalCount() == 4);

        updated.setCover(null);
        updated.setSynopsis("新简介");
        bookService.updateBook(updated);
        Book revised = bookService.findById(newBook.getBookId());
        check("恢复默认封面并修改简介", revised.getCover() == null && "新简介".equals(revised.getSynopsis()));
        expectFail("删除有借阅历史的图书被拒绝", () -> bookService.deleteBook(javaBook.getBookId()));
        bookService.deleteBook(newBook.getBookId());
        check("删除无历史图书成功", bookService.findById(newBook.getBookId()) == null);

        System.out.println("=== 9. 统计 ===");
        check("馆藏总册数 > 0", bookService.totalCopies() > 0);
        check("借阅排行有数据", !borrowService.rank(5).isEmpty());
        check("近 7 日数组长度为 7", borrowService.last7Days().length == 7);
        check("今日借出 >= 0", borrowService.countToday() >= 0);
        check("分类下拉有数据", !bookService.categories().isEmpty());

        System.out.println();
        System.out.println("=== 双端同步 ===");
        var secondClient = new BookService();
        var revision = DBUtil.revision();
        Book synced = new Book("9780000000002", "同步测试", "测试", "测试", 1, BigDecimal.ONE, 2);
        bookService.addBook(synced);
        check("写入后数据版本改变", DBUtil.revision() != revision);
        check("另一端能读到新书", secondClient.findById(synced.getBookId()) != null);
        revision = DBUtil.revision();
        check("只读查询不触发刷新", secondClient.count(new BookQuery()) > 0 && revision == DBUtil.revision());
        secondClient.deleteBook(synced.getBookId());
        check("另一端删除后同步消失", bookService.findById(synced.getBookId()) == null);

        System.out.println("=== 10. 修改与确认密码 ===");
        int uid = reader.getUserId();
        expectFail("当前密码错误", () -> userService.changePassword(uid, "wrong", "abcdef", "abcdef"));
        expectFail("未填写确认密码", () -> userService.changePassword(uid, "123456", "abcdef", ""));
        expectFail("确认密码不一致", () -> userService.changePassword(uid, "123456", "abcdef", "abcdeF"));
        expectFail("密码过短", () -> userService.changePassword(uid, "123456", "123", "123"));
        expectFail("新旧密码相同", () -> userService.changePassword(uid, "123456", "123456", "123456"));
        check("失败后原密码仍有效", userService.login("R001", "123456").getUserId() == uid);
        userService.changePassword(uid, "123456", "abcdef", "abcdef");
        expectFail("修改后旧密码失效", () -> userService.login("R001", "123456"));
        check("读者可用新密码登录", userService.login("R001", "abcdef").getUserId() == uid);
        userService.changePassword(admin.getUserId(), "123456", "abc123", "abc123");
        check("管理员可用新密码登录", "ADMIN".equals(userService.login("admin", "abc123").getRole()));
        Reader fresh = new Reader();
        fresh.setUsername("R999");
        fresh.setReaderNo("R999");
        fresh.setRealName("测试读者");
        expectFail("初始密码确认错误", () -> userService.register(fresh, "654321", "123456"));
        userService.register(fresh, "654321", "654321");
        check("确认初始密码后成功创建读者", userService.login("R999", "654321").getUserId() == fresh.getUserId());

        System.out.println("=== 11. 读者自助借书与消息 ===");
        MessageService messageService = new MessageService();
        int freshId = fresh.getUserId();
        int unread0 = messageService.countUnread(freshId);

        userService.toggleStatus(freshId, false);
        Book earlyBook = firstBorrowable(freshId);
        expectFail("停用读者不能自助借书",
                () -> borrowService.borrow(freshId, earlyBook.getBookId()));
        userService.toggleStatus(freshId, true);

        Book selfBook = firstBorrowable(freshId);
        expectFail("管理员不能作为借阅人",
                () -> borrowService.borrow(admin.getUserId(), selfBook.getBookId()));

        int selfStockBefore = bookService.findById(selfBook.getBookId()).getAvailableCount();
        BorrowRecord selfRec = borrowService.borrow(freshId, selfBook.getBookId());
        check("读者可以自助借书", selfRec.getRecordId() > 0 && selfRec.getUserId() == freshId);
        check("自助借书后库存减一",
                bookService.findById(selfBook.getBookId()).getAvailableCount() == selfStockBefore - 1);
        check("借书后生成一条未读消息", messageService.countUnread(freshId) == unread0 + 1);
        List<Message> inbox = messageService.listByUser(freshId, false);
        Message borrowMsg = inbox.get(0);
        check("最新消息为借阅成功", borrowMsg.getMessageType() == MessageType.BORROW
                && "借阅成功".equals(borrowMsg.getTitle()));
        check("消息内容包含应还日期", borrowMsg.getContent().contains(selfRec.getDueDate().toString()));
        check("借阅消息关联借阅记录",
                borrowMsg.getRelatedRecordId() != null
                        && borrowMsg.getRelatedRecordId() == selfRec.getRecordId());
        expectFail("同一本书不能重复自助借阅",
                () -> borrowService.borrow(freshId, selfBook.getBookId()));
        expectFail("不能替他人标记消息",
                () -> messageService.markRead(borrowMsg.getMessageId(), reader.getUserId()));
        check("只看未读筛选有效",
                messageService.listByUser(freshId, true).size() == messageService.countUnread(freshId));

        expectFail("拒绝其他读者代还", () -> borrowService.returnBook(selfRec.getRecordId(), readerId));
        check("拒绝代还后记录、库存和回执不变", recordDao.findByRecordId(selfRec.getRecordId()).isActive()
                && bookService.findById(selfBook.getBookId()).getAvailableCount() == selfStockBefore - 1
                && messageService.countUnread(freshId) == unread0 + 1);
        BigDecimal selfFine = borrowService.returnBook(selfRec.getRecordId(), freshId);
        check("自助归还按期无罚金", selfFine.compareTo(BigDecimal.ZERO) == 0);
        check("归还后生成归还消息", messageService.countUnread(freshId) == unread0 + 2);
        check("最新消息为归还成功",
                messageService.listByUser(freshId, false).get(0).getMessageType() == MessageType.RETURN);

        BorrowRecord overdueRec = borrowService.borrow(freshId, selfBook.getBookId());
        check("再次借阅后未读数增加", messageService.countUnread(freshId) == unread0 + 3);
        overdueRec.setBorrowDate(LocalDate.now().minusDays(40));
        overdueRec.setDueDate(LocalDate.now().minusDays(10));
        recordDao.update(overdueRec);
        ReminderScheduler.ScanResult scan = ReminderScheduler.scanNow();
        check("扫描将借阅置为逾期", scan.markedOverdue() >= 1);
        check("扫描生成逾期提醒消息", scan.newMessages() >= 1);
        check("读者收到逾期提醒", messageService.listByUser(freshId, false).stream()
                .anyMatch(m -> m.getMessageType() == MessageType.OVERDUE
                        && m.getRelatedRecordId() == overdueRec.getRecordId()));
        int unreadAfterScan = messageService.countUnread(freshId);
        check("逾期后共有四条未读消息", unreadAfterScan == unread0 + 4);
        check("未读筛选返回全部未读",
                messageService.listByUser(freshId, true).size() == unreadAfterScan);
        check("重复扫描不产生重复提醒", messageService.generateOverdueMessages() == 0);
        check("重复扫描后未读数不变",
                messageService.countUnread(freshId) == unreadAfterScan);

        long revisionBeforeRead = DBUtil.revision();
        messageService.markRead(borrowMsg.getMessageId(), freshId);
        check("消息已读触发同步版本变化", DBUtil.revision() != revisionBeforeRead);
        check("标记已读后未读数减一",
                messageService.countUnread(freshId) == unreadAfterScan - 1);
        int changed = messageService.markAllRead(freshId);
        check("全部已读会清空未读数", changed > 0 && messageService.countUnread(freshId) == 0);
        check("已读后历史消息仍保留",
                messageService.listByUser(freshId, false).size() == unread0 + 4);

        System.out.println("通过 " + passed + " 项，失败 " + failed + " 项");
        if (failed > 0) {
            System.exit(1);
        }
    }

    /** 找一本该读者没借过、且还有库存的书 */
    private static Book firstBorrowable(int userId) {
        List<BorrowRecord> active = borrowService.listByUser(userId, true);
        return bookService.search(new BookQuery().setOnlyAvailable(true).setPageSize(100)).stream()
                .filter(b -> active.stream().noneMatch(x -> x.getBookId() == b.getBookId()))
                .findFirst().orElse(null);
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
            System.out.println("  [PASS] " + name);
        } else {
            failed++;
            System.out.println("  [FAIL] " + name);
        }
    }

    private static void expectFail(String name, Runnable action) {
        try {
            action.run();
            failed++;
            System.out.println("  [FAIL] " + name + "（本应失败却成功了）");
        } catch (BizException e) {
            passed++;
            System.out.println("  [PASS] " + name + " -> " + e.getMessage());
        }
    }
}
