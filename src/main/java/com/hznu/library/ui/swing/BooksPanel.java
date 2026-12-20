package com.hznu.library.ui.swing;

import com.hznu.library.util.BookCovers;
import com.hznu.library.entity.Book;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.Category;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookQuery;
import com.hznu.library.service.BookService;
import com.hznu.library.service.BorrowService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * 图书管理：筛选 → 表格 → 分页。
 * 所有数据来自 BookService，界面只负责取值、调用与渲染。
 */
public class BooksPanel extends JPanel implements MainFrame.Refreshable {

    private static final int PAGE_SIZE = 10;

    private final MainFrame frame;
    private final User session;
    private final BookService bookService = new BookService();
    private final BorrowService borrowService = new BorrowService();

    private final Widgets.Field keywordField = new Widgets.Field("书名 / 作者 / ISBN / 索书号", 24);
    private final JCheckBox fuzzy = new JCheckBox("模糊匹配", true);
    private final Widgets.Select categorySelect = new Widgets.Select("全部分类");
    private final Widgets.Select statusSelect = new Widgets.Select("全部状态", "仅在架", "仅借完");
    private final BookModel model = new BookModel();
    private final Widgets.Table table = new Widgets.Table(model) {
        @Override public String getToolTipText(MouseEvent e) {
            Book b = model.getRow(rowAtPoint(e.getPoint()));
            if (b == null) return null;
            if (columnAtPoint(e.getPoint()) <= 1) {
                return "查看《" + b.getTitle() + "》详情  " + (b.getAuthor() == null ? "" : b.getAuthor());
            }
            return super.getToolTipText(e);
        }
    };
    private final Widgets.Pager pager = new Widgets.Pager();

    private List<Category> categories = List.of();
    private BookQuery query = new BookQuery().setPageSize(PAGE_SIZE);

    public BooksPanel(MainFrame frame, User session) {
        this.frame = frame;
        this.session = session;
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 24, 16, 24));

        add(buildFilterBar(), BorderLayout.NORTH);

        Widgets.Card card = new Widgets.Card(new BorderLayout());
        table.setRowHeight(86);
        table.setFocusable(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        int[] widths = {78, 230, 148, 145, 92, 100, 90};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(0).setMinWidth(72);
        table.getColumnModel().getColumn(2).setMinWidth(130);
        table.getColumnModel().getColumn(5).setMinWidth(92);
        table.getColumnModel().getColumn(0).setCellRenderer(new javax.swing.table.DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                    boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, value, selected, focus, row, col);
                setBackground(selected ? Theme.PRIMARY_BG : row % 2 == 0 ? Color.WHITE : Theme.ROW_ALT);
                return this;
            }

            @Override protected void setValue(Object icon) {
                setHorizontalAlignment(CENTER);
                setIcon((Icon) icon);
            }
        });
        table.getColumnModel().getColumn(1).setCellRenderer(new TitleCell());
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 1) {
                    showDetails(table.rowAtPoint(e.getPoint()));
                }
            }
        });
        table.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "details");
        table.getActionMap().put("details", new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent e) {
                showDetails(table.getSelectedRow());
            }
        });
        card.add(Widgets.scroll(table), BorderLayout.CENTER);
        card.add(pager, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        pager.setListener(page -> {
            query.setPage(page);
            load();
        });
    }

    private JPanel buildFilterBar() {
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        keywordField.setPreferredSize(new Dimension(218, 34));
        keywordField.setToolTipText("可输入部分书名、作者、出版社、ISBN 或索书号，例如 红梦、Java 思想、红楼 曹雪芹");
        keywordField.addActionListener(e -> doSearch());
        left.add(keywordField);
        fuzzy.setOpaque(false);
        fuzzy.setFont(Theme.SMALL);
        fuzzy.setForeground(Theme.TEXT);
        fuzzy.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        fuzzy.setToolTipText("关闭后完整匹配书名、作者、出版社、ISBN 或索书号，不区分英文大小写");
        fuzzy.setIcon(new Icon() {
            public int getIconWidth() { return 32; }
            public int getIconHeight() { return 18; }
            public void paintIcon(Component c, Graphics graphics, int x, int y) {
                Graphics2D g = (Graphics2D) graphics.create();
                Theme.aa(g);
                g.setColor(fuzzy.isSelected() ? Theme.PRIMARY : new Color(0x89999C));
                g.fillRoundRect(x, y, 32, 18, 18, 18);
                g.setColor(Color.WHITE);
                g.fillOval(x + (fuzzy.isSelected() ? 16 : 2), y + 2, 14, 14);
                g.dispose();
            }
        });
        fuzzy.addActionListener(e -> doSearch());
        left.add(fuzzy);
        categorySelect.setPreferredSize(new Dimension(108, 34));
        left.add(categorySelect);
        statusSelect.setPreferredSize(new Dimension(100, 34));
        left.add(statusSelect);
        Widgets.Btn search = new Widgets.Btn("查询", true, Theme.PRIMARY);
        search.setPreferredSize(new Dimension(72, 34));
        search.addActionListener(e -> doSearch());
        left.add(search);
        Widgets.Btn reset = new Widgets.Btn("重置", false, null);
        reset.setPreferredSize(new Dimension(68, 34));
        reset.addActionListener(e -> doReset());
        left.add(reset);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        if (frame.isAdmin()) {
            Widgets.Btn add = new Widgets.Btn("+ 新增图书", true, Theme.ACCENT);
            add.addActionListener(e -> openEditor(null));
            Widgets.Btn edit = new Widgets.Btn("编辑", false, null);
            edit.setPreferredSize(new Dimension(68, 34));
            edit.addActionListener(e -> {
                Book b = model.getRow(table.getSelectedRow());
                if (b == null) {
                    frame.status().err("请先在列表中选择一本图书");
                    return;
                }
                openEditor(b);
            });
            Widgets.Btn del = new Widgets.Btn("删除", false, null);
            del.setPreferredSize(new Dimension(68, 34));
            del.addActionListener(e -> deleteSelected());
            right.add(add);
            right.add(edit);
            right.add(del);
        }
        return Widgets.toolbar(left, right);
    }

    private void doSearch() {
        query = new BookQuery(keywordField.getText()).setFuzzy(fuzzy.isSelected())
                .setPageSize(PAGE_SIZE)
                .setPage(1);
        int idx = categorySelect.getSelectedIndex();
        query.setCategoryId(idx <= 0 ? null : categories.get(idx - 1).getCategoryId());
        query.setOnlyAvailable(statusSelect.getSelectedIndex() == 1);
        query.setOnlyBorrowedOut(statusSelect.getSelectedIndex() == 2);
        load();
    }

    private void doReset() {
        fuzzy.setSelected(true);
        keywordField.setText("");
        categorySelect.setSelectedIndex(0);
        statusSelect.setSelectedIndex(0);
        query = new BookQuery().setPageSize(PAGE_SIZE);
        load();
    }

    @Override
    public void refresh() {
        reloadCategories();
        load();
    }

    private void reloadCategories() {
        try {
            categories = bookService.categories();
            String[] items = new String[categories.size() + 1];
            items[0] = "全部分类";
            for (int i = 0; i < categories.size(); i++) {
                items[i + 1] = categories.get(i).getName();
            }
            categorySelect.setItems(items);
            for (int i = 0; i < categories.size(); i++) {
                if (java.util.Objects.equals(categories.get(i).getCategoryId(), query.getCategoryId())) {
                    categorySelect.setSelectedIndex(i + 1);
                }
            }
        } catch (DataAccessException e) {
            frame.status().err("读取分类失败：" + e.getMessage());
        }
    }

    private void load() {
        try {
            int total = bookService.count(query);
            int totalPages = Math.max(1, (int) Math.ceil(total / (double) PAGE_SIZE));
            query.setPage(Math.min(query.getPage(), totalPages));
            model.setRows(bookService.search(query));
            pager.update(query.getPage(), totalPages, total);
            frame.status().ok((query.isFuzzy() ? "模糊匹配" : "精确匹配") + " · 共 " + total + " 条");
        } catch (DataAccessException e) {
            frame.status().err("查询失败：" + e.getMessage());
        }
    }

    private void openEditor(Book book) {
        BookEditDialog dialog = new BookEditDialog(frame, book, categories);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            frame.status().ok(book == null ? "新增图书成功" : "修改已保存");
            load();
        }
    }

    private void deleteSelected() {
        Book b = model.getRow(table.getSelectedRow());
        if (b == null) {
            frame.status().err("请先在列表中选择一本图书");
            return;
        }
        if (!ConfirmDialog.confirm(frame, "删除确认",
                "确定删除《" + b.getTitle() + "》？\n\n删除后不可恢复，有借阅历史的图书将无法删除。",
                "确定删除")) {
            return;
        }
        try {
            bookService.deleteBook(b.getBookId());
            frame.status().ok("已删除《" + b.getTitle() + "》");
            load();
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        }
    }

    /* ---------------- 表格模型 ---------------- */

    private void showDetails(int row) {
        Book book = model.getRow(row);
        if (book == null) return;
        BookDetailDialog.open(frame, book.getBookId(),
                frame.isAdmin() ? () -> openEditor(book) : null,
                frame.isAdmin() ? null : () -> selfBorrow(book));
    }

    /** 读者在详情页自助借阅；入口和表单在 BorrowPanel，业务规则统一走 BorrowService。 */
    private void selfBorrow(Book book) {
        String message = "图书：《" + book.getTitle() + "》\n"
                + "借阅人：" + session.displayName() + "\n\n"
                + "应还日期按本人可借天数计算，借阅成功后可在“消息中心”查看借阅回执。\n"
                + "逾期将按每日 0.2 元计收罚金，单笔最高 20 元。";
        if (!ConfirmDialog.confirm(frame, "借阅确认", message, "确定借阅")) {
            return;
        }
        try {
            BorrowRecord record = borrowService.borrow(session.getUserId(), book.getBookId());
            frame.status().ok("《" + book.getTitle() + "》借阅成功，应还日期 "
                    + record.getDueDate().format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE));
            frame.refreshMessageBadge();
            load();
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        } catch (DataAccessException e) {
            frame.status().err("借书失败：" + e.getMessage());
        }
    }

    private final class TitleCell extends JPanel implements javax.swing.table.TableCellRenderer {
        private final JLabel title = new JLabel();
        private final JLabel author = new JLabel();

        TitleCell() {
            super(new GridLayout(2, 1, 0, 4));
            setBorder(new EmptyBorder(16, 9, 16, 9));
            title.setFont(Theme.H2);
            title.setForeground(Theme.PRIMARY);
            title.setVerticalAlignment(SwingConstants.BOTTOM);
            author.setFont(Theme.SMALL);
            author.setForeground(Theme.MUTED);
            author.setVerticalAlignment(SwingConstants.TOP);
            for (JLabel label : new JLabel[]{title, author}) {
                label.putClientProperty("html.disable", true);
                add(label);
            }
        }

        @Override public Component getTableCellRendererComponent(JTable t, Object value,
                boolean selected, boolean focus, int row, int column) {
            Book b = model.getRow(row);
            title.setText(b.getTitle());
            author.setText(b.getAuthor() == null || b.getAuthor().isBlank() ? "作者未著录" : b.getAuthor());
            setBackground(selected ? Theme.PRIMARY_BG : row % 2 == 0 ? Color.WHITE : Theme.ROW_ALT);
            return this;
        }
    }

    private static final class BookModel extends Widgets.ListModel<Book> {
        private List<ImageIcon> covers = List.of();

        @Override public void setRows(List<Book> books) {
            covers = books.stream().map(b -> new ImageIcon(BookCovers.preview(b, 48, 68))).toList();
            super.setRows(books);
        }

        @Override public Object getValueAt(int row, int column) {
            return column == 0 ? covers.get(row) : super.getValueAt(row, column);
        }

        @Override protected String[] columns() {
            return new String[]{"封面", "书名 / 作者", "ISBN", "出版社", "分类", "可借 / 总数", "状态"};
        }

        @Override protected Object cell(Book b, int column) {
            return switch (column) {
                case 1 -> b.getTitle();
                case 2 -> b.getIsbn();
                case 3 -> b.getPublisher();
                case 4 -> b.getCategoryName() == null ? "—" : b.getCategoryName();
                case 5 -> b.getAvailableCount() + " / " + b.getTotalCount();
                case 6 -> b.isAvailable() ? "在架" : "已借完";
                default -> "";
            };
        }
    }
}
