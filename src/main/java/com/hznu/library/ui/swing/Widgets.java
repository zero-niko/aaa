package com.hznu.library.ui.swing;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 自绘组件库。所有控件都用 Graphics2D 画，
 * 不依赖系统外观，也不引第三方 UI 主题。
 */
public final class Widgets {

    private Widgets() {
    }

    /* ================= 卡片 ================= */

    static JLabel logo(int size) {
        JLabel mark = new JLabel() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                Theme.aa(g);
                g.scale(getWidth() / 40.0, getHeight() / 40.0);
                g.setColor(new Color(0x80E2C3));
                g.fillRoundRect(0, 0, 40, 40, 13, 13);
                g.setColor(Theme.SIDEBAR);
                for (int i = 0; i < 2; i++) {
                    g.fillPolygon(new int[]{8, 19, 19, 8}, new int[]{10, 13, 31, 28}, 4);
                    g.translate(40, 0);
                    g.scale(-1, 1);
                }
                g.dispose();
            }
        };
        mark.setPreferredSize(new Dimension(size, size));
        mark.setMaximumSize(mark.getPreferredSize());
        return mark;
    }

    static Card toolbar(JPanel filters, JPanel actions) {
        Card bar = new Card(new BorderLayout(0, 10)) {
            @Override public void doLayout() {
                boolean stacked = getWidth() < filters.getPreferredSize().width
                        + actions.getPreferredSize().width + 24;
                BorderLayout layout = (BorderLayout) getLayout();
                String position = stacked ? BorderLayout.SOUTH : BorderLayout.EAST;
                if (!position.equals(layout.getConstraints(actions))) {
                    remove(actions);
                    add(actions, position);
                    revalidate();
                }
                super.doLayout();
            }
        };
        bar.setBorder(new EmptyBorder(14, 6, 14, 6));
        bar.add(filters, BorderLayout.WEST);
        bar.add(actions, BorderLayout.EAST);
        return bar;
    }

    public static class Card extends JPanel {
        private int radius = 20;

        public Card(LayoutManager lm) {
            super(lm);
            setOpaque(false);
        }

        public Card() {
            this(new BorderLayout());
        }

        public void setRadius(int radius) {
            this.radius = radius;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            Theme.roundRect(g, Theme.CARD, Theme.BORDER, getWidth(), getHeight(), radius);
            g.dispose();
            super.paintComponent(g0);
        }
    }

    /** 带标题的卡片：标题栏 + 主体 */
    public static JPanel titled(String title, String hint, JComponent body) {
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.setOpaque(false);
        JPanel head = new JPanel(new BorderLayout());
        head.setOpaque(false);
        head.setBorder(new EmptyBorder(16, 18, 12, 18));
        JLabel t = new JLabel(title);
        t.setFont(Theme.H3);
        t.setForeground(Theme.TEXT);
        head.add(t, BorderLayout.WEST);
        if (hint != null && !hint.isBlank()) {
            JLabel h = new JLabel(hint);
            h.setFont(Theme.TINY);
            h.setForeground(Theme.MUTED);
            head.add(h, BorderLayout.EAST);
        }
        wrap.add(head, BorderLayout.NORTH);
        wrap.add(body, BorderLayout.CENTER);
        return wrap;
    }

    /* ================= 按钮 ================= */

    public static class Btn extends JButton {
        private final boolean filled;
        private final Color tone;

        public Btn(String text, boolean filled, Color tone) {
            super(text);
            this.filled = filled;
            this.tone = tone == null ? Theme.PRIMARY : tone;
            setFont(Theme.BTN);
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setPreferredSize(new Dimension(filled ? 96 : 84, 34));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth(), h = getHeight();
            if (filled) {
                g.setColor(getModel().isRollover() ? tone.darker() : tone);
                g.fillRoundRect(0, 0, w, h, 8, 8);
                g.setColor(Color.WHITE);
            } else {
                g.setColor(getModel().isRollover() ? new Color(0xF2F6FC) : Color.WHITE);
                g.fillRoundRect(0, 0, w, h, 8, 8);
                g.setColor(Theme.BORDER);
                g.drawRoundRect(0, 0, w - 1, h - 1, 8, 8);
                g.setColor(Theme.TEXT);
            }
            Theme.textCenter(g, getText(), Theme.BTN, g.getColor(), w, h);
            g.dispose();
        }
    }

    /** 表格里那种"文字链接"按钮（归还、编辑等） */
    public static class LinkBtn extends JButton {
        public LinkBtn(String text, Color color) {
            super(text);
            setFont(Theme.font(12, Font.BOLD));
            setForeground(color);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
    }

    /* ================= 输入 ================= */

    public static class Field extends JTextField {
        private final String placeholder;
        private Dimension preferred;

        public Field(String placeholder, int cols) {
            super(cols);
            this.placeholder = placeholder;
            setFont(Theme.BODY);
            setForeground(Theme.TEXT);
            setOpaque(false);
            setBorder(new EmptyBorder(0, 9, 0, 9));
        }

        /**
         * JTextField 的 getPreferredSize 会按列数重算，直接忽略 setPreferredSize，
         * 不覆盖的话界面上设的宽度全部失效、筛选栏会挤在一起。
         */
        @Override
        public void setPreferredSize(Dimension d) {
            this.preferred = d;
            super.setPreferredSize(d);
        }

        @Override
        public Dimension getPreferredSize() {
            return preferred != null ? preferred : super.getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth(), h = getHeight();
            Theme.roundRect(g, Color.WHITE, isFocusOwner() ? Theme.PRIMARY : Theme.BORDER, w, h, 8);
            g.dispose();
            super.paintComponent(g0);
            if (getText().isEmpty() && placeholder != null) {
                Graphics2D g2 = (Graphics2D) g0.create();
                Theme.aa(g2);
                g2.setColor(new Color(0x778A8D));
                g2.setFont(Theme.BODY);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(placeholder, 13, (h - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    public static class PasswordField extends JPasswordField {
        private final String placeholder;
        private Dimension preferred;

        @Override
        public void setPreferredSize(Dimension d) {
            this.preferred = d;
            super.setPreferredSize(d);
        }

        @Override
        public Dimension getPreferredSize() {
            return preferred != null ? preferred : super.getPreferredSize();
        }

        public PasswordField(String placeholder, int cols) {
            super(cols);
            this.placeholder = placeholder;
            setFont(Theme.BODY);
            setForeground(Theme.TEXT);
            setOpaque(false);
            setBorder(new EmptyBorder(0, 9, 0, 9));
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            Theme.roundRect(g, Color.WHITE, isFocusOwner() ? Theme.PRIMARY : Theme.BORDER,
                    getWidth(), getHeight(), 8);
            g.dispose();
            super.paintComponent(g0);
            if (getPassword().length == 0 && placeholder != null) {
                Graphics2D g2 = (Graphics2D) g0.create();
                Theme.aa(g2);
                g2.setColor(new Color(0x778A8D));
                g2.setFont(Theme.BODY);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(placeholder, 13, (getHeight() - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        }
    }

    /** 自绘下拉框：圆角 + 文本 + 箭头，点击弹菜单 */
    public static class Select extends JComponent {
        private String[] items;
        private int selected;

        public Select(String... items) {
            this.items = items;
            setPreferredSize(new Dimension(126, 34));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    showPopup();
                }
            });
        }

        public void setItems(String... newItems) {
            this.items = newItems;
            this.selected = 0;
            repaint();
        }

        public int getSelectedIndex() {
            return selected;
        }

        public String getSelectedItem() {
            return items[selected];
        }

        public void setSelectedIndex(int index) {
            if (index >= 0 && index < items.length) {
                selected = index;
                repaint();
            }
        }

        private void showPopup() {
            JPopupMenu pm = new JPopupMenu();
            pm.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
            for (int i = 0; i < items.length; i++) {
                final int idx = i;
                JMenuItem mi = new JMenuItem(items[i]);
                mi.setFont(Theme.BODY);
                mi.setBackground(Color.WHITE);
                mi.setForeground(i == selected ? Theme.PRIMARY : Theme.TEXT);
                mi.setBorder(new EmptyBorder(6, 14, 6, 18));
                mi.addActionListener(a -> {
                    selected = idx;
                    repaint();
                    fireAction();
                });
                pm.add(mi);
            }
            pm.show(this, 0, getHeight() + 2);
        }

        private final List<ActionListener> listeners = new ArrayList<>();

        public void addActionListener(ActionListener l) {
            listeners.add(l);
        }

        private void fireAction() {
            ActionEvent e = new ActionEvent(this, ActionEvent.ACTION_PERFORMED, items[selected]);
            for (ActionListener l : listeners) {
                l.actionPerformed(e);
            }
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth(), h = getHeight();
            Theme.roundRect(g, Color.WHITE, Theme.BORDER, w, h, 8);
            g.setColor(Theme.TEXT);
            g.setFont(Theme.BODY);
            FontMetrics fm = g.getFontMetrics();
            g.drawString(items[selected], 13, (h - fm.getHeight()) / 2 + fm.getAscent());
            int cx = w - 20, cy = h / 2 - 1;
            g.setColor(Theme.MUTED);
            g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(cx - 4, cy - 1, cx, cy + 3);
            g.drawLine(cx, cy + 3, cx + 4, cy - 1);
            g.dispose();
        }
    }

    /* ================= 导航图标 ================= */

    public static class NavIcon implements Icon {
        private final int kind;
        private Color color;

        public NavIcon(int kind, Color color) {
            this.kind = kind;
            this.color = color;
        }

        public void setColor(Color c) {
            this.color = c;
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }

        @Override
        public void paintIcon(Component c, Graphics g0, int x, int y) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            g.translate(x, y);
            g.setColor(color);
            switch (kind) {
                case 0: // 工作台：四宫格
                    g.fillRoundRect(0, 0, 7, 7, 2, 2);
                    g.fillRoundRect(9, 0, 7, 7, 2, 2);
                    g.fillRoundRect(0, 9, 7, 7, 2, 2);
                    g.fillRoundRect(9, 9, 7, 7, 2, 2);
                    break;
                case 1: // 图书：书脊
                    g.setStroke(new BasicStroke(1.4f));
                    g.drawRoundRect(1, 1, 10, 14, 2, 2);
                    g.drawLine(4, 1, 4, 15);
                    g.fillRoundRect(11, 3, 4, 10, 1, 1);
                    break;
                case 2: // 借阅：双向箭头
                    g.setStroke(new BasicStroke(1.5f));
                    g.drawLine(1, 5, 14, 5);
                    g.drawLine(11, 2, 14, 5);
                    g.drawLine(11, 8, 14, 5);
                    g.drawLine(14, 11, 1, 11);
                    g.drawLine(4, 8, 1, 11);
                    g.drawLine(4, 14, 1, 11);
                    break;
                case 3: // 读者：头肩
                    g.fillOval(5, 1, 6, 6);
                    g.setStroke(new BasicStroke(1.6f));
                    g.drawArc(2, 8, 12, 12, 0, 180);
                    break;
                case 4: // 统计：柱状
                    g.fillRoundRect(1, 9, 3, 6, 1, 1);
                    g.fillRoundRect(6, 4, 3, 11, 1, 1);
                    g.fillRoundRect(11, 7, 3, 8, 1, 1);
                    break;
                case 5: // 消息：铃铛
                    g.setStroke(new BasicStroke(1.4f));
                    g.drawArc(4, 1, 8, 9, 0, 180);
                    g.drawLine(4, 6, 3, 12);
                    g.drawLine(12, 6, 13, 12);
                    g.drawLine(3, 12, 13, 12);
                    g.fillOval(6, 13, 4, 2);
                    break;
                default:
                    g.fillRoundRect(1, 9, 3, 6, 1, 1);
                    g.fillRoundRect(6, 4, 3, 11, 1, 1);
                    g.fillRoundRect(11, 7, 3, 8, 1, 1);
                    break;
            }
            g.dispose();
        }
    }

    /* ================= 表格 ================= */

    /** 通用列表模型：子类只回答"有哪些列""某行某列取什么值" */
    public abstract static class ListModel<T> extends AbstractTableModel {
        protected List<T> rows = new ArrayList<>();

        public void setRows(List<T> newRows) {
            rows = newRows == null ? new ArrayList<>() : newRows;
            fireTableDataChanged();
        }

        public T getRow(int index) {
            return (index >= 0 && index < rows.size()) ? rows.get(index) : null;
        }

        public List<T> getRows() {
            return rows;
        }

        protected abstract String[] columns();

        protected abstract Object cell(T row, int column);

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return columns().length;
        }

        @Override
        public String getColumnName(int column) {
            return columns()[column];
        }

        @Override
        public Object getValueAt(int rowIndex, int columnIndex) {
            return cell(rows.get(rowIndex), columnIndex);
        }

        @Override
        public boolean isCellEditable(int rowIndex, int columnIndex) {
            return false;
        }
    }

    public static class Table extends JTable {
        @Override public String getToolTipText(java.awt.event.MouseEvent e) {
            int row = rowAtPoint(e.getPoint()), col = columnAtPoint(e.getPoint());
            if (row < 0 || col < 0) return null;
            Object value = getValueAt(row, col);
            if (value == null) return null;
            String text = value.toString();
            return getFontMetrics(getFont()).stringWidth(text) + 18 > getColumnModel()
                    .getColumn(col).getWidth() ? text : null;
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            if (getRowCount() == 0 && getHeight() > 40) {
                Graphics2D g = (Graphics2D) graphics.create();
                Theme.aa(g);
                Theme.textCenter(g, "暂无记录", Theme.BODY, Theme.MUTED, getWidth(), getHeight());
                g.dispose();
            }
        }

        public Table(AbstractTableModel model) {
            super(model);
            setRowHeight(45);
            setFont(Theme.BODY);
            setForeground(Theme.TEXT);
            setBackground(Color.WHITE);
            setShowGrid(false);
            setIntercellSpacing(new Dimension(0, 0));
            setFillsViewportHeight(true);
            setFocusable(false);
            setSelectionBackground(Theme.PRIMARY_BG);
            setSelectionForeground(Theme.TEXT);
            JTableHeader header = getTableHeader();
            header.setPreferredSize(new Dimension(0, 38));
            header.setDefaultRenderer(new DefaultTableCellRenderer() {
                @Override
                public Component getTableCellRendererComponent(JTable t, Object v, boolean s,
                                                               boolean f, int r, int c) {
                    JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                    l.setFont(Theme.font(11.5f, Font.BOLD));
                    l.setForeground(Theme.MUTED);
                    l.setBackground(Theme.ROW_ALT);
                    l.setBorder(BorderFactory.createCompoundBorder(
                            BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                            new EmptyBorder(0, 9, 0, 9)));
                    l.setOpaque(true);
                    return l;
                }
            });
            setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                @Override
                public Component getTableCellRendererComponent(JTable t, Object v, boolean s,
                                                               boolean f, int r, int c) {
                    JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                    l.setBorder(new EmptyBorder(0, 9, 0, 9));
                    l.setFont(Theme.BODY);
                    if (!s) {
                        l.setBackground(r % 2 == 0 ? Color.WHITE : Theme.ROW_ALT);
                        l.setForeground(switch (t.getColumnName(c)) {
                            case "状态" -> switch (String.valueOf(v)) {
                                case "在架", "启用", "借阅中" -> Theme.PRIMARY;
                                case "停用", "已逾期", "已借完" -> Theme.DANGER;
                                default -> Theme.TEXT;
                            };
                            case "图书", "操作", "催还" -> Theme.ACCENT;
                            default -> Theme.TEXT;
                        });
                    }
                    return l;
                }
            });
        }
    }

    public static JScrollPane scroll(JComponent c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(Color.WHITE);
        sp.setBackground(Color.WHITE);
        sp.getVerticalScrollBar().setPreferredSize(new Dimension(9, 0));
        return sp;
    }

    /** 分页条：共 N 条 + 上一页/页码/下一页 */
    public static class Pager extends JPanel {
        private final JLabel info = new JLabel();
        private final JPanel numbers = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        private int page = 1;
        private int totalPages = 1;
        private int total = 0;
        private PageListener listener;

        public interface PageListener {
            void onPage(int page);
        }

        public Pager() {
            super(new BorderLayout());
            setOpaque(false);
            setBorder(new EmptyBorder(8, 18, 12, 18));
            info.setFont(Theme.TINY);
            info.setForeground(Theme.MUTED);
            numbers.setOpaque(false);
            add(info, BorderLayout.WEST);
            add(numbers, BorderLayout.EAST);
        }

        public void setListener(PageListener l) {
            this.listener = l;
        }

        public void update(int page, int totalPages, int total) {
            this.page = Math.max(1, page);
            this.totalPages = Math.max(1, totalPages);
            this.total = total;
            info.setText("共 " + total + " 条 · 第 " + this.page + " / " + totalPages + " 页");
            numbers.removeAll();
            numbers.add(pageBtn("上一页", false, this.page > 1, () -> go(this.page - 1)));
            int from = Math.max(1, this.page - 2);
            int to = Math.min(totalPages, from + 4);
            for (int i = from; i <= to; i++) {
                final int target = i;
                numbers.add(pageBtn(String.valueOf(i), i == this.page, true, () -> go(target)));
            }
            numbers.add(pageBtn("下一页", false, this.page < totalPages, () -> go(this.page + 1)));
            numbers.revalidate();
            numbers.repaint();
        }

        private void go(int target) {
            if (target < 1 || target > totalPages || target == page) {
                return;
            }
            page = target;
            update(page, totalPages, total);
            if (listener != null) {
                listener.onPage(page);
            }
        }

        private JButton pageBtn(String text, boolean active, boolean enabled, Runnable action) {
            JButton b = new JButton(text) {
                @Override
                protected void paintComponent(Graphics g0) {
                    Graphics2D g = (Graphics2D) g0.create();
                    Theme.aa(g);
                    int w = getWidth(), h = getHeight();
                    if (active) {
                        g.setColor(Theme.PRIMARY);
                        g.fillRoundRect(0, 0, w, h, 6, 6);
                    } else if (isEnabled()) {
                        g.setColor(Color.WHITE);
                        g.fillRoundRect(0, 0, w, h, 6, 6);
                        g.setColor(Theme.BORDER);
                        g.drawRoundRect(0, 0, w - 1, h - 1, 6, 6);
                    }
                    Color c = active ? Color.WHITE : (isEnabled() ? Theme.TEXT : new Color(0xB8C0CC));
                    Theme.textCenter(g, getText(), Theme.TINY, c, w, h);
                    g.dispose();
                }
            };
            b.setContentAreaFilled(false);
            b.setBorderPainted(false);
            b.setFocusPainted(false);
            b.setEnabled(enabled);
            b.setPreferredSize(new Dimension(text.length() > 2 ? 64 : 32, 28));
            if (enabled) {
                b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            }
            b.addActionListener(e -> action.run());
            return b;
        }
    }

    /** 底部状态条：成功绿、失败红，4 秒自动清空 */
    public static class StatusBar extends JPanel {
        private final JLabel label = new JLabel("就绪");
        private final Timer timer;

        public StatusBar() {
            super(new BorderLayout());
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(0, 32));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                    new EmptyBorder(0, 20, 0, 20)));
            label.setFont(Theme.TINY);
            label.setForeground(Theme.MUTED);
            add(label, BorderLayout.WEST);
            timer = new Timer(4000, e -> reset());
            timer.setRepeats(false);
        }

        public void ok(String message) {
            show(message, Theme.SUCCESS);
        }

        public void err(String message) {
            show(message, Theme.DANGER);
        }

        private void show(String message, Color color) {
            label.setText(message);
            label.setForeground(color);
            timer.restart();
        }

        private void reset() {
            label.setText("就绪");
            label.setForeground(Theme.MUTED);
        }
    }

    /** 空表格占位提示 */
    public static JPanel emptyHint(String text) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        JLabel l = new JLabel(text, SwingConstants.CENTER);
        l.setFont(Theme.BODY);
        l.setForeground(Theme.MUTED);
        p.add(l, BorderLayout.CENTER);
        return p;
    }
}
