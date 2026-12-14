package com.hznu.library.service;

/**
 * 图书查询参数对象。把六七个条件打包传递，避免 Service 方法参数爆炸。
 */
public class BookQuery {

    /** 关键词：书名 / 作者 / 出版社 / ISBN 任一命中即可，支持 * 与 ? 通配符 */
    private String keyword;
    private Integer categoryId;
    private boolean onlyAvailable;
    private String sortField = "book_id";
    private boolean ascending = true;
    private int page = 1;
    private int pageSize = 10;

    public BookQuery() {
    }

    public BookQuery(String keyword) {
        this.keyword = keyword;
    }

    public String getKeyword() {
        return keyword;
    }

    public BookQuery setKeyword(String keyword) {
        this.keyword = keyword;
        return this;
    }

    public Integer getCategoryId() {
        return categoryId;
    }

    public BookQuery setCategoryId(Integer categoryId) {
        this.categoryId = categoryId;
        return this;
    }

    public boolean isOnlyAvailable() {
        return onlyAvailable;
    }

    public BookQuery setOnlyAvailable(boolean onlyAvailable) {
        this.onlyAvailable = onlyAvailable;
        return this;
    }

    public String getSortField() {
        return sortField;
    }

    public BookQuery setSortField(String sortField) {
        this.sortField = sortField;
        return this;
    }

    public boolean isAscending() {
        return ascending;
    }

    public BookQuery setAscending(boolean ascending) {
        this.ascending = ascending;
        return this;
    }

    public int getPage() {
        return page;
    }

    public BookQuery setPage(int page) {
        this.page = page <= 0 ? 1 : page;
        return this;
    }

    public int getPageSize() {
        return pageSize;
    }

    public BookQuery setPageSize(int pageSize) {
        this.pageSize = pageSize <= 0 ? 10 : pageSize;
        return this;
    }

    public int offset() {
        return (page - 1) * pageSize;
    }
}
