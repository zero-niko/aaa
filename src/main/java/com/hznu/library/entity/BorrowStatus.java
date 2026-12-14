package com.hznu.library.entity;

/**
 * 借阅状态。数据库存 TINYINT，代码中用枚举，避免魔法数字。
 */
public enum BorrowStatus {

    BORROWED(0, "借阅中"),
    RETURNED(1, "已归还"),
    OVERDUE(2, "逾期未还");

    private final int code;
    private final String label;

    BorrowStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    /** 是否仍占用读者的借阅名额（借阅中与逾期都算） */
    public boolean isActive() {
        return this == BORROWED || this == OVERDUE;
    }

    /** 数据库整数 → 枚举，未知值一律按借阅中处理，避免脏数据导致空指针 */
    public static BorrowStatus of(int code) {
        for (BorrowStatus s : values()) {
            if (s.code == code) {
                return s;
            }
        }
        return BORROWED;
    }
}
