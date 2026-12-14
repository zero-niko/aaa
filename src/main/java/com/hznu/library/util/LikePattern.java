package com.hznu.library.util;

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
        String escaped = input.trim()
                .replace("\\", "\\\\")   // 1. 先转义转义符本身
                .replace("%", "\\%")     // 2. 再转义 SQL 元字符
                .replace("_", "\\_");
        boolean hasWildcard = escaped.indexOf('*') >= 0 || escaped.indexOf('?') >= 0;
        String pattern = escaped
                .replace("*", "%")       // 3. 最后替换用户通配符
                .replace("?", "_");
        return hasWildcard ? pattern : "%" + pattern + "%";
    }

    /** 是否包含用户通配符，界面可据此提示"按通配符匹配" */
    public static boolean hasWildcard(String input) {
        return input != null && (input.indexOf('*') >= 0 || input.indexOf('?') >= 0);
    }
}
