package com.hznu.library.ui.console;

import com.hznu.library.entity.Book;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.Message;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookQuery;
import com.hznu.library.service.BookService;
import com.hznu.library.service.BorrowService;
import com.hznu.library.service.MessageService;
import com.hznu.library.service.UserService;
import com.hznu.library.util.InputUtil;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 控制台表示层：验证业务逻辑用，也可在没有图形环境时使用。
 *
 * 与 Swing 界面共用同一套 Service —— 这正是分层架构的意义：
 * 换表示层不需要改一行业务代码。
 */
public class ConsoleApp {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter MSG_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final UserService userService = new UserService();
    private final BookService bookService = new BookService();
    private final BorrowService borrowService = new BorrowService();
    private final MessageService messageService = new MessageService();

    public void run() {
        banner();
        User user = login();
        if (user == null) {
            return;
        }
        if ("ADMIN".equals(user.getRole())) {
            adminLoop(user);
        } else {
            readerLoop(user);
        }
        System.out.println("\n已退出，再见。");
    }

    private void banner() {
        System.out.println("========================================");
        System.out.println("           图书管理系统（控制台）");
        System.out.println("========================================");
    }

    private User login() {
        while (true) {
            String username = InputUtil.readLine("用户名（直接回车退出）：");
            if (username.isEmpty()) {
                return null;
            }
            String password = InputUtil.readPassword("密码：");
            try {
                User user = userService.login(username, password);
                System.out.println("登录成功：" + user.displayName());
                return user;
            } catch (BizException e) {
                System.out.println("  ✗ " + e.getMessage());
            } catch (DataAccessException e) {
                System.out.println("  ✗ 数据库不可用：" + e.getMessage());
                return null;
            }
        }
    }

    private void adminLoop(User user) {
        while (true) {
            System.out.println();
            System.out.println("--- 管理员菜单 ---");
            System.out.println(" 1. 图书查询");
            System.out.println(" 2. 借书办理");
            System.out.println(" 3. 还书办理");
            System.out.println(" 4. 在借记录");
            System.out.println(" 5. 逾期清单");
            System.out.println(" 6. 借阅排行");
            System.out.println(" 7. 修改密码");
            System.out.println(" 0. 退出");
            int choice = InputUtil.readInt("请选择：");
            switch (choice) {
                case 1 -> searchBooks();
                case 2 -> borrow();
                case 3 -> returnBook();
                case 4 -> printRecords(borrowService.listActive(), true);
                case 5 -> printRecords(borrowService.listOverdue(), true);
                case 6 -> printRank();
                case 7 -> changePassword(user);
                case 0 -> {
                    return;
                }
                default -> System.out.println("  无此选项");
            }
        }
    }

    private void readerLoop(User user) {
        while (true) {
            System.out.println();
            System.out.println("--- 读者菜单 · " + user.getRealName() + " ---");
            System.out.println(" 1. 图书查询");
            System.out.println(" 2. 自助借书");
            System.out.println(" 3. 我的借阅");
            System.out.println(" 4. 还书");
            System.out.println(" 5. 消息中心");
            System.out.println(" 7. 修改密码");
            System.out.println(" 0. 退出");
            int choice = InputUtil.readInt("请选择：");
            switch (choice) {
                case 1 -> searchBooks();
                case 2 -> selfBorrow(user);
                case 3 -> printRecords(borrowService.listByUser(user.getUserId(), false), false);
                case 4 -> {
                    List<BorrowRecord> mine = borrowService.listByUser(user.getUserId(), true);
                    if (mine.isEmpty()) {
                        System.out.println("  当前没有在借图书");
                        break;
                    }
                    printRecords(mine, false);
                    long id = InputUtil.readLong("输入要归还的记录号（0 取消）：");
                    if (id > 0) {
                        doReturn(id);
                    }
                }
                case 5 -> showMessages(user);
                case 7 -> changePassword(user);
                case 0 -> {
                    return;
                }
                default -> System.out.println("  无此选项");
            }
        }
    }

    private void changePassword(User user) {
        String current = InputUtil.readPassword("当前密码（回车取消）：");
        if (current.isEmpty()) return;
        String password = InputUtil.readPassword("新密码（至少 6 位）：");
        String confirm = InputUtil.readPassword("确认新密码：");
        try {
            userService.changePassword(user.getUserId(), current, password, confirm);
            System.out.println("密码已修改，下次登录请使用新密码");
        } catch (BizException e) {
            System.out.println(e.getMessage());
        }
    }

    private void searchBooks() {
        String keyword = InputUtil.readLine("关键词（可用空格组合，如 红楼 曹雪芹，回车看全部）：");
        boolean fuzzy = keyword.isBlank() || !"n".equalsIgnoreCase(
                InputUtil.readLine("模糊匹配？输入 n 切换为精确匹配", "y"));
        BookQuery query = new BookQuery(keyword).setFuzzy(fuzzy).setPageSize(20);
        List<Book> list = bookService.search(query);
        System.out.println();
        System.out.printf("  %-4s %-14s %-28s %-16s %-8s %s%n",
                "编号", "ISBN", "书名", "作者", "分类", "可借");
        System.out.println("  " + "-".repeat(88));
        for (Book b : list) {
            System.out.printf("  %-4d %-14s %-28s %-16s %-8s %d/%d%n",
                    b.getBookId(), b.getIsbn(), cut(b.getTitle(), 26),
                    cut(b.getAuthor(), 14), b.getCategoryName() == null ? "-" : b.getCategoryName(),
                    b.getAvailableCount(), b.getTotalCount());
        }
        System.out.println("  共 " + list.size() + " 条");
    }

    private void borrow() {
        String card = InputUtil.readLine("读者卡号或姓名：");
        User reader = borrowService.findReader(card);
        if (reader == null) {
            System.out.println("  ✗ 未找到读者");
            return;
        }
        String kw = InputUtil.readLine("图书 ISBN 或书名（支持 * 通配符）：");
        try {
            Book book = bookService.resolveForLoan(kw);
            if (book == null) {
                System.out.println("  ✗ 未找到图书");
                return;
            }
            BorrowRecord record = borrowService.borrow(reader.getUserId(), book.getBookId());
            System.out.println("  ✓ 借出成功：《" + book.getTitle() + "》→ " + reader.getRealName()
                    + "，应还 " + record.getDueDate().format(FMT));
        } catch (BizException e) {
            System.out.println("  ✗ " + e.getMessage());
        }
    }

    /** 读者自助借书：借阅人固定为当前登录用户，不需要输入读者卡号。 */
    private void selfBorrow(User user) {
        String kw = InputUtil.readLine("图书 ISBN 或书名（支持 * 通配符）：");
        try {
            Book book = bookService.resolveForLoan(kw);
            if (book == null) {
                System.out.println("  ✗ 未找到图书");
                return;
            }
            String confirm = InputUtil.readLine("确认借阅《" + cut(book.getTitle(), 26) + "》？输入 y 确认：", "y");
            if (!"y".equalsIgnoreCase(confirm)) {
                return;
            }
            BorrowRecord record = borrowService.borrow(user.getUserId(), book.getBookId());
            System.out.println("  ✓ 自助借书成功：《" + book.getTitle() + "》，应还日期 "
                    + record.getDueDate().format(FMT));
        } catch (BizException e) {
            System.out.println("  ✗ " + e.getMessage());
        }
    }

    private void showMessages(User user) {
        List<Message> list = messageService.listByUser(user.getUserId(), false);
        if (list.isEmpty()) {
            System.out.println("  暂无消息");
            return;
        }
        int unread = messageService.countUnread(user.getUserId());
        System.out.println();
        System.out.printf("  %-6s %-10s %-18s %s%n", "状态", "类型", "时间", "标题");
        System.out.println("  " + "-".repeat(88));
        for (Message m : list) {
            String time = m.getCreateTime() == null ? "" : m.getCreateTime().format(MSG_FMT);
            System.out.printf("  %-6s %-10s %-18s %s%n",
                    m.isRead() ? "已读" : "未读", m.getTypeLabel(), time, cut(m.getTitle(), 30));
            System.out.println("       " + cut(m.getContent(), 100));
        }
        System.out.println("  共 " + list.size() + " 条，未读 " + unread + " 条");
        if (unread > 0) {
            String mark = InputUtil.readLine("输入 a 将全部消息标为已读，直接回车返回：");
            if ("a".equalsIgnoreCase(mark)) {
                messageService.markAllRead(user.getUserId());
                System.out.println("  ✓ 已全部标为已读");
            }
        }
    }

    private void returnBook() {
        long id = InputUtil.readLong("输入借阅记录号：");
        doReturn(id);
    }

    private void doReturn(long recordId) {
        try {
            BigDecimal fine = borrowService.returnBook(recordId);
            System.out.println("  ✓ 归还成功" + (fine.compareTo(BigDecimal.ZERO) > 0
                    ? "，收取罚金 " + fine.toPlainString() + " 元" : "，未产生罚金"));
        } catch (BizException e) {
            System.out.println("  ✗ " + e.getMessage());
        }
    }

    private void printRecords(List<BorrowRecord> list, boolean showReader) {
        System.out.println();
        if (list.isEmpty()) {
            System.out.println("  没有记录");
            return;
        }
        if (showReader) {
            System.out.printf("  %-8s %-12s %-24s %-12s %-12s %s%n",
                    "记录号", "读者", "图书", "借出日", "应还日", "状态");
        } else {
            System.out.printf("  %-8s %-24s %-12s %-12s %s%n",
                    "记录号", "图书", "借出日", "应还日", "状态");
        }
        System.out.println("  " + "-".repeat(84));
        for (BorrowRecord r : list) {
            String status = r.overdueDays() > 0 ? "逾期 " + r.overdueDays() + " 天" : r.getBorrowStatus().getLabel();
            if (showReader) {
                System.out.printf("  %-8d %-12s %-24s %-12s %-12s %s%n",
                        r.getRecordId(),
                        cut(r.getReaderName() + " " + r.getReaderNo(), 10),
                        cut(r.getBookTitle(), 22),
                        r.getBorrowDate() == null ? "" : r.getBorrowDate().format(FMT),
                        r.getDueDate() == null ? "" : r.getDueDate().format(FMT),
                        status);
            } else {
                System.out.printf("  %-8d %-24s %-12s %-12s %s%n",
                        r.getRecordId(), cut(r.getBookTitle(), 22),
                        r.getBorrowDate() == null ? "" : r.getBorrowDate().format(FMT),
                        r.getDueDate() == null ? "" : r.getDueDate().format(FMT),
                        status);
            }
        }
    }

    private void printRank() {
        List<java.util.Map<String, Object>> rank = borrowService.rank(10);
        System.out.println();
        System.out.println("  借阅排行：");
        int i = 1;
        for (java.util.Map<String, Object> row : rank) {
            System.out.println("   " + i++ + ". " + row.get("title") + "  " + row.get("cnt") + " 次");
        }
    }

    private String cut(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
