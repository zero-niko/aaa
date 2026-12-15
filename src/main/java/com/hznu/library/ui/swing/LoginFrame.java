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
        JPanel left = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                super.paintComponent(graphics);
                Graphics2D g = (Graphics2D) graphics.create();
                Theme.aa(g);
                int w = getWidth(), h = getHeight();
                g.setPaint(new GradientPaint(0, 0, Theme.SIDEBAR, w, h, new Color(0x12534E)));
                g.fillRect(0, 0, w, h);
                g.setColor(new Color(139, 227, 193, 44));
                for (int i = 0; i < 9; i++) {
                    int radius = 110 + 12 * i;
                    g.drawOval(w - radius, -radius, radius * 2, radius * 2);
                }
                // 书脊沿窗口底边排列，避开登录标题。
                int[] heights = {75, 100, 90, 60, 82, 104, 96, 74, 64};
                for (int i = 0; i < heights.length; i++) {
                    int x = 56 + i * 23, y = h - heights[i];
                    g.setColor(new Color(150, 232, 204, 32 + 14 * (i % 3)));
                    g.fillRoundRect(x, y, 19, heights[i] + 6, 5, 5);
                    g.setColor(new Color(190, 255, 235, 96));
                    g.drawLine(x + 4, y + 9, x + 14, y + 9);
                    g.drawLine(x + 4, y + 13, x + 14, y + 13);
                }
                g.dispose();
            }
        };
        left.setBackground(Theme.SIDEBAR);
        left.setPreferredSize(new Dimension(440, 0));
        JPanel inner = new JPanel();
        inner.setOpaque(false);
        inner.setLayout(new BoxLayout(inner, BoxLayout.Y_AXIS));
        inner.setBorder(new EmptyBorder(0, 56, 0, 46));

        JLabel mark = Widgets.logo(48);
        mark.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t1 = new JLabel("图书管理系统");
        t1.setFont(Theme.font(30, Font.BOLD));
        t1.setForeground(Color.WHITE);
        t1.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t2 = new JLabel("LIBRARY MANAGEMENT SYSTEM");
        t2.setFont(Theme.font(10.5f, Font.PLAIN));
        t2.setForeground(new Color(0x96BAB7));
        t2.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel t3 = new JLabel("馆藏 · 借阅 · 读者 · 统计，一处管理");
        t3.setFont(Theme.font(13, Font.PLAIN));
        t3.setForeground(new Color(0xB4CFCE));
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

        usernameField.setAlignmentX(Component.LEFT_ALIGNMENT);
        passwordField.setAlignmentX(Component.LEFT_ALIGNMENT);
        usernameField.setMaximumSize(new Dimension(340, 42));
        usernameField.setPreferredSize(new Dimension(340, 42));
        passwordField.setMaximumSize(new Dimension(340, 42));
        passwordField.setPreferredSize(new Dimension(340, 42));

        Widgets.Btn loginBtn = new Widgets.Btn("登 录", true, Theme.PRIMARY);
        loginBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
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
