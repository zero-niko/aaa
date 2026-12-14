package com.hznu.library.ui.swing;

import com.hznu.library.entity.User;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * 主窗口：左侧导航 + 顶部状态条 + 内容区（CardLayout）+ 底部状态栏。
 *
 * 页面按角色装配——管理员看到五个管理页，读者只看到图书查询与我的借阅。
 * 权限隔离在装配环节完成，而不是在每个功能入口写 if (isAdmin)。
 */
public class MainFrame extends JFrame {

    /** 页面切换后需要重新读数据的面板实现此接口 */
    public interface Refreshable {
        void refresh();
    }

    private static final class Page {
        final String title;
        final String subtitle;
        final int icon;
        final JComponent panel;

        Page(String title, String subtitle, int icon, JComponent panel) {
            this.title = title;
            this.subtitle = subtitle;
            this.icon = icon;
            this.panel = panel;
        }
    }

    private final User session;
    private final List<Page> pages = new ArrayList<>();
    private final List<NavItem> navItems = new ArrayList<>();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JLabel pageTitle = new JLabel();
    private final JLabel pageSubtitle = new JLabel();
    private final JLabel userLabel = new JLabel();
    private final Widgets.StatusBar statusBar = new Widgets.StatusBar();
    private int current;

    public MainFrame(User session) {
        this.session = session;
        setTitle("图书管理系统 · " + session.displayName());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1240, 800);
        setMinimumSize(new Dimension(1120, 700));
        setLocationRelativeTo(null);

        buildPages();
        setContentPane(buildRoot());
        select(0);
    }

    public User session() {
        return session;
    }

    public Widgets.StatusBar status() {
        return statusBar;
    }

    public boolean isAdmin() {
        return "ADMIN".equals(session.getRole());
    }

    private void buildPages() {
        content.setOpaque(false);
        if (isAdmin()) {
            pages.add(new Page("工作台", "今日概览与待办提醒", 0, new DashboardPanel(this, session)));
            pages.add(new Page("图书管理", "馆藏检索 · 支持 * 与 ? 通配符", 1, new BooksPanel(this, session)));
            pages.add(new Page("借阅办理", "借出与归还办理", 2, new BorrowPanel(this, session)));
            pages.add(new Page("读者管理", "读者档案与借阅权限", 3, new ReadersPanel(this, session)));
            pages.add(new Page("统计报表", "借阅排行与分类统计", 4, new StatsPanel(this, session)));
        } else {
            pages.add(new Page("图书查询", "馆藏检索 · 支持 * 与 ? 通配符", 1, new BooksPanel(this, session)));
            pages.add(new Page("我的借阅", "当前借阅与历史记录", 2, new BorrowPanel(this, session)));
        }
        for (int i = 0; i < pages.size(); i++) {
            content.add(pages.get(i).panel, String.valueOf(i));
        }
    }

    private JPanel buildRoot() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(buildSidebar(), BorderLayout.WEST);

        JPanel right = new JPanel(new BorderLayout());
        right.setOpaque(false);
        right.add(buildTopBar(), BorderLayout.NORTH);
        right.add(content, BorderLayout.CENTER);
        right.add(statusBar, BorderLayout.SOUTH);
        root.add(right, BorderLayout.CENTER);
        return root;
    }

    private JPanel buildSidebar() {
        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(Theme.SIDEBAR);
        side.setPreferredSize(new Dimension(212, 0));

        JPanel brand = new JPanel(new BorderLayout(10, 0));
        brand.setOpaque(false);
        brand.setBorder(new EmptyBorder(20, 20, 20, 20));
        JLabel mark = new JLabel("图", SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.aa(g);
                g.setColor(Theme.PRIMARY);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 9, 9);
                g.dispose();
                super.paintComponent(g0);
            }
        };
        mark.setForeground(Color.WHITE);
        mark.setFont(Theme.font(15, Font.BOLD));
        mark.setPreferredSize(new Dimension(32, 32));
        brand.add(mark, BorderLayout.WEST);

        JPanel brandText = new JPanel();
        brandText.setOpaque(false);
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
        JLabel n1 = new JLabel("图书管理系统");
        n1.setFont(Theme.font(13, Font.BOLD));
        n1.setForeground(Color.WHITE);
        JLabel n2 = new JLabel("LIBRARY MS");
        n2.setFont(Theme.font(9, Font.PLAIN));
        n2.setForeground(new Color(0x7F8CA6));
        brandText.add(n1);
        brandText.add(Box.createVerticalStrut(2));
        brandText.add(n2);
        brand.add(brandText, BorderLayout.CENTER);
        side.add(brand, BorderLayout.NORTH);

        JPanel menu = new JPanel();
        menu.setOpaque(false);
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        JPanel menuWrap = new JPanel(new BorderLayout());
        menuWrap.setOpaque(false);
        menuWrap.setBorder(new EmptyBorder(6, 12, 0, 12));
        for (int i = 0; i < pages.size(); i++) {
            Page p = pages.get(i);
            NavItem item = new NavItem(i, p.icon, p.title);
            navItems.add(item);
            menu.add(item);
            menu.add(Box.createVerticalStrut(2));
        }
        menuWrap.add(menu, BorderLayout.NORTH);
        side.add(menuWrap, BorderLayout.CENTER);

        JPanel foot = new JPanel(new BorderLayout(10, 0));
        foot.setOpaque(false);
        foot.setBorder(new EmptyBorder(12, 18, 18, 18));
        JLabel avatar = new JLabel(session.getRealName() == null || session.getRealName().isBlank()
                ? "?" : session.getRealName().substring(0, 1), SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.aa(g);
                g.setColor(new Color(0x2C3E60));
                g.fillOval(0, 0, getWidth(), getHeight());
                g.dispose();
                super.paintComponent(g0);
            }
        };
        avatar.setForeground(Color.WHITE);
        avatar.setFont(Theme.font(12, Font.BOLD));
        avatar.setPreferredSize(new Dimension(32, 32));
        foot.add(avatar, BorderLayout.WEST);

        JPanel userBox = new JPanel();
        userBox.setOpaque(false);
        userBox.setLayout(new BoxLayout(userBox, BoxLayout.Y_AXIS));
        JLabel name = new JLabel(session.getRealName() == null || session.getRealName().isBlank()
                ? session.getUsername() : session.getRealName());
        name.setFont(Theme.font(12, Font.BOLD));
        name.setForeground(Color.WHITE);
        JLabel role = new JLabel(session.roleLabel());
        role.setFont(Theme.TINY);
        role.setForeground(new Color(0x7F8CA6));
        userBox.add(name);
        userBox.add(role);
        foot.add(userBox, BorderLayout.CENTER);

        JLabel logout = new JLabel("退出");
        logout.setFont(Theme.TINY);
        logout.setForeground(new Color(0x8FA0BD));
        logout.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        logout.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                dispose();
                new LoginFrame().setVisible(true);
            }
        });
        foot.add(logout, BorderLayout.EAST);
        side.add(foot, BorderLayout.SOUTH);
        return side;
    }

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Color.WHITE);
        bar.setPreferredSize(new Dimension(0, 74));
        bar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBorder(new EmptyBorder(14, 26, 10, 0));
        pageTitle.setFont(Theme.H1);
        pageTitle.setForeground(Theme.TEXT);
        pageTitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        pageSubtitle.setFont(Theme.SMALL);
        pageSubtitle.setForeground(Theme.MUTED);
        pageSubtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(pageTitle);
        left.add(Box.createVerticalStrut(3));
        left.add(pageSubtitle);
        bar.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setOpaque(false);
        right.setBorder(new EmptyBorder(18, 0, 14, 24));
        userLabel.setText(session.displayName());
        userLabel.setFont(Theme.SMALL);
        userLabel.setForeground(Theme.MUTED);
        right.add(userLabel);
        Widgets.Btn pwdBtn = new Widgets.Btn("修改密码", false, null);
        pwdBtn.setPreferredSize(new Dimension(88, 32));
        pwdBtn.addActionListener(e -> new PasswordDialog(this, session).setVisible(true));
        right.add(pwdBtn);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    public void select(int index) {
        if (index < 0 || index >= pages.size()) {
            return;
        }
        current = index;
        cards.show(content, String.valueOf(index));
        Page page = pages.get(index);
        pageTitle.setText(page.title);
        pageSubtitle.setText(page.subtitle);
        for (int i = 0; i < navItems.size(); i++) {
            navItems.get(i).setActive(i == index);
        }
        if (page.panel instanceof Refreshable r) {
            r.refresh();
        }
    }

    public void refreshCurrent() {
        select(current);
    }

    /** 左侧导航项 */
    private final class NavItem extends JPanel {
        private final int index;
        private final JLabel iconLabel;
        private final Widgets.NavIcon icon;
        private boolean active;

        NavItem(int index, int iconKind, String text) {
            this.index = index;
            setOpaque(false);
            setLayout(new BorderLayout(11, 0));
            setBorder(new EmptyBorder(0, 14, 0, 10));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            setPreferredSize(new Dimension(188, 40));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            icon = new Widgets.NavIcon(iconKind, Theme.SIDEBAR_TXT);
            iconLabel = new JLabel(icon);
            iconLabel.setPreferredSize(new Dimension(18, 40));
            JLabel textLabel = new JLabel(text);
            textLabel.setFont(Theme.font(12.5f, Font.PLAIN));
            textLabel.setForeground(Theme.SIDEBAR_TXT);
            add(iconLabel, BorderLayout.WEST);
            add(textLabel, BorderLayout.CENTER);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseClicked(MouseEvent e) {
                    select(NavItem.this.index);
                }

                @Override
                public void mouseEntered(MouseEvent e) {
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    repaint();
                }
            });
        }

        void setActive(boolean a) {
            active = a;
            Color fg = a ? Color.WHITE : Theme.SIDEBAR_TXT;
            for (Component c : getComponents()) {
                c.setForeground(fg);
                c.setFont(a ? Theme.font(12.5f, Font.BOLD) : Theme.font(12.5f, Font.PLAIN));
            }
            icon.setColor(fg);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.aa(g);
            if (active) {
                g.setColor(Theme.SIDEBAR_ACTIVE);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
                g.setColor(Theme.PRIMARY);
                g.fillRoundRect(0, 8, 3, getHeight() - 16, 3, 3);
            } else if (getMousePosition() != null) {
                g.setColor(new Color(0x1E2C48));
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 8, 8);
            }
            g.dispose();
            super.paintComponent(g0);
        }
    }
}
