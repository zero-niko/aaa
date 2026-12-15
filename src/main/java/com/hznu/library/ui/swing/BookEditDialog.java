package com.hznu.library.ui.swing;

import com.hznu.library.entity.Book;
import com.hznu.library.entity.Category;
import com.hznu.library.exception.BizException;
import com.hznu.library.service.BookService;
import com.hznu.library.util.BookCovers;
import com.hznu.library.exception.DataAccessException;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.io.IOException;
import java.nio.file.Files;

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

    private final Widgets.Field callField = new Widgets.Field("如 TP312 / 01", 16);
    private final Widgets.Field shelfField = new Widgets.Field("馆区、楼层或书架", 16);
    private final Widgets.Field languageField = new Widgets.Field("如 中文", 16);
    private final Widgets.Field pagesField = new Widgets.Field("可留空", 16);
    private final JTextArea synopsis = new JTextArea(4, 24);
    private final JLabel preview = new JLabel();
    private byte[] cover;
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

        if (book != null) {
            callField.setText(book.getCallNumber());
            shelfField.setText(book.getShelf());
            languageField.setText(book.getLanguage());
            pagesField.setText(book.getPages() == null ? "" : book.getPages().toString());
            synopsis.setText(book.getSynopsis());
            synopsis.setCaretPosition(0);
            cover = book.getCover();
        }
        setContentPane(buildContent());
        pack();
        Rectangle screen = getGraphicsConfiguration().getBounds();
        Insets bars = Toolkit.getDefaultToolkit().getScreenInsets(getGraphicsConfiguration());
        int available = screen.height - bars.top - bars.bottom - 16;
        setSize(Math.min(792, screen.width), Math.min(getHeight(), available));
        setMinimumSize(new Dimension(Math.min(660, screen.width), Math.min(450, available)));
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
        refreshCover();
        var listener = new java.awt.event.FocusAdapter() {
            @Override public void focusLost(java.awt.event.FocusEvent event) {
                if (cover == null) refreshCover();
            }
        };
        titleField.addFocusListener(listener);
        authorField.addFocusListener(listener);
    }

    private void refreshCover() {
        Book sample = new Book();
        sample.setBookId(origin == null ? 1 : origin.getBookId());
        sample.setTitle(titleField.getText().trim());
        sample.setAuthor(authorField.getText().trim());
        sample.setCover(cover);
        preview.setIcon(new ImageIcon(BookCovers.preview(sample, 140, 196)));
    }

    private void chooseCover() {
        JFileChooser files = new JFileChooser();
        files.setDialogTitle("选择图书封面");
        files.setFileFilter(new FileNameExtensionFilter("JPG 或 PNG 图片", "jpg", "jpeg", "png"));
        if (files.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try (var input = Files.newInputStream(files.getSelectedFile().toPath())) {
            cover = BookCovers.normalize(input.readNBytes(BookCovers.MAX_BYTES + 1));
            refreshCover();
            errorLabel.setText(" ");
        } catch (IOException | BizException ex) {
            errorLabel.setText(ex instanceof BizException ? ex.getMessage() : "封面文件无法读取");
        }
    }

    private JPanel coverPanel() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(Theme.BG);
        panel.setBorder(new EmptyBorder(16, 16, 16, 16));
        preview.setAlignmentX(CENTER_ALIGNMENT);
        panel.add(preview);
        JLabel hint = new JLabel("JPG / PNG ≤ 5 MB");
        hint.setAlignmentX(CENTER_ALIGNMENT);
        hint.setFont(Theme.TINY);
        hint.setForeground(Theme.MUTED);
        panel.add(Box.createVerticalStrut(12));
        panel.add(hint);
        Widgets.Btn choose = new Widgets.Btn("选择封面", true, Theme.PRIMARY);
        choose.addActionListener(e -> chooseCover());
        Widgets.Btn reset = new Widgets.Btn("恢复默认", false, null);
        reset.addActionListener(e -> { cover = null; refreshCover(); });
        for (var button : new Widgets.Btn[]{choose, reset}) {
            button.setAlignmentX(CENTER_ALIGNMENT);
            button.setMaximumSize(new Dimension(140, 34));
            panel.add(Box.createVerticalStrut(12));
            panel.add(button);
        }
        return panel;
    }

    public boolean isSaved() {
        return saved;
    }

    private JPanel buildContent() {
        JPanel root = new JPanel(new BorderLayout(22, 10));
        root.add(coverPanel(), BorderLayout.WEST);
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(18, 22, 14, 22));

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new GridLayout(6, 2, 16, 10));
        form.add(row("书名", titleField));
        form.add(row("ISBN", isbnField));
        form.add(row("作者", authorField));
        form.add(row("出版社", publisherField));
        form.add(row("分类", categorySelect));
        form.add(row("定价", priceField));
        form.add(row("总册数", totalField));
        form.add(row("出版日期", dateField));
        form.add(row("语种", languageField));
        form.add(row("页数", pagesField));
        form.add(row("索书号", callField));
        form.add(row("馆藏位置", shelfField));

        synopsis.setLineWrap(true);
        synopsis.setWrapStyleWord(true);
        synopsis.setFont(Theme.BODY);
        synopsis.setMargin(new Insets(6, 8, 6, 8));
        JScrollPane intro = new JScrollPane(synopsis);
        intro.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        JPanel description = row("内容简介（最多 2000 字）", intro);
        intro.setPreferredSize(new Dimension(160, 92));
        JPanel fields = new JPanel(new BorderLayout(0, 12));
        fields.setOpaque(false);
        fields.add(form, BorderLayout.NORTH);
        fields.add(description, BorderLayout.CENTER);

        errorLabel.setFont(Theme.TINY);
        errorLabel.setForeground(Theme.DANGER);
        JScrollPane scroll = new JScrollPane(fields,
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
        field.setPreferredSize(new Dimension(160, 34));
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private void save() {
        try {
            Book target = new Book();
            if (origin != null) target.setBookId(origin.getBookId());
            target.setSynopsis(synopsis.getText().trim());
            target.setCallNumber(callField.getText().trim());
            target.setShelf(shelfField.getText().trim());
            target.setLanguage(languageField.getText().trim());
            String pages = pagesField.getText().trim();
            target.setPages(pages.isEmpty() ? null : Integer.valueOf(pages));
            target.setCover(cover);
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
        } catch (DataAccessException ex) {
            errorLabel.setText("保存失败，请检查出版日期及数据库连接");
        } catch (NumberFormatException e) {
            errorLabel.setText("价格、页数或册数格式不正确");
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
