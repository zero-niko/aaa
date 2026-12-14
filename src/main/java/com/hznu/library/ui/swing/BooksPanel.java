package com.hznu.library.ui.swing;

import com.hznu.library.entity.Book;
import com.hznu.library.entity.Category;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookQuery;
import com.hznu.library.service.BookService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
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

    private final Widgets.Field keywordField = new Widgets.Field("书名 / 作者 / ISBN（支持 * 与 ?）", 24);
    private final Widgets.Select categorySelect = new Widgets.Select("全部分类");
    private final Widgets.Select statusSelect = new Widgets.Select("全部状态", "仅在架", "仅借完");
    private final BookModel model = new BookModel();
    private final Widgets.Table table = new Widgets.Table(model);
    private final Widgets.Pager pager = new Widgets.Pager();
    private final JLabel emptyHint = new JLabel("未找到匹配的图书，试试 java* 写法", SwingConstants.CENTER);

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
        table.getColumnModel().getColumn(0).setPreferredWidth(58);
        table.getColumnModel().getColumn(1).setPreferredWidth(136);
        table.getColumnModel().getColumn(2).setPreferredWidth(250);
        table.getColumnModel().getColumn(3).setPreferredWidth(140);
        table.getColumnModel().getColumn(4).setPreferredWidth(80);
        table.getColumnModel().getColumn(5).setPreferredWidth(76);
        table.getColumnModel().getColumn(6).setPreferredWidth(56);
        table.getColumnModel().getColumn(7).setPreferredWidth(76);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && frame.isAdmin()) {
                    openEditor(model.getRow(table.getSelectedRow()));
                }
            }
        });
        card.add(Widgets.scroll(table), BorderLayout.CENTER);
        card.add(pager, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);

        emptyHint.setFont(Theme.BODY);
        emptyHint.setForeground(Theme.MUTED);

        pager.setListener(page -> {
            query.setPage(page);
            load();
        });
    }

    private JPanel buildFilterBar() {
        Widgets.Card bar = new Widgets.Card(new BorderLayout());
        bar.setPreferredSize(new Dimension(0, 62));
        bar.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        keywordField.setPreferredSize(new Dimension(240, 34));
        keywordField.addActionListener(e -> doSearch());
        left.add(keywordField);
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
        bar.add(left, BorderLayout.WEST);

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
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    private void doSearch() {
        query = new BookQuery(keywordField.getText())
                .setPageSize(PAGE_SIZE)
                .setPage(1);
        int idx = categorySelect.getSelectedIndex();
        query.setCategoryId(idx <= 0 ? null : categories.get(idx - 1).getCategoryId());
        query.setOnlyAvailable(statusSelect.getSelectedIndex() == 1);
        load();
    }

    private void doReset() {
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
        } catch (DataAccessException e) {
            frame.status().err("读取分类失败：" + e.getMessage());
        }
    }

    private void load() {
        try {
            List<Book> list = bookService.search(query);
            model.setRows(list);
            int total = bookService.count(query);
            int totalPages = Math.max(1, (int) Math.ceil(total / (double) PAGE_SIZE));
            pager.update(query.getPage(), totalPages, total);
            boolean empty = list.isEmpty();
            table.setVisible(!empty);
            if (empty) {
                if (table.getParent() != null && table.getParent().getParent() instanceof JViewport) {
                    // 空结果时用提示替代表格
                }
            }
            frame.status().ok("查询完成，共 " + total + " 条");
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
        int r = JOptionPane.showConfirmDialog(frame,
                "确定删除《" + b.getTitle() + "》？\n删除后不可恢复，有借阅历史的图书将无法删除。",
                "删除确认", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (r != JOptionPane.OK_OPTION) {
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

    private static final class BookModel extends Widgets.ListModel<Book> {
        @Override
        protected String[] columns() {
            return new String[]{"编号", "ISBN", "书名", "作者", "分类", "可借", "总数", "状态"};
        }

        @Override
        protected Object cell(Book b, int column) {
            return switch (column) {
                case 0 -> String.valueOf(b.getBookId());
                case 1 -> b.getIsbn();
                case 2 -> b.getTitle();
                case 3 -> b.getAuthor() == null ? "" : b.getAuthor();
                case 4 -> b.getCategoryName() == null ? "-" : b.getCategoryName();
                case 5 -> b.getAvailableCount() + " / " + b.getTotalCount();
                case 6 -> String.valueOf(b.getTotalCount());
                case 7 -> b.isAvailable() ? "在架" : "已借完";
                default -> "";
            };
        }
    }
}
