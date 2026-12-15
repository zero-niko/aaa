package com.hznu.library.ui.swing;

import com.hznu.library.entity.Reader;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.service.UserService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * 新增 / 编辑读者。新增时必须填登录名与初始密码，
 * 编辑时不改密码（改密走独立的"修改密码"）。
 */
public class ReaderEditDialog extends JDialog {

    private final UserService userService;
    private final User origin;
    private final boolean isNew;

    private final Widgets.Field readerNoField = new Widgets.Field("如 R001", 20);
    private final Widgets.Field nameField = new Widgets.Field("真实姓名", 20);
    private final Widgets.Field usernameField = new Widgets.Field("登录名，新增后不可改", 20);
    private final Widgets.PasswordField passwordField = new Widgets.PasswordField("初始密码，至少 6 位", 20);
    private final Widgets.PasswordField confirmField = new Widgets.PasswordField("再次输入初始密码", 20);
    private final Widgets.Field phoneField = new Widgets.Field("手机号", 20);
    private final Widgets.Field maxBorrowField = new Widgets.Field("可借册数", 20);
    private final Widgets.Field borrowDaysField = new Widgets.Field("可借天数", 20);
    private final JLabel errorLabel = new JLabel(" ");
    private boolean saved;

    public ReaderEditDialog(Frame owner, User user, UserService userService) {
        super(owner, user == null ? "新增读者" : "编辑读者", true);
        this.userService = userService;
        this.origin = user;
        this.isNew = user == null;
        setSize(640, 440);
        setMinimumSize(new Dimension(520, 428));
        setLocationRelativeTo(owner);
        setContentPane(buildContent());

        if (!isNew) {
            Reader r = (Reader) user;
            readerNoField.setText(r.getReaderNo());
            nameField.setText(r.getRealName());
            usernameField.setText(r.getUsername());
            usernameField.setEditable(false);
            passwordField.setVisible(false);
            passwordField.setEnabled(false);
            phoneField.setText(r.getPhone());
            maxBorrowField.setText(String.valueOf(r.getMaxBorrow()));
            borrowDaysField.setText(String.valueOf(r.getBorrowDays()));
        } else {
            maxBorrowField.setText("5");
            borrowDaysField.setText("30");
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
        form.setLayout(new GridLayout(0, 2, 16, 4));
        form.add(row("读者编号", readerNoField));
        form.add(row("姓名", nameField));
        form.add(row("登录名", usernameField));
        form.add(row("手机号", phoneField));
        if (isNew) {
            form.add(row("初始密码", passwordField));
            form.add(row("确认密码", confirmField));
        }
        form.add(row("可借上限（册）", maxBorrowField));
        form.add(row("可借天数", borrowDaysField));
        errorLabel.setBorder(new EmptyBorder(6, 0, 10, 0));
        errorLabel.setFont(Theme.TINY);
        errorLabel.setForeground(Theme.DANGER);
        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.add(form, BorderLayout.CENTER);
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
        try {
            if (isNew) {
                Reader reader = new Reader();
                reader.setReaderNo(readerNoField.getText().trim());
                reader.setUsername(usernameField.getText().trim());
                reader.setRealName(nameField.getText().trim());
                reader.setPhone(phoneField.getText().trim());
                reader.setMaxBorrow(parseInt(maxBorrowField.getText(), 5));
                reader.setBorrowDays(parseInt(borrowDaysField.getText(), 30));
                reader.setStatus(1);
                userService.register(reader, new String(passwordField.getPassword()), new String(confirmField.getPassword()));
            } else {
                Reader reader = (Reader) origin;
                reader.setReaderNo(readerNoField.getText().trim());
                reader.setRealName(nameField.getText().trim());
                reader.setPhone(phoneField.getText().trim());
                reader.setMaxBorrow(parseInt(maxBorrowField.getText(), 5));
                reader.setBorrowDays(parseInt(borrowDaysField.getText(), 30));
                userService.updateProfile(reader);
            }
            saved = true;
            dispose();
        } catch (BizException e) {
            errorLabel.setText(e.getMessage());
        }
    }

    private int parseInt(String text, int fallback) {
        try {
            return Integer.parseInt(text.trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
