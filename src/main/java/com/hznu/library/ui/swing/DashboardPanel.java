package com.hznu.library.ui.swing;

import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.User;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BookService;
import com.hznu.library.service.BorrowService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 工作台：四张 KPI 卡 + 最近借阅 + 近 7 日借阅量。
 * 数据全部来自 Service，面板本身不含任何业务判断。
 */
public class DashboardPanel extends JPanel implements MainFrame.Refreshable {

    private final MainFrame frame;
    private final BookService bookService = new BookService();
    private final BorrowService borrowService = new BorrowService();

    private final KpiCard copiesCard = new KpiCard("馆藏总量", "册", Theme.PRIMARY);
    private final KpiCard activeCard = new KpiCard("当前在借", "册", Theme.ACCENT);
    private final KpiCard todayCard = new KpiCard("今日借出", "次", new Color(0x5C6BC0));
    private final KpiCard overdueCard = new KpiCard("逾期未还", "条", Theme.WARN);

    private final RecentModel recentModel = new RecentModel();
    private final Widgets.Table recentTable = new Widgets.Table(recentModel);
    private final BarChart chart = new BarChart();

    public DashboardPanel(MainFrame frame, User session) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        setBorder(new EmptyBorder(16, 24, 18, 24));

        JPanel kpis = new JPanel(new GridLayout(1, 4, 16, 0));
        kpis.setOpaque(false);
        kpis.add(copiesCard);
        kpis.add(activeCard);
        kpis.add(todayCard);
        kpis.add(overdueCard);
        add(kpis, BorderLayout.NORTH);

        JPanel mid = new JPanel(null) {
            @Override public void doLayout() {
                int width = getWidth() - 16;
                int split = (int) (width * .57);
                getComponent(0).setBounds(0, 0, split, getHeight());
                getComponent(1).setBounds(split + 16, 0, width - split, getHeight());
            }
        };
        mid.setOpaque(false);

        Widgets.Card recentCard = new Widgets.Card(new BorderLayout());
        recentTable.getColumnModel().getColumn(0).setPreferredWidth(120);
        recentTable.getColumnModel().getColumn(1).setPreferredWidth(190);
        recentTable.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent event) {
                BorrowRecord record = recentModel.getRow(recentTable.rowAtPoint(event.getPoint()));
                if (record != null && recentTable.columnAtPoint(event.getPoint()) == 1) {
                    BookDetailDialog.open(frame, record.getBookId(), null);
                }
            }
        });
        recentCard.add(Widgets.titled("当前借阅", "最多显示 10 条", Widgets.scroll(recentTable)),
                BorderLayout.CENTER);
        mid.add(recentCard);

        Widgets.Card chartCard = new Widgets.Card(new BorderLayout());
        chartCard.add(Widgets.titled("近 7 日借阅量", "单位：次", chart), BorderLayout.CENTER);
        mid.add(chartCard);

        add(mid, BorderLayout.CENTER);
    }

    @Override
    public void refresh() {
        try {
            copiesCard.setValue(String.valueOf(bookService.totalCopies()));
            copiesCard.setNote("含已借出的图书");
            activeCard.setValue(String.valueOf(borrowService.countActive()));
            activeCard.setNote("含逾期未还");
            todayCard.setValue(String.valueOf(borrowService.countToday()));
            todayCard.setNote("今日累计借阅");
            List<BorrowRecord> overdue = borrowService.listOverdue();
            overdueCard.setValue(String.valueOf(overdue.size()));
            overdueCard.setNote(overdue.isEmpty() ? "暂无逾期" : "需催还");

            List<BorrowRecord> active = borrowService.listActive();
            recentModel.setRows(active.size() > 10 ? active.subList(0, 10) : active);

            int[] week = borrowService.last7Days();
            chart.setData(week);
        } catch (DataAccessException e) {
            frame.status().err("读取数据失败：" + e.getMessage());
        }
    }

    /* ---------------- KPI 卡 ---------------- */

    private static final class KpiCard extends Widgets.Card {
        private final JLabel valueLabel = new JLabel("0");
        private final JLabel noteLabel = new JLabel(" ");
        private final JLabel unitLabel;

        KpiCard(String label, String unit, Color tone) {
            super(new BorderLayout());
            setBorder(new EmptyBorder(16, 18, 16, 16));
            unitLabel = new JLabel("  " + unit);
            unitLabel.setFont(Theme.TINY);
            unitLabel.setForeground(Theme.MUTED);

            JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
            top.setOpaque(false);
            JLabel dot = new JLabel("●  ");
            dot.setFont(Theme.font(9, Font.PLAIN));
            dot.setForeground(tone);
            JLabel l = new JLabel(label);
            l.setFont(Theme.BODY);
            l.setForeground(Theme.MUTED);
            top.add(dot);
            top.add(l);
            add(top, BorderLayout.NORTH);

            JPanel mid = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 2));
            mid.setOpaque(false);
            valueLabel.setFont(Theme.KPI);
            valueLabel.setForeground(tone);
            mid.add(valueLabel);
            mid.add(unitLabel);
            add(mid, BorderLayout.CENTER);

            noteLabel.setFont(Theme.TINY);
            noteLabel.setForeground(Theme.MUTED);
            add(noteLabel, BorderLayout.SOUTH);
        }

        void setValue(String v) {
            valueLabel.setText(v);
        }

        void setNote(String v) {
            noteLabel.setText(v);
        }
    }

    /* ---------------- 表格模型 ---------------- */

    private static final class RecentModel extends Widgets.ListModel<BorrowRecord> {
        private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("MM-dd");

        @Override
        protected String[] columns() {
            return new String[]{"读者", "图书", "借出日", "应还日", "状态"};
        }

        @Override
        protected Object cell(BorrowRecord r, int column) {
            return switch (column) {
                case 0 -> (r.getReaderName() == null ? "-" : r.getReaderName())
                        + (r.getReaderNo() == null ? "" : " " + r.getReaderNo());
                case 1 -> r.getBookTitle();
                case 2 -> r.getBorrowDate() == null ? "" : r.getBorrowDate().format(FMT);
                case 3 -> r.getDueDate() == null ? "" : r.getDueDate().format(FMT);
                case 4 -> r.isOverdue() ? "已逾期" : r.getBorrowStatus().getLabel();
                default -> "";
            };
        }
    }

    /* ---------------- 柱状图 ---------------- */

    private static final class BarChart extends JPanel {
        private int[] values = new int[]{0, 0, 0, 0, 0, 0, 0};

        BarChart() {
            setOpaque(false);
        }

        void setData(int[] data) {
            if (data != null && data.length == 7) {
                values = data;
            }
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            int w = getWidth();
            int padL = 16, padR = 16;
            int baseY = getHeight() - 42;
            int maxH = Math.max(1, baseY - 94);
            g.setFont(Theme.H1);
            g.setColor(Theme.TEXT);
            g.drawString(java.util.Arrays.stream(values).sum() + " 次", 18, 32);
            g.setFont(Theme.SMALL);
            g.setColor(Theme.MUTED);
            g.drawString("近七日累计", 18, 54);
            for (int i = 0; i <= 4; i++) {
                g.setColor(Theme.BORDER);
                int y = baseY - i * maxH / 4;
                g.drawLine(padL, y, w - padR, y);
            }
            int max = 1;
            for (int v : values) {
                max = Math.max(max, v);
            }
            int gap = Math.max(8, w / 28);
            int bw = Math.max(8, (w - padL - padR - gap * (values.length - 1)) / values.length);
            g.setColor(new Color(0xEFF3F9));
            g.fillRect(padL, baseY, w - padL - padR, 1);
            for (int i = 0; i < values.length; i++) {
                int bh = (int) Math.round(maxH * (values[i] / (double) max));
                int x = padL + i * (bw + gap);
                boolean today = i == values.length - 1;
                g.setColor(today ? Theme.PRIMARY : new Color(0x8BCDBE));
                g.fillRoundRect(x, baseY - bh, bw, Math.max(2, bh), 6, 6);
                g.setColor(Theme.MUTED);
                g.setFont(Theme.TINY);
                FontMetrics fm = g.getFontMetrics();
                String v = String.valueOf(values[i]);
                g.drawString(v, x + (bw - fm.stringWidth(v)) / 2, baseY - bh - 6);
                String s = today ? "今天" : java.time.LocalDate.now().minusDays(6 - i)
                        .format(DateTimeFormatter.ofPattern("M/d"));
                g.drawString(s, x + (bw - fm.stringWidth(s)) / 2, baseY + 18);
            }
            g.dispose();
        }
    }
}
