package com.hznu.library.util;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 通配符转换：把用户输入的 * 与 ? 转成 SQL LIKE 的 % 与 _。
 *
 * 顺序不能反：先转义 SQL 元字符（\ % _），再替换用户通配符。
 * 若先替换，用户输入一个 % 就等于 LIKE '%%'，一次把全库捞出来。
 */
public final class LikePattern {

    private LikePattern() {
    }

    /**
     * 转换。空输入返回 null，表示该字段不作为查询条件。
     * 无通配符时自动补前后 %，按"包含"匹配。
     */
    public static String toLike(String input) {
        if (input == null || input.isBlank()) {
            return null;
        }
        String pattern = escape(input.strip())
                .replace("*", "%")
                .replace("?", "_");
        return hasWildcard(input) ? pattern : "%" + pattern + "%";
    }

    private static String escape(String text) {
        return text
                .replace("\\", "\\\\")   // 1. 先转义转义符本身
                .replace("%", "\\%")     // 2. 再转义 SQL 元字符
                .replace("_", "\\_");
    }

    /** 普通查询按空白分词；手写通配符的表达式保留空格和原始锚点。 */
    public static List<String> terms(String input) {
        if (input == null || input.isBlank()) return List.of();
        String text = input.strip();
        if (hasWildcard(text)) return List.of(text);
        if (text.matches("(?U)[0-9][0-9\\s-]*[0-9Xx]")) {
            return List.of(text.replaceAll("(?U)[\\s-]", ""));
        }
        return java.util.Arrays.stream(text.split("(?U)\\s+"))
                .filter(t -> !t.isBlank()).distinct().toList();
    }

    /** 书名允许汉字间跳字，连续的西文和数字作为整体，避免短缩写误命中。 */
    public static String titlePattern(String term) {
        if (hasWildcard(term)) return toLike(term);
        String[] parts = term.split("(?<=\\p{IsHan})|(?=\\p{IsHan})");
        if (parts.length == 1) return toLike(term);
        return java.util.Arrays.stream(parts).map(LikePattern::escape)
                .collect(Collectors.joining("%", "%", "%"));
    }

    /** 是否包含用户通配符，界面可据此提示"按通配符匹配" */
    public static boolean hasWildcard(String input) {
        return input != null && (input.indexOf('*') >= 0 || input.indexOf('?') >= 0);
    }
}
