package com.hznu.library.entity;

/**
 * 消息类型。数据库存字符串编码，界面和 JSON 展示中文标签。
 */
public enum MessageType {

    BORROW("BORROW", "借阅成功"),
    RETURN("RETURN", "归还成功"),
    OVERDUE("OVERDUE", "逾期提醒"),
    SYSTEM("SYSTEM", "系统消息");

    private final String code;
    private final String label;

    MessageType(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public static MessageType of(String code) {
        if (code != null) {
            for (MessageType type : values()) {
                if (type.code.equalsIgnoreCase(code)) {
                    return type;
                }
            }
        }
        return SYSTEM;
    }
}
