package com.hznu.library.entity;

/**
 * 读者：拥有可借天数与借阅上限，只能办理本人借阅。
 */
public class Reader extends User {

    private String readerNo;
    private int borrowDays = 30;

    public Reader() {
        setRole("READER");
    }

    @Override
    public String getRole() {
        return "READER";
    }

    @Override
    public int getBorrowDays() {
        return borrowDays <= 0 ? 30 : borrowDays;
    }

    public String getReaderNo() {
        return readerNo;
    }

    public void setReaderNo(String readerNo) {
        this.readerNo = readerNo;
    }

    public void setBorrowDays(int borrowDays) {
        this.borrowDays = borrowDays;
    }
}
