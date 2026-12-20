package com.hznu.library.ui.swing;

import com.hznu.library.entity.Book;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookService;
import com.hznu.library.util.BookCovers;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.KeyEvent;

/** 读者和管理员共用的只读书目。详情文字可选中复制，长内容自动换行。 */
public final class BookDetailDialog extends JDialog {
    private final JTextPane text = new JTextPane();

    static void open(MainFrame frame, int id, Runnable edit) {
        open(frame, id, edit, null);
    }

    static void open(MainFrame frame, int id, Runnable edit, Runnable borrow) {
        try {
            Book book = new BookService().findById(id);
            if (book == null) {
                frame.status().err("这本书已不在馆藏中，请刷新列表");
                return;
            }
            new BookDetailDialog(frame, book, edit, borrow).setVisible(true);
        } catch (DataAccessException ex) {
            frame.status().err("读取图书详情失败");
        }
    }

    /** 兼容只读详情和开发期截图工具 */
    public BookDetailDialog(Frame owner, Book b, Runnable edit) {
        this(owner, b, edit, null);
    }

    public BookDetailDialog(Frame owner, Book b, Runnable edit, Runnable borrow) {
        super(owner, "图书详情", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel root = new JPanel(new BorderLayout(24, 16));
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(24, 24, 16, 24));
        JPanel rail = new JPanel(new BorderLayout());
        rail.setBackground(Theme.BG);
        rail.setBorder(new EmptyBorder(20, 18, 20, 18));
        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setOpaque(false);
        JLabel cover = new JLabel(new ImageIcon(BookCovers.preview(b, 170, 238)));
        cover.setAlignmentX(CENTER_ALIGNMENT);
        column.add(cover);
        column.add(Box.createVerticalStrut(18));
        column.add(caption(b.isAvailable() ? "在架可借" : "已全部借出", Theme.H2,
                b.isAvailable() ? Theme.PRIMARY : Theme.WARN));
        column.add(Box.createVerticalStrut(6));
        column.add(caption("可借 " + b.getAvailableCount() + " 册   /   共 " + b.getTotalCount() + " 册",
                Theme.BODY, Theme.TEXT));
        column.add(Box.createVerticalStrut(18));
        column.add(caption("馆藏编号   " + b.getBookId(), Theme.TINY, Theme.MUTED));
        rail.add(column, BorderLayout.NORTH);
        root.add(rail, BorderLayout.WEST);

        text.setEditable(false);
        text.setBorder(new EmptyBorder(0, 0, 4, 12));
        text.setBackground(Color.WHITE);
        line("", b.getTitle(), Theme.H1, Theme.TEXT, 7);
        line("作者", b.getAuthor(), Theme.H2, Theme.PRIMARY, 18);
        line("出版社", b.getPublisher(), Theme.BODY, Theme.TEXT, 6);
        line("出版日期", b.getPublishDate(), Theme.BODY, Theme.TEXT, 6);
        line("ISBN", b.getIsbn(), Theme.BODY, Theme.TEXT, 6);
        line("图书分类", b.getCategoryName(), Theme.BODY, Theme.TEXT, 6);
        line("语种", b.getLanguage(), Theme.BODY, Theme.TEXT, 6);
        line("页数", b.getPages() == null ? null : b.getPages() + " 页", Theme.BODY, Theme.TEXT, 6);
        line("定价", "¥ " + b.getPrice().toPlainString(), Theme.BODY, Theme.TEXT, 6);
        line("索书号", b.getCallNumber(), Theme.BODY, Theme.TEXT, 6);
        line("馆藏位置", b.getShelf(), Theme.BODY, Theme.TEXT, 18);
        line("", "内容简介", Theme.H3, Theme.TEXT, 5);
        line("", b.getSynopsis() == null || b.getSynopsis().isBlank() ? "暂无简介" : b.getSynopsis(),
                Theme.BODY, Theme.TEXT, 0);
        text.setCaretPosition(0);
        JScrollPane pane = Widgets.scroll(text);
        pane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        root.add(pane, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        boolean canBorrow = borrow != null && b.isAvailable();
        if (canBorrow) {
            Widgets.Btn borrowButton = new Widgets.Btn("借阅此书", true, Theme.PRIMARY);
            borrowButton.addActionListener(e -> {
                dispose();
                borrow.run();
            });
            actions.add(borrowButton);
        }
        if (edit != null) {
            Widgets.Btn button = new Widgets.Btn("编辑图书", false, null);
            button.addActionListener(e -> { dispose(); edit.run(); });
            actions.add(button);
        }
        Widgets.Btn close = new Widgets.Btn("关闭", !canBorrow, canBorrow ? null : Theme.PRIMARY);
        close.addActionListener(e -> dispose());
        actions.add(close);
        root.add(actions, BorderLayout.SOUTH);
        setContentPane(root);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setMinimumSize(new Dimension(540, Math.min(490, screen.height)));
        setSize(Math.min(748, screen.width), Math.min(636, screen.height));
        setLocationRelativeTo(owner);
    }

    private JLabel caption(String value, Font font, Color color) {
        JLabel label = new JLabel(value);
        label.setFont(font);
        label.setForeground(color);
        label.setAlignmentX(CENTER_ALIGNMENT);
        return label;
    }

    private void line(String name, String value, Font font, Color color, int gap) {
        StyledDocument doc = text.getStyledDocument();
        int start = doc.getLength();
        try {
            if (!name.isEmpty()) doc.insertString(start, name + "\t", style(Theme.SMALL, Theme.MUTED));
            String content = value == null || value.isBlank() ? "未著录" : value;
            doc.insertString(doc.getLength(), content + "\n", style(font, color));
            SimpleAttributeSet paragraph = new SimpleAttributeSet();
            StyleConstants.setSpaceBelow(paragraph, gap);
            StyleConstants.setLineSpacing(paragraph, name.isEmpty() ? .25f : .1f);
            if (!name.isEmpty()) {
                StyleConstants.setTabSet(paragraph, new TabSet(new TabStop[]{new TabStop(82)}));
            }
            doc.setParagraphAttributes(start, doc.getLength() - start, paragraph, false);
        } catch (BadLocationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private SimpleAttributeSet style(Font font, Color color) {
        SimpleAttributeSet attrs = new SimpleAttributeSet();
        StyleConstants.setFontFamily(attrs, font.getFamily());
        StyleConstants.setFontSize(attrs, font.getSize());
        StyleConstants.setBold(attrs, font.isBold());
        StyleConstants.setForeground(attrs, color);
        return attrs;
    }
}
