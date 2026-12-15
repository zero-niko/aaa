package com.hznu.library.ui.swing;

import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.User;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookService;
import com.hznu.library.service.BorrowService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 统计报表：借阅排行、分类统计、逾期清单。
 * 排行用横向条形而不是饼图——条形能看出名次差距，饼图在五个以上分类时难以比较。
 */
public class StatsPanel extends JPanel implements MainFrame.Refreshable {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

    private final MainFrame frame;
    private final BookService bookService = new BookService();
    private final BorrowService borrowService = new BorrowService();

    private final RankChart rankChart = new RankChart();
    private final CategoryModel categoryModel = new CategoryModel();
    private final Widgets.Table categoryTable = new Widgets.Table(categoryModel);
    private final OverdueModel overdueModel = new OverdueModel();
    private final Widgets.Table overdueTable = new Widgets.Table(overdueModel);

    public StatsPanel(MainFrame frame, User session) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 24, 16, 24));

        JPanel top = new JPanel(new GridLayout(1, 2, 16, 0));
        top.setOpaque(false);
        Widgets.Card rankCard = new Widgets.Card(new BorderLayout());
        rankChart.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        rankChart.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                int y = e.getY() - rankChart.getInsets().top;
                int index = y / rankChart.rowHeight();
                if (y >= 0 && index < rankChart.data.size() && SwingUtilities.isLeftMouseButton(e)) {
                    int id = rankChart.toInt(rankChart.data.get(index).get("book_id"));
                    BookDetailDialog.open(frame, id, null);
                }
            }
        });
        JScrollPane rankScroll = new JScrollPane(rankChart,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        rankScroll.setBorder(null);
        rankScroll.getViewport().setBackground(Color.WHITE);
        rankScroll.getVerticalScrollBar().setUnitIncrement(28);
        rankCard.add(Widgets.titled("图书借阅排行 TOP 6", "全部时间", rankScroll), BorderLayout.CENTER);
        top.add(rankCard);

        Widgets.Card catCard = new Widgets.Card(new BorderLayout());
        catCard.add(Widgets.titled("分类借阅统计", "按记录数", Widgets.scroll(categoryTable)),
                BorderLayout.CENTER);
        top.add(catCard);
        add(top, BorderLayout.CENTER);

        Widgets.Card overdueCard = new Widgets.Card(new BorderLayout());
        overdueCard.setPreferredSize(new Dimension(0, 236));
        overdueTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = overdueTable.getSelectedRow();
                int col = overdueTable.getSelectedColumn();
                if (row >= 0 && col == 1) {
                    BookDetailDialog.open(frame, overdueModel.getRow(row).getBookId(), null);
                } else if (row >= 0 && col == 5) {
                    BorrowRecord r = overdueModel.getRow(row);
                    frame.status().ok("已向 " + (r.getReaderName() == null ? "读者" : r.getReaderName())
                            + " 发送催还提醒（原型演示，未真正发送）");
                }
            }
        });
        overdueCard.add(Widgets.titled("逾期清单", "点最后一列发送催还",
                Widgets.scroll(overdueTable)), BorderLayout.CENTER);
        add(overdueCard, BorderLayout.SOUTH);
    }

    @Override
    public void refresh() {
        try {
            List<Map<String, Object>> rank = borrowService.rank(6);
            rankChart.setData(rank);
            categoryModel.setRows(bookService.categoryStatistics());
            overdueModel.setRows(borrowService.listOverdue());
        } catch (DataAccessException e) {
            frame.status().err("读取统计失败：" + e.getMessage());
        }
    }

    /* ---------------- 排行条形图 ---------------- */

    private static final class RankChart extends JPanel {
        private List<Map<String, Object>> data = List.of();

        RankChart() {
            setOpaque(false);
            setBorder(new EmptyBorder(0, 18, 12, 18));
            ToolTipManager.sharedInstance().registerComponent(this);
        }

        void setData(List<Map<String, Object>> rows) {
            data = rows == null ? List.of() : rows;
            revalidate();
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            Insets in = getInsets();
            return new Dimension(0, in.top + in.bottom + 28 * Math.max(1, data.size()));
        }

        private int rowHeight() {
            Insets in = getInsets();
            return Math.min(40, Math.max(28, (getHeight() - in.top - in.bottom)
                    / Math.max(1, data.size())));
        }

        @Override
        public String getToolTipText(MouseEvent e) {
            int y = e.getY() - getInsets().top;
            int index = y / rowHeight();
            return y < 0 || index >= data.size() ? null
                    : "书名：" + data.get(index).get("title");
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0.create();
            try {
                Theme.aa(g);
                Insets in = getInsets();
                int width = getWidth() - in.left - in.right;
                if (width <= 0) return;
                g.translate(in.left, in.top);
                g.clipRect(0, 0, width, getHeight() - in.top - in.bottom);
                g.setFont(Theme.SMALL);
                FontMetrics fm = g.getFontMetrics();
                if (data.isEmpty()) {
                    g.setColor(Theme.MUTED);
                    Theme.textCenter(g, "暂无借阅数据", Theme.BODY, Theme.MUTED, width, getHeight());
                    return;
                }
                int max = 1, countWidth = 0;
                for (Map<String, Object> row : data) {
                    int count = toInt(row.get("cnt"));
                    max = Math.max(max, count);
                    countWidth = Math.max(countWidth, fm.stringWidth(String.valueOf(count)));
                }
                int usable = Math.max(0, width - countWidth - 10);
                int barX = Math.min(180, usable * 2 / 5);
                int barWidth = usable - barX;
                int height = rowHeight();
                for (int i = 0; i < data.size(); i++) {
                    Map<String, Object> row = data.get(i);
                    int middle = i * height + height / 2;
                    int baseline = middle + (fm.getAscent() - fm.getDescent()) / 2;
                    String title = String.valueOf(row.get("title"));
                    int value = toInt(row.get("cnt"));
                    g.setColor(Theme.TEXT);
                    g.drawString(ellipsis(fm, title, barX - 10), 0, baseline);
                    g.setColor(new Color(0xEAF3EF));
                    g.fillRoundRect(barX, middle - 6, barWidth, 12, 6, 6);
                    if (value > 0) {
                        int fill = (int) Math.round(barWidth * (double) value / max);
                        g.setColor(i == 0 ? Theme.PRIMARY : new Color(0x80BEB1));
                        g.fillRoundRect(barX, middle - 6, Math.min(barWidth, Math.max(3, fill)), 12, 6, 6);
                    }
                    String count = String.valueOf(value);
                    g.setColor(Theme.MUTED);
                    g.drawString(count, width - fm.stringWidth(count), baseline);
                }
            } finally {
                g.dispose();
            }
        }

        private String ellipsis(FontMetrics fm, String text, int limit) {
            if (fm.stringWidth(text) <= limit) return text;
            if (fm.stringWidth("…") > limit) return "";
            int end = 0;
            while (end < text.length()) {
                int next = text.offsetByCodePoints(end, 1);
                if (fm.stringWidth(text.substring(0, next) + "…") > limit) break;
                end = next;
            }
            return text.substring(0, end) + "…";
        }

        private int toInt(Object o) {
            return o instanceof Number n ? n.intValue() : 0;
        }
    }

    /* ---------------- 表格模型 ---------------- */

    private static final class CategoryModel extends Widgets.ListModel<Map<String, Object>> {
        @Override
        protected String[] columns() {
            return new String[]{"分类", "借阅次数", "占比"};
        }

        @Override
        protected Object cell(Map<String, Object> row, int column) {
            int total = rows.stream().mapToInt(r -> r.get("cnt") instanceof Number n ? n.intValue() : 0).sum();
            int cnt = row.get("cnt") instanceof Number n ? n.intValue() : 0;
            return switch (column) {
                case 0 -> String.valueOf(row.get("name"));
                case 1 -> String.valueOf(cnt);
                case 2 -> total == 0 ? "0.0%" : String.format("%.1f%%", cnt * 100.0 / total);
                default -> "";
            };
        }
    }

    private static final class OverdueModel extends Widgets.ListModel<BorrowRecord> {
        @Override
        protected String[] columns() {
            return new String[]{"读者", "图书", "应还日", "逾期天数", "应缴罚金", "催还"};
        }

        @Override
        protected Object cell(BorrowRecord r, int column) {
            return switch (column) {
                case 0 -> (r.getReaderName() == null ? "-" : r.getReaderName())
                        + (r.getReaderNo() == null ? "" : " " + r.getReaderNo());
                case 1 -> r.getBookTitle();
                case 2 -> r.getDueDate() == null ? "" : r.getDueDate().format(FMT);
                case 3 -> String.valueOf(r.overdueDays());
                case 4 -> r.calcFine().toPlainString();
                case 5 -> "发送提醒";
                default -> "";
            };
        }
    }
}
