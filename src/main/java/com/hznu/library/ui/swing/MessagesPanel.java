package com.hznu.library.ui.swing;

import com.hznu.library.entity.Message;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.MessageService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 读者消息中心：展示借阅回执、归还回执和逾期提醒。
 * 消息由后台扫描和借阅事务自动生成，读者只负责查看与标记已读。
 */
public class MessagesPanel extends JPanel implements MainFrame.Refreshable {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final MainFrame frame;
    private final MessageService messageService = new MessageService();
    private final JCheckBox unreadOnly = new JCheckBox("只看未读");
    private final JLabel countLabel = new JLabel();
    private final MessageModel model = new MessageModel();
    private final Widgets.Table table = new Widgets.Table(model);

    public MessagesPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 24, 16, 24));

        add(buildToolbar(), BorderLayout.NORTH);

        Widgets.Card card = new Widgets.Card(new BorderLayout());
        int[] widths = {64, 92, 164, 320, 130, 90};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.getColumnModel().getColumn(0).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean s,
                                                           boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                l.setBorder(new EmptyBorder(0, 12, 0, 12));
                l.setFont(Theme.font(12, "未读".equals(v) ? Font.BOLD : Font.PLAIN));
                l.setForeground("未读".equals(v) ? Theme.DANGER : Theme.MUTED);
                if (!s) {
                    l.setBackground(r % 2 == 0 ? Color.WHITE : Theme.ROW_ALT);
                }
                return l;
            }
        });
        table.getColumnModel().getColumn(5).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean s,
                                                           boolean f, int r, int c) {
                JLabel l = (JLabel) super.getTableCellRendererComponent(t, v, s, f, r, c);
                l.setBorder(new EmptyBorder(0, 12, 0, 12));
                l.setFont(Theme.font(12, Font.BOLD));
                l.setForeground("标为已读".equals(v) ? Theme.PRIMARY : Theme.MUTED);
                if (!s) {
                    l.setBackground(r % 2 == 0 ? Color.WHITE : Theme.ROW_ALT);
                }
                return l;
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.getSelectedRow();
                int col = table.getSelectedColumn();
                Message message = model.getRow(row);
                if (message == null) {
                    return;
                }
                if (e.getClickCount() == 1 && col == 5) {
                    if (!message.isRead()) {
                        markRead(message);
                    }
                } else if (e.getClickCount() == 2) {
                    showMessage(message);
                    if (!message.isRead()) {
                        markRead(message);
                    }
                }
            }
        });
        card.add(Widgets.titled("消息列表", "双击查看完整内容", Widgets.scroll(table)),
                BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);
    }

    private JPanel buildToolbar() {
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        unreadOnly.setOpaque(false);
        unreadOnly.setFont(Theme.SMALL);
        unreadOnly.setForeground(Theme.TEXT);
        unreadOnly.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        unreadOnly.addActionListener(e -> load());
        countLabel.setFont(Theme.SMALL);
        countLabel.setForeground(Theme.MUTED);
        left.add(unreadOnly);
        left.add(countLabel);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        Widgets.Btn allRead = new Widgets.Btn("全部标为已读", false, null);
        allRead.setPreferredSize(new Dimension(116, 34));
        allRead.addActionListener(e -> markAllRead());
        right.add(allRead);
        return Widgets.toolbar(left, right);
    }

    @Override
    public void refresh() {
        load();
    }

    private void load() {
        try {
            int userId = frame.session().getUserId();
            List<Message> rows = messageService.listByUser(userId, unreadOnly.isSelected());
            model.setRows(rows);
            countLabel.setText("未读 " + messageService.countUnread(userId) + " 条");
            frame.refreshMessageBadge();
        } catch (DataAccessException e) {
            frame.status().err("读取消息失败：" + e.getMessage());
        }
    }

    private void markRead(Message message) {
        try {
            messageService.markRead(message.getMessageId(), frame.session().getUserId());
            load();
            frame.status().ok("消息已标为已读");
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        } catch (DataAccessException e) {
            frame.status().err("更新消息失败：" + e.getMessage());
        }
    }

    private void markAllRead() {
        try {
            int userId = frame.session().getUserId();
            int changed = messageService.markAllRead(userId);
            load();
            frame.status().ok(changed > 0 ? "已标记 " + changed + " 条消息为已读" : "没有未读消息");
        } catch (DataAccessException e) {
            frame.status().err("标记消息失败：" + e.getMessage());
        }
    }

    private void showMessage(Message message) {
        String time = message.getCreateTime() == null ? "" : message.getCreateTime().format(FMT);
        JOptionPane.showMessageDialog(frame,
                message.getContent() + (time.isEmpty() ? "" : "\n\n时间：" + time),
                message.getTitle(), JOptionPane.INFORMATION_MESSAGE);
    }

    private static final class MessageModel extends Widgets.ListModel<Message> {

        @Override
        protected String[] columns() {
            return new String[]{"状态", "类型", "标题", "内容", "时间", "操作"};
        }

        @Override
        protected Object cell(Message m, int column) {
            return switch (column) {
                case 0 -> m.isRead() ? "已读" : "未读";
                case 1 -> m.getTypeLabel();
                case 2 -> m.getTitle();
                case 3 -> summary(m.getContent());
                case 4 -> m.getCreateTime() == null ? "" : m.getCreateTime().format(FMT);
                case 5 -> m.isRead() ? "已读" : "标为已读";
                default -> "";
            };
        }

        private String summary(String text) {
            if (text == null) {
                return "";
            }
            String flat = text.replace('\n', ' ');
            return flat.length() <= 46 ? flat : flat.substring(0, 45) + "…";
        }
    }
}
