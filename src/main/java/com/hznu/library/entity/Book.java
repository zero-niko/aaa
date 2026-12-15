package com.hznu.library.entity;

import com.hznu.library.exception.BizException;

import java.math.BigDecimal;

/**
 * 图书。除承载数据外，把"库存不能为负、不能超过总数"的规则收进对象内部。
 */
public class Book {

    private int bookId;
    private String isbn;
    private String title;
    private String author;
    private String publisher;
    private Integer categoryId;
    private String categoryName;      // 联表查询带出的分类名，非表字段
    private BigDecimal price = BigDecimal.ZERO;
    private int totalCount = 1;
    private int availableCount = 1;
    private String publishDate;

    private String synopsis;
    private String callNumber;
    private String shelf;
    private String language;
    private Integer pages;
    private byte[] cover;

    public String getSynopsis() { return synopsis; }
    public void setSynopsis(String value) { synopsis = value; }

    public String getCallNumber() { return callNumber; }
    public void setCallNumber(String value) { callNumber = value; }

    public String getShelf() { return shelf; }
    public void setShelf(String value) { shelf = value; }

    public String getLanguage() { return language; }
    public void setLanguage(String value) { language = value; }

    public Integer getPages() { return pages; }
    public void setPages(Integer value) { pages = value; }

    public byte[] getCover() { return cover; }
    public void setCover(byte[] value) { cover = value; }

    public Book() {
    }

    public Book(String isbn, String title, String author, String publisher,
                Integer categoryId, BigDecimal price, int totalCount) {
        this.isbn = isbn;
        this.title = title;
        this.author = author;
        this.publisher = publisher;
        this.categoryId = categoryId;
        this.price = price == null ? BigDecimal.ZERO : price;
        this.totalCount = totalCount;
        this.availableCount = totalCount;
    }

    /** 借出一册：可借数减 1，若已无库存则拒绝 */
    public void borrowOne() {
        if (availableCount <= 0) {
            throw new BizException("《" + title + "》已全部借出");
        }
        availableCount--;
    }

    /** 归还一册：可借数加 1，且不能超过总册数 */
    public void returnOne() {
        if (availableCount >= totalCount) {
            throw new BizException("库存异常：《" + title + "》可借数不能超过总册数");
        }
        availableCount++;
    }

    public boolean isAvailable() {
        return availableCount > 0;
    }

    public int getBookId() {
        return bookId;
    }

    public void setBookId(int bookId) {
        this.bookId = bookId;
    }

    public String getIsbn() {
        return isbn;
    }

    public void setIsbn(String isbn) {
        this.isbn = isbn;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getPublisher() {
        return publisher;
    }

    public void setPublisher(String publisher) {
        this.publisher = publisher;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price == null ? BigDecimal.ZERO : price;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(int totalCount) {
        this.totalCount = totalCount;
    }

    public int getAvailableCount() {
        return availableCount;
    }

    /** 仅 DAO 从数据库装载时使用，业务代码请走 borrowOne / returnOne */
    public void setAvailableCount(int availableCount) {
        this.availableCount = availableCount;
    }

    public String getPublishDate() {
        return publishDate;
    }

    public void setPublishDate(String publishDate) {
        this.publishDate = publishDate;
    }

    @Override
    public String toString() {
        return "Book{" + isbn + ", " + title + ", 可借 " + availableCount + "/" + totalCount + "}";
    }
}
