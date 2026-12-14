package com.hznu.library.ui.swing;

import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.UserService;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * 登录窗口。左右分栏：左侧品牌区，右侧表单。
 * 登录失败统一提示"用户名或密码错误"，连续 5 次失败锁定 5 分钟。
 */
public class LoginFrame extends JFrame {

    private final UserService userService = new UserService();
    private final Widgets.Field usernameField = new Widgets.Field("用户名 / 读者卡号", 20);
    private final Widgets.PasswordField passwordField = new Widgets.PasswordField("请输入密码", 20);
    private final JLabel errorLabel = new JLabel(" ");
    private int failedAttempts;
    private long lockedUntil;

    public LoginFrame() {
        setTitle("图书管理系统 · 登录");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1000, 640);
        setLocationRelativeTo(null);
        setContentPane(buildContent());
        getRootPane().setDefaultButton(null);
        // 回车直接登录
        getRootPane().registerKeyboardAction(this::doLogin,
                KeyStroke.getKeyStroke("ENTER"), JComponent.WHEN_IN_FOCUSED_WINDOW);
    }

    private JPanel buildContent() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Color.WHITE);

        /* 左侧品牌区 */
        JPanel left = new JPanel(new BorderLayout());
        left.setBackground(Theme.SIDEBAR);
        left.setPreferredSize(new Dimension(440, 0));
        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setBorder(new EmptyBorder(0, 56, 0, 40));

        JLabel mark = new JLabel("图", SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.aa(g);
                g.setColor(Theme.PRIMARY);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g.dispose();
                super.paintComponent(g0);
            }
        };
        mark.setForeground(Color.WHITE);
        mark.setFont(Theme.font(20, Font.BOLD));
        mark.setPreferredSize(new Dimension(44, 44));
        mark.setMaximumSize(new Dimension(44, 44));
        mark.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t1 = new JLabel("图书管理系统");
        t1.setFont(Theme.font(30, Font.BOLD));
        t1.setForeground(Color.WHITE);
        t1.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t2 = new JLabel("LIBRARY MANAGEMENT SYSTEM");
        t2.setFont(Theme.font(10.5f, Font.PLAIN));
        t2.setForeground(new Color(0x7F8CA6));
        t2.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t3 = new JLabel("馆藏 · 借阅 · 读者 · 统计，一处管理");
        t3.setFont(Theme.font(13, Font.PLAIN));
        t3.setForeground(new Color(0xB9C4D6));
        t3.setAlignmentX(Component.LEFT_ALIGNMENT);

        inner.add(Box.createVerticalGlue());
        inner.add(mark);
        inner.add(Box.createVerticalStrut(22));
        inner.add(t1);
        inner.add(Box.createVerticalStrut(6));
        inner.add(t2);
        inner.add(Box.createVerticalStrut(26));
        inner.add(t3);
        inner.add(Box.createVerticalGlue());
        left.add(inner, BorderLayout.CENTER);

        /* 右侧表单 */
        JPanel right = new JPanel(new GridBagLayout());
        right.setBackground(Color.WHITE);
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setPreferredSize(new Dimension(340, 380));

        JLabel h = new JLabel("账号登录");
        h.setFont(Theme.font(22, Font.BOLD));
        h.setForeground(Theme.TEXT);
        h.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel sub = new JLabel("请使用管理员或读者账号进入系统");
        sub.setFont(Theme.SMALL);
        sub.setForeground(Theme.MUTED);
        sub.setAlignmentX(Component.LEFT_ALIGNMENT);

        usernameField.setMaximumSize(new Dimension(340, 42));
        usernameField.setPreferredSize(new Dimension(340, 42));
        passwordField.setMaximumSize(new Dimension(340, 42));
        passwordField.setPreferredSize(new Dimension(340, 42));

        Widgets.Btn loginBtn = new Widgets.Btn("登 录", true, Theme.PRIMARY);
        loginBtn.setMaximumSize(new Dimension(340, 42));
        loginBtn.setPreferredSize(new Dimension(340, 42));
        loginBtn.addActionListener(this::doLogin);

        errorLabel.setFont(Theme.TINY);
        errorLabel.setForeground(Theme.DANGER);
        errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel tip = new JLabel("默认：admin / 123456（管理员）· R001 / 123456（读者）");
        tip.setFont(Theme.font(10, Font.PLAIN));
        tip.setForeground(Theme.MUTED);
        tip.setAlignmentX(Component.LEFT_ALIGNMENT);

        form.add(h);
        form.add(Box.createVerticalStrut(6));
        form.add(sub);
        form.add(Box.createVerticalStrut(28));
        form.add(label("用户名"));
        form.add(Box.createVerticalStrut(6));
        form.add(usernameField);
        form.add(Box.createVerticalStrut(16));
        form.add(label("密码"));
        form.add(Box.createVerticalStrut(6));
        form.add(passwordField);
        form.add(Box.createVerticalStrut(8));
        form.add(errorLabel);
        form.add(Box.createVerticalStrut(14));
        form.add(loginBtn);
        form.add(Box.createVerticalStrut(14));
        form.add(tip);
        right.add(form);

        root.add(left, BorderLayout.WEST);
        root.add(right, BorderLayout.CENTER);
        return root;
    }

    private JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.TINY);
        l.setForeground(Theme.MUTED);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        return l;
    }

    private void doLogin(ActionEvent ignored) {
        doLogin();
    }

    private void doLogin() {
        long now = System.currentTimeMillis();
        if (now < lockedUntil) {
            long left = (lockedUntil - now) / 1000;
            errorLabel.setText("尝试次数过多，请 " + left + " 秒后再试");
            return;
        }
        try {
            User user = userService.login(usernameField.getText(),
                    new String(passwordField.getPassword()));
            failedAttempts = 0;
            MainFrame frame = new MainFrame(user);
            frame.setVisible(true);
            dispose();
        } catch (BizException e) {
            failedAttempts++;
            errorLabel.setText(e.getMessage());
            if (failedAttempts >= 5) {
                lockedUntil = System.currentTimeMillis() + 5 * 60 * 1000L;
                errorLabel.setText("连续 5 次失败，账号锁定 5 分钟");
                failedAttempts = 0;
            }
        } catch (DataAccessException e) {
            errorLabel.setText("数据库连接失败，请检查 db.properties");
            e.printStackTrace();
        }
    }
}
