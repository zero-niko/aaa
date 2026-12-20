package com.hznu.library.ui.swing;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;

/**
 * 统一的确认弹窗。借阅、归还、续借、删除和启停用都使用同一套居中样式，
 * 避免操作系统默认确认框外观不一致；点击取消、关闭按钮或按 Esc 都返回 false。
 */
public final class ConfirmDialog extends JDialog {

    private boolean confirmed;

    public ConfirmDialog(Window owner, String title, String message, String confirmText) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Color.WHITE);
        root.setBorder(new EmptyBorder(22, 24, 18, 24));

        JPanel head = new JPanel(new BorderLayout(12, 0));
        head.setOpaque(false);
        JLabel icon = new JLabel("?", SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.aa(g);
                g.setColor(Theme.PRIMARY_BG);
                g.fillOval(0, 0, getWidth(), getHeight());
                g.dispose();
                super.paintComponent(g0);
            }
        };
        icon.setOpaque(false);
        icon.setFont(Theme.font(17, Font.BOLD));
        icon.setForeground(Theme.PRIMARY);
        icon.setPreferredSize(new Dimension(34, 34));
        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(Theme.font(16, Font.BOLD));
        titleLabel.setForeground(Theme.TEXT);
        head.add(icon, BorderLayout.WEST);
        head.add(titleLabel, BorderLayout.CENTER);
        root.add(head, BorderLayout.NORTH);

        JTextArea text = new JTextArea(message == null ? "" : message);
        text.setEditable(false);
        text.setFocusable(false);
        text.setOpaque(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setFont(Theme.font(13f, Font.PLAIN));
        text.setForeground(Theme.TEXT);
        text.setBorder(new EmptyBorder(0, 46, 0, 0));
        JPanel body = new JPanel(new BorderLayout());
        body.setOpaque(false);
        body.add(text, BorderLayout.CENTER);
        root.add(body, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        actions.setOpaque(false);
        Widgets.Btn cancel = new Widgets.Btn("取消", false, null);
        cancel.addActionListener(e -> dispose());
        Widgets.Btn ok = new Widgets.Btn(confirmText == null ? "确定" : confirmText,
                true, Theme.PRIMARY);
        ok.addActionListener(e -> {
            confirmed = true;
            dispose();
        });
        actions.add(cancel);
        actions.add(ok);
        root.add(actions, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(ok);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setContentPane(root);
        setSize(480, 290);
        setLocationRelativeTo(owner);
        SwingUtilities.invokeLater(ok::requestFocusInWindow);
    }

    /** 弹出确认框并等待用户选择；返回 true 表示用户点击了确认按钮。 */
    public static boolean confirm(Component parent, String title, String message, String confirmText) {
        Window owner = parent instanceof Window w ? w : SwingUtilities.getWindowAncestor(parent);
        ConfirmDialog dialog = new ConfirmDialog(owner, title, message, confirmText);
        dialog.setVisible(true);
        return dialog.confirmed;
    }
}
