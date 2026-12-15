package com.hznu.library.ui.swing;

import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.service.UserService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * 修改密码。原密码校验与复杂度检查都在 Service 里，
 * 这里只负责收集输入并把错误消息显示出来。
 */
public class PasswordDialog extends JDialog {

    private final UserService userService = new UserService();
    private final User session;

    private final Widgets.PasswordField oldField = new Widgets.PasswordField("当前密码", 20);
    private final Widgets.PasswordField newField = new Widgets.PasswordField("新密码，至少 6 位", 20);
    private final Widgets.PasswordField confirmField = new Widgets.PasswordField("再次输入新密码", 20);
    private final JLabel errorLabel = new JLabel(" ");

    public PasswordDialog(Frame owner, User session) {
        super(owner, "修改密码", true);
        this.session = session;
        setSize(396, 337);
        setResizable(false);
        setLocationRelativeTo(owner);
        setContentPane(buildContent());
    }

    private JPanel buildContent() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(18, 22, 14, 22));

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.add(row("当前密码", oldField));
        form.add(row("新密码", newField));
        form.add(row("确认新密码", confirmField));
        form.add(Box.createVerticalStrut(6));
        errorLabel.setFont(Theme.TINY);
        errorLabel.setForeground(Theme.DANGER);
        errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(errorLabel);
        root.add(form, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        Widgets.Btn cancel = new Widgets.Btn("取消", false, null);
        cancel.addActionListener(e -> dispose());
        Widgets.Btn save = new Widgets.Btn("确认修改", true, Theme.PRIMARY);
        save.addActionListener(e -> save());
        getRootPane().setDefaultButton(save);
        actions.add(cancel);
        actions.add(save);
        root.add(actions, BorderLayout.SOUTH);
        return root;
    }

    private JPanel row(String label, JComponent field) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.setOpaque(false);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        p.setBorder(new EmptyBorder(4, 0, 4, 0));
        JLabel l = new JLabel(label);
        l.setFont(Theme.TINY);
        l.setForeground(Theme.MUTED);
        p.add(l, BorderLayout.NORTH);
        field.setPreferredSize(new Dimension(280, 34));
        p.add(field, BorderLayout.CENTER);
        return p;
    }

    private void save() {
        String newPwd = new String(newField.getPassword());
        String confirm = new String(confirmField.getPassword());
        if (!newPwd.equals(confirm)) {
            errorLabel.setText("两次输入的新密码不一致");
            return;
        }
        try {
            userService.changePassword(session.getUserId(),
                    new String(oldField.getPassword()), newPwd, confirm);
            JOptionPane.showMessageDialog(this, "密码已修改，请使用新密码重新登录", "成功",
                    JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (com.hznu.library.exception.DataAccessException e) {
            errorLabel.setText("保存失败，请检查数据库连接");
        } catch (BizException e) {
            errorLabel.setText(e.getMessage());
        }
    }
}
