package com.hznu.library.ui.swing;

import com.hznu.library.entity.Reader;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BorrowService;
import com.hznu.library.service.UserService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

/**
 * 读者管理：检索、新增、编辑、启用/停用。
 * 每个读者的在借与逾期数由 BorrowService 现算，不冗余存储。
 */
public class ReadersPanel extends JPanel implements MainFrame.Refreshable {

    private final MainFrame frame;
    private final UserService userService = new UserService();
    private final BorrowService borrowService = new BorrowService();

    private final Widgets.Field keywordField = new Widgets.Field("姓名 / 卡号 / 手机号", 20);
    private final Widgets.Select roleSelect = new Widgets.Select("全部角色", "管理员", "读者");
    private final Widgets.Select statusSelect = new Widgets.Select("全部状态", "启用", "停用");
    private final UserModel model = new UserModel();
    private final Widgets.Table table = new Widgets.Table(model);

    public ReadersPanel(MainFrame frame, User session) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 14));
        setBorder(new EmptyBorder(16, 24, 16, 24));

        add(buildFilterBar(), BorderLayout.NORTH);

        Widgets.Card card = new Widgets.Card(new BorderLayout());
        int[] widths = {84, 110, 84, 90, 66, 66, 76, 76};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    openEditor(model.getRow(table.getSelectedRow()));
                }
            }
        });
        card.add(Widgets.titled("读者列表", "双击行可编辑", Widgets.scroll(table)), BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);
    }

    private JPanel buildFilterBar() {
        Widgets.Card bar = new Widgets.Card(new BorderLayout());
        bar.setPreferredSize(new Dimension(0, 62));
        bar.setBorder(new EmptyBorder(14, 16, 14, 16));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        left.setOpaque(false);
        keywordField.setPreferredSize(new Dimension(200, 34));
        keywordField.addActionListener(e -> load());
        left.add(keywordField);
        roleSelect.setPreferredSize(new Dimension(104, 34));
        left.add(roleSelect);
        statusSelect.setPreferredSize(new Dimension(100, 34));
        left.add(statusSelect);
        Widgets.Btn search = new Widgets.Btn("查询", true, Theme.PRIMARY);
        search.setPreferredSize(new Dimension(72, 34));
        search.addActionListener(e -> load());
        left.add(search);
        Widgets.Btn reset = new Widgets.Btn("重置", false, null);
        reset.setPreferredSize(new Dimension(68, 34));
        reset.addActionListener(e -> {
            keywordField.setText("");
            roleSelect.setSelectedIndex(0);
            statusSelect.setSelectedIndex(0);
            load();
        });
        left.add(reset);
        bar.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        right.setOpaque(false);
        Widgets.Btn add = new Widgets.Btn("+ 新增读者", true, Theme.ACCENT);
        add.addActionListener(e -> openEditor(null));
        Widgets.Btn toggle = new Widgets.Btn("启用/停用", false, null);
        toggle.setPreferredSize(new Dimension(96, 34));
        toggle.addActionListener(e -> toggleStatus());
        right.add(add);
        right.add(toggle);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    @Override
    public void refresh() {
        load();
    }

    private void load() {
        try {
            String role = switch (roleSelect.getSelectedIndex()) {
                case 1 -> "ADMIN";
                case 2 -> "READER";
                default -> null;
            };
            Integer status = switch (statusSelect.getSelectedIndex()) {
                case 1 -> 1;
                case 2 -> 0;
                default -> null;
            };
            List<User> list = userService.search(keywordField.getText().trim(), role, status);
            model.setRows(list);
        } catch (DataAccessException e) {
            frame.status().err("读取读者失败：" + e.getMessage());
        }
    }

    private void openEditor(User user) {
        ReaderEditDialog dialog = new ReaderEditDialog(frame, user, userService);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            frame.status().ok(user == null ? "新增读者成功" : "读者信息已保存");
            load();
        }
    }

    private void toggleStatus() {
        User user = model.getRow(table.getSelectedRow());
        if (user == null) {
            frame.status().err("请先选择一个账号");
            return;
        }
        if (user.getUserId() == frame.session().getUserId()) {
            frame.status().err("不能停用当前登录的账号");
            return;
        }
        boolean enable = !user.isEnabled();
        int r = JOptionPane.showConfirmDialog(frame,
                (enable ? "确定启用 " : "确定停用 ") + user.displayName() + "？",
                "确认", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (r != JOptionPane.OK_OPTION) {
            return;
        }
        try {
            userService.toggleStatus(user.getUserId(), enable);
            frame.status().ok((enable ? "已启用 " : "已停用 ") + user.displayName());
            load();
        } catch (BizException e) {
            frame.status().err(e.getMessage());
        }
    }

    /* ---------------- 表格模型 ---------------- */

    private final class UserModel extends Widgets.ListModel<User> {
        @Override
        protected String[] columns() {
            return new String[]{"卡号", "姓名", "角色", "可借上限", "在借", "逾期", "状态", "操作"};
        }

        @Override
        protected Object cell(User u, int column) {
            int borrowing = borrowService.listByUser(u.getUserId(), true).size();
            long overdue = borrowService.listByUser(u.getUserId(), true).stream()
                    .filter(r -> r.overdueDays() > 0).count();
            return switch (column) {
                case 0 -> u instanceof Reader r && r.getReaderNo() != null ? r.getReaderNo() : u.getUsername();
                case 1 -> u.getRealName() == null ? "" : u.getRealName();
                case 2 -> u.roleLabel();
                case 3 -> "ADMIN".equals(u.getRole()) ? "—" : String.valueOf(u.getMaxBorrow());
                case 4 -> "ADMIN".equals(u.getRole()) ? "—" : String.valueOf(borrowing);
                case 5 -> "ADMIN".equals(u.getRole()) ? "—" : String.valueOf(overdue);
                case 6 -> u.isEnabled() ? "启用" : "停用";
                case 7 -> "编辑";
                default -> "";
            };
        }
    }
}
