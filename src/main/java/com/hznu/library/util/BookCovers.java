package com.hznu.library.util;

import com.hznu.library.entity.Book;
import com.hznu.library.exception.BizException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Base64;

/** 桌面与 Web 共用的封面。原图只在导入时读取，数据库保存等比缩放后的 JPEG。 */
public final class BookCovers {
    public static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final int WIDTH = 360, HEIGHT = 504;
    private static final int[] COLORS = {0x174F57, 0x97462E, 0x304677, 0x7E3650,
            0x405E3C, 0x474069, 0x175C75, 0x805525};

    private BookCovers() {}

    public static byte[] normalize(byte[] bytes) {
        if (bytes == null || bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw new BizException("请选择不超过 5 MB 的 JPG 或 PNG 图片");
        }
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new BizException("无法识别封面，请选择 JPG 或 PNG");
            ImageReader reader = readers.next();
            try {
                String format = reader.getFormatName();
                if (!format.equalsIgnoreCase("JPEG") && !format.equalsIgnoreCase("PNG")) {
                    throw new BizException("封面仅支持 JPG 和 PNG 格式");
                }
                reader.setInput(input, true, true);
                int w = reader.getWidth(0), h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || (long) w * h > 24000000 || Math.max(w, h) > 12000) {
                    throw new BizException("图片尺寸过大，请缩小后再上传");
                }
                var param = reader.getDefaultReadParam();
                int step = Math.max(1, Math.max(w / WIDTH, h / HEIGHT) / 2);
                param.setSourceSubsampling(step, step, 0, 0);
                return jpeg(fit(reader.read(0, param), WIDTH, HEIGHT));
            } finally {
                reader.dispose();
            }
        } catch (IOException | IllegalArgumentException ex) {
            throw new BizException("封面读取失败，请重新选择完整的图片", ex);
        }
    }

    public static BufferedImage preview(Book book, int width, int height) {
        if (book.getCover() != null) {
            try {
                BufferedImage image = ImageIO.read(new ByteArrayInputStream(book.getCover()));
                if (image != null) return fit(image, width, height);
            } catch (IOException ignored) {
                // 损坏的封面不影响阅读书目。
            }
        }
        return fit(design(book), width, height);
    }

    public static String dataUrl(Book b) {
        byte[] data = b.getCover() == null ? jpeg(design(b)) : b.getCover();
        return "data:image/jpeg;base64," + Base64.getEncoder().encodeToString(data);
    }

    private static byte[] jpeg(BufferedImage image) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            if (!ImageIO.write(image, "jpeg", out)) throw new IOException("JPEG");
            return out.toByteArray();
        } catch (IOException e) {
            throw new BizException("无法生成封面", e);
        }
    }

    private static BufferedImage fit(BufferedImage source, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = result.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        double factor = Math.min((double) width / source.getWidth(), (double) height / source.getHeight());
        int w = Math.max(1, (int) Math.round(source.getWidth() * factor));
        int h = Math.max(1, (int) Math.round(source.getHeight() * factor));
        g.drawImage(source, (width - w) / 2, (height - h) / 2, w, h, null);
        g.dispose();
        return result;
    }

    // 无原图时使用书名、作者和馆藏编号排版，不仿制出版物原封面。
    private static BufferedImage design(Book b) {
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int index = Math.floorMod(b.getBookId() - 1, COLORS.length);
        Color base = new Color(COLORS[index]);
        g.setColor(base);
        g.fillRect(0, 0, WIDTH, HEIGHT);
        g.setColor(new Color(255, 255, 255, 40));
        g.fillRect(10, 0, 3, HEIGHT);
        g.setColor(new Color(0xF5D49B));
        g.setFont(new Font("SansSerif", Font.BOLD, 15));
        g.drawString("L I B R A R Y    /    " + String.format("%04d", b.getBookId()), 32, 46);
        g.drawLine(32, 64, 326, 64);
        g.setColor(Color.WHITE);
        g.setFont(new Font("Microsoft YaHei", Font.BOLD, 42));
        String rest = b.getTitle() == null || b.getTitle().isBlank() ? "图书封面" : b.getTitle();
        int y = 128;
        for (int row = 0; row < 3 && !rest.isEmpty(); row++) {
            String line = line(g, rest, row == 2);
            g.drawString(line, 30, y);
            if (row < 2) rest = rest.substring(line.length()).stripLeading();
            y += 54;
        }
        g.setFont(new Font("Microsoft YaHei", Font.PLAIN, 21));
        if (b.getAuthor() != null) g.drawString(line(g, b.getAuthor(), true), 32, y - 6);
        g.setStroke(new BasicStroke(3f));
        g.setColor(new Color(255, 225, 175, 175));
        for (int i = 0; i < 11; i++) {
            int r = 46 + i * 13;
            switch (index % 3) {
                case 0 -> g.drawOval(238 - r, 500 - r, 2 * r, 2 * r);
                case 1 -> g.drawRoundRect(44 + i * 19, 325 + i * 10, 108, 188, 108, 108);
                default -> g.drawPolyline(new int[]{10, 160, 360},
                        new int[]{485 + i * 13, 328 + i * 13, 474 + i * 13}, 3);
            }
        }
        g.dispose();
        return image;
    }

    private static String line(Graphics2D g, String text, boolean last) {
        FontMetrics fm = g.getFontMetrics();
        if (fm.stringWidth(text) <= 296) return text;
        String suffix = last ? "…" : "";
        int end = 0;
        while (end < text.length()) {
            int next = text.offsetByCodePoints(end, 1);
            if (fm.stringWidth(text.substring(0, next) + suffix) > 296) break;
            end = next;
        }
        return text.substring(0, end) + suffix;
    }
}
