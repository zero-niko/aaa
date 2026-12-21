package com.hznu.library.ui.swing;

import com.hznu.library.entity.Book;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookService;
import com.hznu.library.service.BorrowService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 借阅中心。管理员可代读者借出，读者可使用当前登录账号自助借书。
 * 归还与续借都走 Service，界面不做任何规则判断。
 */
public class BorrowPanel extends JPanel implements MainFrame.Refreshable {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final MainFrame frame;
    private final User session;
    private final BorrowService borrowService = new BorrowService();
    private final BookService bookService = new BookService();

    private final Widgets.Field readerField = new Widgets.Field("读者卡号 / 姓名", 14);
    private final Widgets.Field bookField = new Widgets.Field("图书 ISBN 或书名，支持 * 通配符", 22);
    private final BorrowModel model;
    private final Widgets.Table table;

    public BorrowPanel(MainFrame frame, User session) {
        this.frame = frame;
        this.session = session;
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 24, 16, 24));

        model = new BorrowModel(frame.isAdmin());
        table = new Widgets.Table(model);
        table.getColumnModel().getColumn(0).setPreferredWidth(76);
        if (frame.isAdmin()) table.getColumnModel().getColumn(1).setMinWidth(102);
        int bookCol = frame.isAdmin() ? 2 : 1;
        table.getColumnModel().getColumn(bookCol).setPreferredWidth(205);
        table.getColumnModel().getColumn(bookCol + 1).setMinWidth(100);
        table.getColumnModel().getColumn(bookCol + 2).setMinWidth(100);
        int actionColumn = model.getColumnCount() - 1;
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.getSelectedRow();
                int col = table.getSelectedColumn();
                if (row < 0) {
                    return;
                }
                if (col == bookCol && SwingUtilities.isLeftMouseButton(e)) {
                    BookDetailDialog.open(frame, model.getRow(row).getBookId(), null);
                } else if (e.getClickCount() == 1 && col == actionColumn) {
                    doReturn(model.getRow(row));
                } else if (e.getClickCount() == 2) {
                    doRenew(model.getRow(row));
                }
            }
        });

        if (frame.isAdmin()) {
            add(buildForm(), BorderLayout.NORTH);
        } else {
            add(buildReaderForm(), BorderLayout.NORTH);
        }

        Widgets.Card card = new Widgets.Card(new BorderLayout());
        String hint = "点书名查看详情 · 双击其他信息续借";
        card.add(Widgets.titled(frame.isAdmin() ? "在借记录" : "我的借阅", hint, Widgets.scroll(table)),
                BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);
    }

    private JPanel buildForm() {
        Widgets.Card form = new Widgets.Card(new BorderLayout());
        form.setPreferredSize(new Dimension(0, 146));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(8, 16, 0, 16));
        readerField.setPreferredSize(new Dimension(190, 34));
        bookField.setPreferredSize(new Dimension(285, 34));
        row.add(labeled("读者", readerField));
        row.add(labeled("图书", bookField));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        Widgets.Btn borrow = new Widgets.Btn("借出", true, Theme.PRIMARY);
        borrow.addActionListener(e -> doBorrow());
        buttons.add(borrow);
        row.add(labeled(" ", buttons));
        form.add(Widgets.titled("借书办理", "应还日期按读者可借天数自动计算", row), BorderLayout.CENTER);
        return form;
    }

    /** 读者端自助借书表单：借阅人固定为当前登录读者，不提供读者输入框。 */
    private JPanel buildReaderForm() {
        Widgets.Card form = new Widgets.Card(new BorderLayout());
        form.setPreferredSize(new Dimension(0, 146));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(8, 16, 0, 16));
        bookField.setPreferredSize(new Dimension(330, 34));
        row.add(labeled("图书", bookField));

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.setOpaque(false);
        Widgets.Btn borrow = new Widgets.Btn("借阅", true, Theme.PRIMARY);
        borrow.addActionListener(e -> doSelfBorrow());
        buttons.add(borrow);
        row.add(labeled(" ", buttons));
        form.add(Widgets.titled("自助借书", "使用当前登录账号借阅，应还日期按本人可借天数计算", row),
                BorderLayout.CENTER);
        return form;
    }

    private JPanel labeled(String label, JComponent component) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        if (label != null && !label.isEmpty()) {
            JLabel l = new JLabel(label);
            l.setFont(Theme.TINY);
            l.setForeground(Theme.MUTED);
            p.add(l, BorderLayout.NORTH);
        }
        p.add(component, BorderLayout.CENTER);
        return p;
    }

    @Override
    public void refresh() {
        try {
            List<BorrowRecord> rows = frame.isAdmin()
                    ? borrowService.listActive()
                    : borrowService.listByUser(session.getUserId(), false);
            model.setRows(rows);
        } catch (DataAccessException e) {
            frame.status().err("读取借阅记录失败：" + e.getMessage());
        }
    }

    /* ---------------- 业务动作 ---------------- */

    private void doBorrow() {
        String readerText = readerField.getText().trim();
        String bookText = bookField.getText().trim();
        if (readerText.isEmpty() || bookText.isEmpty()) {
            frame.status().err("请填写读者与图书");
            return;
        }
        try {
            User reader = borrowService.findReader(readerText);
            if (reader == null) {
                frame.status().err("未找到读者：" + readerText);
                return;
            }
            if (!"READER".equals(reader.getRole())) {
                frame.status().err("该账号是管理员，不能借书");
                return;
            }
            Book book = bookService.resolveForLoan(bookText);
            if (book == null) {
                frame.status().err("未找到图书：" + bookText);
                return;
            }
            BorrowRecord record = borrowService.borrow(reader.getUserId(), book.getBookId());
            frame.status().ok("《" + book.getTitle() + "》已借给 " + reader.getRealName()
                    + "，应还日期 " + record.getDueDate().format(FMT));
            bookField.setText("");
            refresh();
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        } catch (DataAccessException e) {
            frame.status().err("借书失败：" + e.getMessage());
        }
    }

    private void doSelfBorrow() {
        String bookText = bookField.getText().trim();
        if (bookText.isEmpty()) {
            frame.status().err("请填写图书 ISBN 或书名");
            return;
        }
        try {
            Book book = bookService.resolveForLoan(bookText);
            if (book == null) {
                frame.status().err("未找到图书：" + bookText);
                return;
            }
            String message = "图书：《" + book.getTitle() + "》\n"
                    + "借阅人：" + session.displayName() + "\n\n"
                    + "应还日期按本人可借天数计算，借阅成功后可在“消息中心”查看借阅回执。\n"
                    + "逾期将按每日 0.2 元计收罚金，单笔最高 20 元。";
            if (!ConfirmDialog.confirm(frame, "借阅确认", message, "确定借阅")) {
                return;
            }
            BorrowRecord record = borrowService.borrow(session.getUserId(), book.getBookId());
            frame.status().ok("《" + book.getTitle() + "》借阅成功，应还日期 "
                    + record.getDueDate().format(FMT));
            bookField.setText("");
            refresh();
            frame.refreshMessageBadge();
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        } catch (DataAccessException e) {
            frame.status().err("借书失败：" + e.getMessage());
        }
    }

    private void doReturn(BorrowRecord record) {
        if (record == null || !record.isActive()) {
            frame.status().err("该记录已归还");
            return;
        }
        StringBuilder message = new StringBuilder();
        message.append("图书：《").append(record.getBookTitle()).append("》\n");
        message.append("应还日期：").append(record.getDueDate().format(FMT)).append("\n");
        if (record.isOverdue()) {
            message.append("已逾期 ").append(record.overdueDays()).append(" 天，应缴罚金 ")
                    .append(record.displayFine().toPlainString()).append(" 元。\n");
        } else {
            message.append("当前按期归还，不会产生罚金。\n");
        }
        message.append("归还后图书库存将由系统自动恢复。");
        if (!ConfirmDialog.confirm(frame, "归还确认", message.toString(), "确定归还")) {
            return;
        }
        try {
            BigDecimal fine = borrowService.returnBook(record.getRecordId(), session.getUserId());
            frame.status().ok(fine.compareTo(BigDecimal.ZERO) > 0
                    ? "归还成功，收取罚金 " + fine.toPlainString() + " 元"
                    : "归还成功，未产生罚金");
            refresh();
            frame.refreshMessageBadge();
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        }
    }

    private void doRenew(BorrowRecord record) {
        if (record == null) {
            return;
        }
        if (!record.isActive()) {
            frame.status().err("该记录已归还，无需续借");
            return;
        }
        if (record.isOverdue()) {
            frame.status().err("已逾期，不能续借，请先归还");
            return;
        }
        if (record.getRenewCount() >= 1) {
            frame.status().err("每册只能续借一次");
            return;
        }
        LocalDate newDue = record.getDueDate().plusDays(15);
        String message = "图书：《" + record.getBookTitle() + "》\n"
                + "当前应还日期：" + record.getDueDate().format(FMT) + "\n"
                + "续借后应还日期：" + newDue.format(FMT) + "\n\n"
                + "每册只能续借一次。";
        if (!ConfirmDialog.confirm(frame, "续借确认", message, "确定续借")) {
            return;
        }
        try {
            LocalDate renewed = borrowService.renew(record.getRecordId());
            frame.status().ok("续借成功，新的应还日期 " + renewed.format(FMT));
            refresh();
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        }
    }

    /* ---------------- 表格模型 ---------------- */

    private static final class BorrowModel extends Widgets.ListModel<BorrowRecord> {
        private final boolean admin;

        BorrowModel(boolean admin) {
            this.admin = admin;
        }

        @Override
        protected String[] columns() {
            return admin
                    ? new String[]{"记录号", "读者", "图书", "借出日", "应还日", "逾期", "罚金", "操作"}
                    : new String[]{"记录号", "图书", "借出日", "应还日", "逾期", "罚金", "状态", "操作"};
        }

        @Override
        protected Object cell(BorrowRecord r, int column) {
            if (admin) {
                return switch (column) {
                    case 0 -> String.valueOf(r.getRecordId());
                    case 1 -> (r.getReaderName() == null ? "-" : r.getReaderName())
                            + (r.getReaderNo() == null ? "" : " " + r.getReaderNo());
                    case 2 -> r.getBookTitle();
                    case 3 -> r.getBorrowDate() == null ? "" : r.getBorrowDate().format(FMT);
                    case 4 -> r.getDueDate() == null ? "" : r.getDueDate().format(FMT);
                    case 5 -> r.overdueDays() > 0 ? r.overdueDays() + " 天" : "0 天";
                    case 6 -> r.displayFine().toPlainString();
                    case 7 -> r.isActive() ? "归还" : "已结束";
                    default -> "";
                };
            }
            return switch (column) {
                case 0 -> String.valueOf(r.getRecordId());
                case 1 -> r.getBookTitle();
                case 2 -> r.getBorrowDate() == null ? "" : r.getBorrowDate().format(FMT);
                case 3 -> r.getDueDate() == null ? "" : r.getDueDate().format(FMT);
                case 4 -> r.overdueDays() > 0 ? r.overdueDays() + " 天" : "0 天";
                case 5 -> r.displayFine().toPlainString();
                case 6 -> r.getBorrowStatus().getLabel();
                case 7 -> r.isActive() ? "归还" : "已结束";
                default -> "";
            };
        }
    }

    @Override
    public void addNotify() {
        super.addNotify();
        int overdueCol = frame.isAdmin() ? 5 : 4;
        int actionCol = model.getColumnCount() - 1;
        table.getColumnModel().getColumn(overdueCol).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean s,
                                                           boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                l.setBorder(new EmptyBorder(0, 12, 0, 12));
                l.setFont(Theme.BODY);
                l.setForeground(String.valueOf(v).startsWith("0") ? Theme.MUTED : Theme.DANGER);
                if (!s) {
                    l.setBackground(r % 2 == 0 ? Color.WHITE : Theme.ROW_ALT);
                }
                return l;
            }
        });
        table.getColumnModel().getColumn(actionCol).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean s,
                                                           boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                l.setBorder(new EmptyBorder(0, 12, 0, 12));
                l.setFont(Theme.font(12, Font.BOLD));
                boolean active = "归还".equals(v);
                l.setForeground(active ? Theme.PRIMARY : Theme.MUTED);
                if (!s) {
                    l.setBackground(r % 2 == 0 ? Color.WHITE : Theme.ROW_ALT);
                }
                return l;
            }
        });
    }
}
