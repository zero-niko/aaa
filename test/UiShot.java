package com.hznu.library;

import com.hznu.library.entity.User;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.service.UserService;
import com.hznu.library.ui.swing.LoginFrame;
import com.hznu.library.ui.swing.PasswordDialog;
import com.hznu.library.ui.swing.ReaderEditDialog;
import com.hznu.library.ui.swing.BookDetailDialog;
import com.hznu.library.ui.swing.BookEditDialog;
import com.hznu.library.ui.swing.MainFrame;
import com.hznu.library.util.DBUtil;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * 界面截图工具（开发期自检用）：把登录页与主界面各页面离屏渲染成 PNG。
 * 运行：java -cp "build;src/main/resources;lib/h2.jar" com.hznu.library.UiShot <输出目录>
 *
 * 注意：整段创建 → validate → paint → dispose 必须在 EDT 上完成，
 * 跨线程操作 JFrame 会导致组件布局错位。
 */
public class UiShot {

    public static void main(String[] args) throws Exception {
        String outDir = args.length > 0 ? args[0] : "shots";
        new File(outDir).mkdirs();
        DBUtil.initTestDatabase();
        User admin;
        try {
            admin = new UserService().login("admin", "123456");
        } catch (DataAccessException e) {
            System.out.println("数据库不可用：" + e.getMessage());
            return;
        }

        // 仅为内存库准备展示数据，覆盖非空排行和长书名布局。
        UserService users = new UserService();
        var books = new com.hznu.library.service.BookService()
                .search(new com.hznu.library.service.BookQuery("*"));
        var loans = new com.hznu.library.service.BorrowService();
        String[] readers = {"R001", "R007", "R014"};
        int count = 0;
        for (var book : books) {
            if (book.getAvailableCount() < 1) continue;
            User reader = users.login(readers[count % readers.length], "123456");
            loans.borrow(reader.getUserId(), book.getBookId());
            if (++count == 6) break;
        }
        shootLogin(new File(outDir, "0-login.png"));
        for (int i = 0; i < 5; i++) {
            final int page = i;
            String[] names = {"1-dashboard", "2-books", "3-borrow", "4-readers", "5-stats"};
            shootMain(admin, page, new File(outDir, names[i] + ".png"));
        }
        SwingUtilities.invokeAndWait(() -> {
            var service = new com.hznu.library.service.BookService();
            var book = service.findById(books.get(0).getBookId());
            captureDialog(new PasswordDialog(null, admin), new File(outDir, "8-password.png"));
            captureDialog(new ReaderEditDialog(null, null, users), new File(outDir, "9-reader.png"));
            captureDialog(new BookDetailDialog(null, book, () -> {}), new File(outDir, "6-detail.png"));
            captureDialog(new BookEditDialog(null, book, service.categories()), new File(outDir, "7-edit.png"));
        });
        System.out.println("done");
    }

    private static void captureDialog(JDialog dialog, File file) {
        try {
            dialog.validate();
            if (!dialog.isDisplayable()) dialog.addNotify();
            dialog.validate();
            Container pane = dialog.getContentPane();
            ImageIO.write(render(pane, pane.getWidth(), pane.getHeight()), "png", file);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        } finally {
            dialog.dispose();
        }
    }

    private static void shootLogin(File out) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LoginFrame frame = new LoginFrame();
            frame.setUndecorated(true);
            frame.setSize(1000, 640);
            frame.setLocation(-6000, -6000);
            frame.setVisible(true);
            frame.validate();
            BufferedImage img = render(frame.getContentPane(), 1000, 640);
            try {
                ImageIO.write(img, "png", out);
                System.out.println("shot " + out.getName());
            } catch (Exception e) {
                e.printStackTrace();
            }
            frame.dispose();
        });
    }

    private static void shootMain(User admin, int page, File out) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame(admin);
            frame.setUndecorated(true);
            frame.setSize(Integer.getInteger("shot.width", 1240), Integer.getInteger("shot.height", 800));
            frame.setLocation(-6000, -6000);
            frame.setVisible(true);
            frame.validate();
            frame.select(page);
            frame.validate();
            BufferedImage img = render(frame.getContentPane(), frame.getWidth(), frame.getHeight());
            try {
                ImageIO.write(img, "png", out);
                System.out.println("shot " + out.getName());
            } catch (Exception e) {
                e.printStackTrace();
            }
            frame.dispose();
        });
    }

    private static BufferedImage render(Container content, int w, int h) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(0xF3F5F9));
        g.fillRect(0, 0, w, h);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        content.paint(g);
        g.setColor(new Color(0xD6DCE4));
        g.setStroke(new BasicStroke(2f));
        g.drawRect(1, 1, w - 3, h - 3);
        g.dispose();
        return img;
    }
}
