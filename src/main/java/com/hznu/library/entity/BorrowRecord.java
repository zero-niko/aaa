package com.hznu.library.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * 借阅记录。逾期判定与罚金计算作为对象行为实现，
 * 保证界面、报表、测试三处调用得到同一结果。
 */
public class BorrowRecord {

    /** 每日罚金 */
    private static final BigDecimal FINE_PER_DAY = new BigDecimal("0.20");
    /** 单笔封顶 */
    private static final BigDecimal FINE_CAP = new BigDecimal("20.00");

    private long recordId;
    private int userId;
    private int bookId;
    private String readerName;     // 联表带出
    private String readerNo;
    private String bookTitle;
    private LocalDate borrowDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    private int status = BorrowStatus.BORROWED.getCode();
    private int renewCount;
    private BigDecimal fine = BigDecimal.ZERO;

    public BorrowRecord() {
    }

    public BorrowRecord(int userId, int bookId, LocalDate borrowDate, LocalDate dueDate) {
        this.userId = userId;
        this.bookId = bookId;
        this.borrowDate = borrowDate;
        this.dueDate = dueDate;
    }

    public BorrowStatus getBorrowStatus() {
        return BorrowStatus.of(status);
    }

    public boolean isActive() {
        return BorrowStatus.of(status).isActive();
    }

    /**
     * 是否逾期。已归还的记录用归还日算，未归还的才用"今天"，
     * 否则三个月前按时归还的书会被算成逾期九十天。
     */
    public boolean isOverdue() {
        if (dueDate == null) {
            return false;
        }
        LocalDate end = (returnDate != null) ? returnDate : LocalDate.now();
        return end.isAfter(dueDate);
    }

    public long overdueDays() {
        if (dueDate == null || !isOverdue()) {
            return 0;
        }
        LocalDate end = (returnDate != null) ? returnDate : LocalDate.now();
        return ChronoUnit.DAYS.between(dueDate, end);
    }

    /** 罚金 = 逾期天数 × 0.20，封顶 20 元 */
    public BigDecimal calcFine() {
        BigDecimal fine = FINE_PER_DAY.multiply(BigDecimal.valueOf(overdueDays()));
        return fine.compareTo(FINE_CAP) > 0 ? FINE_CAP : fine;
    }

    /** 在借时展示截至今天的金额，归还后展示结算时保存的金额。 */
    public BigDecimal displayFine() {
        return isActive() ? calcFine() : getFine();
    }

    public long getRecordId() {
        return recordId;
    }

    public void setRecordId(long recordId) {
        this.recordId = recordId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public int getBookId() {
        return bookId;
    }

    public void setBookId(int bookId) {
        this.bookId = bookId;
    }

    public String getReaderName() {
        return readerName;
    }

    public void setReaderName(String readerName) {
        this.readerName = readerName;
    }

    public String getReaderNo() {
        return readerNo;
    }

    public void setReaderNo(String readerNo) {
        this.readerNo = readerNo;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public void setBookTitle(String bookTitle) {
        this.bookTitle = bookTitle;
    }

    public LocalDate getBorrowDate() {
        return borrowDate;
    }

    public void setBorrowDate(LocalDate borrowDate) {
        this.borrowDate = borrowDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public LocalDate getReturnDate() {
        return returnDate;
    }

    public void setReturnDate(LocalDate returnDate) {
        this.returnDate = returnDate;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public int getRenewCount() {
        return renewCount;
    }

    public void setRenewCount(int renewCount) {
        this.renewCount = renewCount;
    }

    public BigDecimal getFine() {
        return fine;
    }

    public void setFine(BigDecimal fine) {
        this.fine = fine == null ? BigDecimal.ZERO : fine;
    }
}
