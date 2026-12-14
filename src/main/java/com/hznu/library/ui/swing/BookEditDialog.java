package com.hznu.library.ui.swing;

import com.hznu.library.entity.Book;
import com.hznu.library.entity.Category;
import com.hznu.library.exception.BizException;
import com.hznu.library.service.BookService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.math.BigDecimal;
import java.util.List;

/**
 * 新增 / 编辑图书对话框。
 * 保存失败时把业务异常消息就地显示，不关闭窗口，用户不用重填。
 */
public class BookEditDialog extends JDialog {

    private final BookService bookService = new BookService();
    private final Book origin;
    private final List<Category> categories;

    private final Widgets.Field isbnField = new Widgets.Field("13 位 ISBN", 20);
    private final Widgets.Field titleField = new Widgets.Field("书名", 20);
    private final Widgets.Field authorField = new Widgets.Field("作者", 20);
    private final Widgets.Field publisherField = new Widgets.Field("出版社", 20);
    private final Widgets.Select categorySelect;
    private final Widgets.Field priceField = new Widgets.Field("如 59.80", 20);
    private final Widgets.Field totalField = new Widgets.Field("入库册数", 20);
    private final Widgets.Field dateField = new Widgets.Field("YYYY-MM-DD，可空", 20);
    private final JLabel errorLabel = new JLabel(" ");

    private boolean saved;

    public BookEditDialog(Frame owner, Book book, List<Category> categories) {
        super(owner, book == null ? "新增图书" : "编辑图书", true);
        this.origin = book;
        this.categories = categories;

        String[] items = new String[categories.size()];
        for (int i = 0; i < categories.size(); i++) {
            items[i] = categories.get(i).getName();
        }
        categorySelect = new Widgets.Select(items.length == 0 ? new String[]{"未分类"} : items);

        setContentPane(buildContent());
        pack();
        Rectangle screen = getGraphicsConfiguration().getBounds();
        Insets bars = Toolkit.getDefaultToolkit().getScreenInsets(getGraphicsConfiguration());
        int available = screen.height - bars.top - bars.bottom - 16;
        setSize(440, Math.min(getHeight(), available));
        setMinimumSize(new Dimension(360, Math.min(360, available)));
        setLocationRelativeTo(owner);

        if (book != null) {
            isbnField.setText(book.getIsbn());
            titleField.setText(book.getTitle());
            authorField.setText(book.getAuthor());
            publisherField.setText(book.getPublisher());
            priceField.setText(book.getPrice() == null ? "" : book.getPrice().toPlainString());
            totalField.setText(String.valueOf(book.getTotalCount()));
            dateField.setText(book.getPublishDate());
            if (book.getCategoryId() != null) {
                for (int i = 0; i < categories.size(); i++) {
                    if (categories.get(i).getCategoryId() == book.getCategoryId()) {
                        categorySelect.setSelectedIndex(i);
                        break;
                    }
                }
            }
        } else {
            totalField.setText("1");
        }
    }

    public boolean isSaved() {
        return saved;
    }

    private JPanel buildContent() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(18, 22, 14, 22));

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new GridLayout(8, 1, 0, 6));
        form.add(row("ISBN", isbnField));
        form.add(row("书名", titleField));
        form.add(row("作者", authorField));
        form.add(row("出版社", publisherField));
        form.add(row("分类", categorySelect));
        form.add(row("定价", priceField));
        form.add(row("总册数", totalField));
        form.add(row("出版日期", dateField));

        errorLabel.setFont(Theme.TINY);
        errorLabel.setForeground(Theme.DANGER);
        JScrollPane scroll = new JScrollPane(form,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.getVerticalScrollBar().setUnitIncrement(24);
        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(scroll, BorderLayout.CENTER);
        errorLabel.setBorder(new EmptyBorder(6, 0, 6, 0));
        center.add(errorLabel, BorderLayout.SOUTH);

        root.add(center, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        Widgets.Btn cancel = new Widgets.Btn("取消", false, null);
        cancel.addActionListener(e -> dispose());
        Widgets.Btn save = new Widgets.Btn("保存", true, Theme.PRIMARY);
        save.addActionListener(e -> save());
        actions.add(cancel);
        actions.add(save);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private JPanel row(String label, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(Theme.TINY);
        l.setForeground(Theme.MUTED);
        p.add(l, BorderLayout.NORTH);
        field.setPreferredSize(new Dimension(300, 34));
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private void save() {
        try {
            Book target = origin == null ? new Book() : origin;
            target.setIsbn(isbnField.getText().trim());
            target.setTitle(titleField.getText().trim());
            target.setAuthor(authorField.getText().trim());
            target.setPublisher(publisherField.getText().trim());
            target.setPublishDate(dateField.getText().trim());
            int idx = categorySelect.getSelectedIndex();
            target.setCategoryId(categories.isEmpty() ? null : categories.get(idx).getCategoryId());
            target.setPrice(parsePrice(priceField.getText()));
            target.setTotalCount(parseCount(totalField.getText()));

            if (origin == null) {
                bookService.addBook(target);
            } else {
                bookService.updateBook(target);
            }
            saved = true;
            dispose();
        } catch (BizException e) {
            errorLabel.setText(e.getMessage());
        } catch (NumberFormatException e) {
            errorLabel.setText("价格或册数格式不正确");
        }
    }

    private BigDecimal parsePrice(String text) {
        if (text == null || text.isBlank()) {
            return BigDecimal.ZERO;
        }
        return new BigDecimal(text.trim());
    }

    private int parseCount(String text) {
        if (text == null || text.isBlank()) {
            return 1;
        }
        return Integer.parseInt(text.trim());
    }
}
