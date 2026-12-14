package com.hznu.library.web;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 极简 JSON 工具。
 *
 * 只处理本项目需要的场景：构造字符串、序列化实体、解析扁平对象，
 * 不引入 Jackson/Gson，避免为一个课程项目增加依赖。
 */
final class Json {

    private Json() {
    }

    /** 字符串转义（含控制字符），null 输出 null */
    static String str(String s) {
        if (s == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(s.length() + 8);
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    /** 数字：null 输出 null，BigDecimal 去掉多余的零 */
    static String num(Object v) {
        if (v == null) {
            return "null";
        }
        if (v instanceof BigDecimal bd) {
            return bd.stripTrailingZeros().toPlainString();
        }
        return v.toString();
    }

    static String date(LocalDate d) {
        return d == null ? "null" : str(d.toString());
    }

    /** 按 key,value 交替传入构造对象 */
    static String obj(Object... kv) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i + 1 < kv.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(str(String.valueOf(kv[i]))).append(':').append(kv[i + 1]);
        }
        return sb.append('}').toString();
    }

    static String arr(List<String> items) {
        return "[" + String.join(",", items) + "]";
    }

    /**
     * 解析扁平 JSON 对象为 Map<String,Object>。
     * 只支持一层结构——接口约定的请求体都是扁平对象，够用且实现短。
     */
    static Map<String, Object> parse(String text) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (text == null) {
            return map;
        }
        int i = skipWs(text, 0);
        if (i >= text.length() || text.charAt(i) != '{') {
            return map;
        }
        i++;
        while (i < text.length()) {
            i = skipWs(text, i);
            if (i < text.length() && text.charAt(i) == '}') {
                break;
            }
            if (i >= text.length() || text.charAt(i) != '"') {
                break;
            }
            int[] pos = new int[1];
            String key = readString(text, i, pos);
            i = skipWs(text, pos[0]);
            if (i >= text.length() || text.charAt(i) != ':') {
                break;
            }
            i = skipWs(text, i + 1);
            Object value;
            char c = i < text.length() ? text.charAt(i) : '}';
            if (c == '"') {
                pos = new int[1];
                value = readString(text, i, pos);
                i = pos[0];
            } else if (c == 't' || c == 'f' || c == 'n') {
                int end = i;
                while (end < text.length() && Character.isLetter(text.charAt(end))) {
                    end++;
                }
                String lit = text.substring(i, end);
                value = "true".equals(lit) ? Boolean.TRUE : "false".equals(lit) ? Boolean.FALSE : null;
                i = end;
            } else {
                int end = i;
                while (end < text.length() && "-+.0123456789eE".indexOf(text.charAt(end)) >= 0) {
                    end++;
                }
                String n = text.substring(i, end);
                value = n.isEmpty() ? "" : new BigDecimal(n);
                i = end;
            }
            map.put(key, value);
            i = skipWs(text, i);
            if (i < text.length() && text.charAt(i) == ',') {
                i++;
            }
        }
        return map;
    }

    private static int skipWs(String s, int i) {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        return i;
    }

    /** 读取带转义的字符串，pos[0] 回传结束位置 */
    private static String readString(String s, int start, int[] pos) {
        StringBuilder sb = new StringBuilder();
        int i = start + 1;
        while (i < s.length()) {
            char c = s.charAt(i);
            if (c == '"') {
                i++;
                break;
            }
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(i + 1);
                switch (n) {
                    case 'n' -> sb.append('\n');
                    case 'r' -> sb.append('\r');
                    case 't' -> sb.append('\t');
                    case '"' -> sb.append('"');
                    case '\\' -> sb.append('\\');
                    case '/' -> sb.append('/');
                    case 'u' -> {
                        if (i + 5 < s.length()) {
                            sb.append((char) Integer.parseInt(s.substring(i + 2, i + 6), 16));
                            i += 4;
                        }
                    }
                    default -> sb.append(n);
                }
                i += 2;
                continue;
            }
            sb.append(c);
            i++;
        }
        pos[0] = i;
        return sb.toString();
    }

    /** 取值辅助：字符串 */
    static String getStr(Map<String, Object> m, String k, String def) {
        Object v = m.get(k);
        return v == null ? def : String.valueOf(v);
    }

    /** 取值辅助：整数 */
    static int getInt(Map<String, Object> m, String k, int def) {
        Object v = m.get(k);
        if (v instanceof BigDecimal bd) {
            return bd.intValue();
        }
        try {
            return v == null ? def : Integer.parseInt(String.valueOf(v));
        } catch (NumberFormatException e) {
            return def;
        }
    }

    /** 取值辅助：布尔 */
    static boolean getBool(Map<String, Object> m, String k) {
        Object v = m.get(k);
        return Boolean.TRUE.equals(v) || "true".equalsIgnoreCase(String.valueOf(v));
    }

    /** 列表参数（保留备用） */
    static List<String> emptyList() {
        return new ArrayList<>();
    }
}
