package com.hznu.library.ui.swing;

import com.hznu.library.entity.Book;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookQuery;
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
 * 借阅办理。管理员可代读者借出，读者只看到自己的记录。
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
        int bookCol = frame.isAdmin() ? 2 : 1;
        table.getColumnModel().getColumn(bookCol).setPreferredWidth(250);
        int actionColumn = model.getColumnCount() - 1;
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.getSelectedRow();
                int col = table.getSelectedColumn();
                if (row < 0) {
                    return;
                }
                if (e.getClickCount() == 1 && col == actionColumn) {
                    doReturn(model.getRow(row));
                } else if (e.getClickCount() == 2) {
                    doRenew(model.getRow(row));
                }
            }
        });

        if (frame.isAdmin()) {
            add(buildForm(), BorderLayout.NORTH);
        }

        Widgets.Card card = new Widgets.Card(new BorderLayout());
        String hint = frame.isAdmin() ? "点“归还”办理归还 · 双击行续借" : "点“归还”办理归还 · 双击行续借";
        card.add(Widgets.titled(frame.isAdmin() ? "在借记录" : "我的借阅", hint, Widgets.scroll(table)),
                BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);
    }

    private JPanel buildForm() {
        Widgets.Card form = new Widgets.Card(new BorderLayout());
        form.setPreferredSize(new Dimension(0, 132));

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(8, 16, 0, 16));
        readerField.setPreferredSize(new Dimension(190, 34));
        bookField.setPreferredSize(new Dimension(330, 34));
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

    private JPanel labeled(String label, JComponent component) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        if (label != null && !label.isBlank()) {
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
            Book book = resolveBook(bookText);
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

    private Book resolveBook(String text) {
        List<Book> list = bookService.search(new BookQuery(text).setPageSize(20));
        if (list.isEmpty()) {
            return null;
        }
        return list.stream()
                .filter(b -> b.getIsbn() != null && b.getIsbn().equalsIgnoreCase(text))
                .findFirst()
                .orElse(list.get(0));
    }

    private void doReturn(BorrowRecord record) {
        if (record == null || !record.isActive()) {
            frame.status().err("该记录已归还");
            return;
        }
        String message = "确认归还《" + record.getBookTitle() + "》？";
        if (record.isOverdue()) {
            message += "\n已逾期 " + record.overdueDays() + " 天，应缴罚金 "
                    + record.calcFine().toPlainString() + " 元。";
        }
        int r = JOptionPane.showConfirmDialog(frame, message, "归还确认",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            BigDecimal fine = borrowService.returnBook(record.getRecordId());
            frame.status().ok(fine.compareTo(BigDecimal.ZERO) > 0
                    ? "归还成功，收取罚金 " + fine.toPlainString() + " 元"
                    : "归还成功，未产生罚金");
            refresh();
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
        int r = JOptionPane.showConfirmDialog(frame,
                "确认续借《" + record.getBookTitle() + "》？应还日期将顺延 15 天。",
                "续借确认", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            LocalDate newDue = borrowService.renew(record.getRecordId());
            frame.status().ok("续借成功，新的应还日期 " + newDue.format(FMT));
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
                    case 6 -> r.calcFine().toPlainString();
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
                case 5 -> r.calcFine().toPlainString();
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
