package com.hznu.library.util;

import java.util.Scanner;

/**
 * 控制台输入工具：把"输入不合法就重来"的逻辑收在一处，
 * 让控制台的每个菜单都不用写 try-catch。
 */
public final class InputUtil {

    private static final Scanner SCANNER = new Scanner(System.in);

    private InputUtil() {
    }

    public static String readLine(String prompt) {
        System.out.print(prompt);
        return SCANNER.nextLine().trim();
    }

    public static String readPassword(String prompt) {
        var terminal = System.console();
        if (terminal == null) {
            System.out.print(prompt);
            return SCANNER.nextLine();
        }
        char[] chars = terminal.readPassword("%s", prompt);
        if (chars == null) return "";
        try {
            return new String(chars);
        } finally {
            java.util.Arrays.fill(chars, (char) 0);
        }
    }

    /** 读整数，非数字时提示重新输入而不是抛出异常 */
    public static int readInt(String prompt) {
        while (true) {
            String s = readLine(prompt);
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                System.out.println("  请输入数字");
            }
        }
    }

    public static long readLong(String prompt) {
        while (true) {
            String s = readLine(prompt);
            try {
                return Long.parseLong(s);
            } catch (NumberFormatException e) {
                System.out.println("  请输入数字");
            }
        }
    }

    /** 回车取默认值 */
    public static String readLine(String prompt, String defaultValue) {
        String s = readLine(prompt + "（回车默认 " + defaultValue + "）");
        return s.isEmpty() ? defaultValue : s;
    }
}
