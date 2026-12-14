package com.hznu.library.dao.impl;

import com.hznu.library.dao.BookDao;
import com.hznu.library.entity.Book;
import com.hznu.library.service.BookQuery;
import com.hznu.library.util.LikePattern;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 图书 DAO。动态条件用 AND 追加占位符，排序字段走白名单，
 * 用户输入永远不拼进 SQL 文本。
 */
public class BookDaoImpl extends AbstractDao<Book> implements BookDao {

    /** 排序白名单：界面传来的字段名映射成真实列名，其余一律回退默认 */
    private static final Map<String, String> SORT_COLUMNS = new LinkedHashMap<>();

    static {
        SORT_COLUMNS.put("bookId", "b.book_id");
        SORT_COLUMNS.put("title", "b.title");
        SORT_COLUMNS.put("price", "b.price");
        SORT_COLUMNS.put("availableCount", "b.available_count");
        SORT_COLUMNS.put("createTime", "b.create_time");
    }

    private static final String BASE_SELECT =
            "SELECT b.*, c.name AS category_name FROM t_book b "
                    + "LEFT JOIN t_category c ON c.category_id = b.category_id ";

    @Override
    protected String tableName() {
        return "t_book";
    }

    @Override
    protected String idColumn() {
        return "book_id";
    }

    @Override
    protected Book mapRow(ResultSet rs) throws SQLException {
        Book b = new Book();
        b.setBookId(rs.getInt("book_id"));
        b.setIsbn(rs.getString("isbn"));
        b.setTitle(rs.getString("title"));
        b.setAuthor(rs.getString("author"));
        b.setPublisher(rs.getString("publisher"));
        b.setCategoryId(optInt(rs, "category_id"));
        b.setCategoryName(optString(rs, "category_name"));
        b.setPrice(rs.getBigDecimal("price"));
        b.setTotalCount(rs.getInt("total_count"));
        b.setAvailableCount(rs.getInt("available_count"));
        java.sql.Date pd = rs.getDate("publish_date");
        b.setPublishDate(pd == null ? null : pd.toLocalDate().toString());
        return b;
    }

    /* ---------------- 条件查询 ---------------- */

    /** 拼接 WHERE 子句，参数按出现顺序放进 params */
    private String buildWhere(BookQuery q, List<Object> params) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        String pattern = LikePattern.toLike(q.getKeyword());
        if (pattern != null) {
            // 用 LOWER 统一大小写语义：MySQL 默认排序规则不区分大小写，H2 区分，
            // 若不处理，"java*" 在 H2 上查不到《Java 编程思想》
            where.append(" AND (LOWER(b.title) LIKE LOWER(?) OR LOWER(b.author) LIKE LOWER(?) "
                    + "OR LOWER(b.publisher) LIKE LOWER(?) OR LOWER(b.isbn) LIKE LOWER(?))");
            for (int i = 0; i < 4; i++) {
                params.add(pattern);
            }
        }
        if (q.getCategoryId() != null) {
            where.append(" AND b.category_id = ?");
            params.add(q.getCategoryId());
        }
        if (q.isOnlyAvailable()) {
            where.append(" AND b.available_count > 0");
        }
        return where.toString();
    }

    @Override
    public List<Book> search(BookQuery q) {
        List<Object> params = new ArrayList<>();
        String where = buildWhere(q, params);
        String column = SORT_COLUMNS.getOrDefault(q.getSortField(), "b.book_id");
        String direction = q.isAscending() ? "ASC" : "DESC";
        String sql = BASE_SELECT + where + " ORDER BY " + column + " " + direction + " LIMIT ? OFFSET ?";
        params.add(q.getPageSize());
        params.add(q.offset());
        return query(sql, params.toArray());
    }

    @Override
    public int count(BookQuery q) {
        List<Object> params = new ArrayList<>();
        String where = buildWhere(q, params);
        return scalar("SELECT COUNT(*) FROM t_book b" + where, params.toArray());
    }

    @Override
    public boolean existsIsbn(String isbn, Integer excludeId) {
        String sql = "SELECT COUNT(*) FROM t_book WHERE isbn = ?" + (excludeId == null ? "" : " AND book_id <> ?");
        Object[] params = excludeId == null ? new Object[]{isbn} : new Object[]{isbn, excludeId};
        return scalar(sql, params) > 0;
    }

    private int scalar(String sql, Object... params) {
        var conn = com.hznu.library.util.DBUtil.getConnection();
        try (var ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (var rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new com.hznu.library.exception.DataAccessException("查询失败", e);
        } finally {
            com.hznu.library.util.DBUtil.close(conn);
        }
    }

    /* ---------------- 写操作 ---------------- */

    @Override
    public int insert(Book b) {
        String sql = "INSERT INTO t_book (isbn, title, author, publisher, category_id, price, "
                + "total_count, available_count, publish_date) VALUES (?,?,?,?,?,?,?,?,?)";
        int id = insertReturnKey(sql, b.getIsbn(), b.getTitle(), b.getAuthor(), b.getPublisher(),
                b.getCategoryId(), b.getPrice() == null ? BigDecimal.ZERO : b.getPrice(),
                b.getTotalCount(), b.getAvailableCount(), blankToNull(b.getPublishDate()));
        b.setBookId(id);
        return id;
    }

    @Override
    public int update(Book b) {
        String sql = "UPDATE t_book SET isbn=?, title=?, author=?, publisher=?, category_id=?, "
                + "price=?, total_count=?, available_count=?, publish_date=? WHERE book_id=?";
        return execute(sql, b.getIsbn(), b.getTitle(), b.getAuthor(), b.getPublisher(),
                b.getCategoryId(), b.getPrice() == null ? BigDecimal.ZERO : b.getPrice(),
                b.getTotalCount(), b.getAvailableCount(), blankToNull(b.getPublishDate()), b.getBookId());
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s;
    }

    @Override
    public int decreaseStock(int bookId) {
        // 判断与修改合成一条语句，由数据库行锁保证并发安全
        return execute("UPDATE t_book SET available_count = available_count - 1 "
                + "WHERE book_id = ? AND available_count > 0", bookId);
    }

    @Override
    public int increaseStock(int bookId) {
        return execute("UPDATE t_book SET available_count = available_count + 1 "
                + "WHERE book_id = ? AND available_count < total_count", bookId);
    }

    @Override
    public int totalCopies() {
        // SUM 在空表上返回 NULL，这里用 COALESCE 兜底成 0
        return scalar("SELECT COALESCE(SUM(total_count), 0) FROM t_book");
    }

    @Override
    public List<Book> lowStock() {
        return query(BASE_SELECT + " WHERE b.available_count = 0 ORDER BY b.title");
    }

    @Override
    public List<Map<String, Object>> categoryStatistics() {
        String sql = "SELECT c.name AS name, COUNT(r.record_id) AS cnt "
                + "FROM t_category c LEFT JOIN t_book b ON b.category_id = c.category_id "
                + "LEFT JOIN t_borrow_record r ON r.book_id = b.book_id "
                + "GROUP BY c.name ORDER BY cnt DESC";
        return rows(sql);
    }

    /** 把任意查询结果转成 Map 列表，供统计类只读查询使用 */
    private List<Map<String, Object>> rows(String sql, Object... params) {
        var conn = com.hznu.library.util.DBUtil.getConnection();
        try (var ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (var rs = ps.executeQuery()) {
                List<Map<String, Object>> list = new ArrayList<>();
                int cols = rs.getMetaData().getColumnCount();
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    for (int i = 1; i <= cols; i++) {
                        m.put(rs.getMetaData().getColumnLabel(i), rs.getObject(i));
                    }
                    list.add(m);
                }
                return list;
            }
        } catch (SQLException e) {
            throw new com.hznu.library.exception.DataAccessException("统计查询失败", e);
        } finally {
            com.hznu.library.util.DBUtil.close(conn);
        }
    }
}
