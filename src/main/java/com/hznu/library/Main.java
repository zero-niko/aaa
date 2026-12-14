package com.hznu.library;

import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.BorrowService;
import com.hznu.library.ui.console.ConsoleApp;
import com.hznu.library.ui.swing.LoginFrame;
import com.hznu.library.util.DBUtil;

import javax.swing.*;

/**
 * 程序入口。
 *
 * 启动顺序：初始化数据库连接 → 扫描逾期 → 打开界面。
 * 逾期扫描放在登录之前，管理员一进来就能看到"当前有 N 条逾期"。
 *
 * 参数：
 *   --console   用控制台界面启动（无图形环境或只想验证业务逻辑时用）
 */
public class Main {

    public static void main(String[] args) {
        boolean consoleMode = args.length > 0 && "--console".equals(args[0]);

        try {
            DBUtil.init();
        } catch (DataAccessException e) {
            System.err.println("数据库初始化失败：" + e.getMessage());
            if (!consoleMode) {
                JOptionPane.showMessageDialog(null,
                        "数据库初始化失败：\n" + e.getMessage()
                                + "\n\n请确认 lib/ 下有数据库驱动，且 db.properties 配置正确。",
                        "启动失败", JOptionPane.ERROR_MESSAGE);
            }
            System.exit(1);
        }

        try {
            int marked = new BorrowService().markOverdue();
            if (marked > 0) {
                System.out.println("启动扫描：已将 " + marked + " 条记录置为逾期");
            }
        } catch (RuntimeException e) {
            // 扫描失败不阻塞启动
            System.err.println("逾期扫描失败：" + e.getMessage());
        }

        if (consoleMode) {
            new ConsoleApp().run();
            return;
        }

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // 用默认外观也能跑
            }
            new LoginFrame().setVisible(true);
        });
    }
}
