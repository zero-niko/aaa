package com.hznu.library.dao.impl;

import com.hznu.library.dao.BorrowRecordDao;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.BorrowStatus;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 借阅记录 DAO。联表带出读者姓名与书名，界面不必再为每条记录二次查询。
 */
public class BorrowRecordDaoImpl extends AbstractDao<BorrowRecord> implements BorrowRecordDao {

    private static final String BASE_SELECT =
            "SELECT r.*, u.real_name AS reader_name, u.reader_no AS reader_no, b.title AS book_title "
                    + "FROM t_borrow_record r "
                    + "LEFT JOIN t_user u ON u.user_id = r.user_id "
                    + "LEFT JOIN t_book b ON b.book_id = r.book_id ";

    @Override
    protected String tableName() {
        return "t_borrow_record";
    }

    @Override
    protected String idColumn() {
        return "record_id";
    }

    @Override
    protected BorrowRecord mapRow(ResultSet rs) throws SQLException {
        BorrowRecord r = new BorrowRecord();
        r.setRecordId(rs.getLong("record_id"));
        r.setUserId(rs.getInt("user_id"));
        r.setBookId(rs.getInt("book_id"));
        r.setReaderName(optString(rs, "reader_name"));
        r.setReaderNo(optString(rs, "reader_no"));
        r.setBookTitle(optString(rs, "book_title"));
        java.sql.Date bd = rs.getDate("borrow_date");
        java.sql.Date dd = rs.getDate("due_date");
        java.sql.Date rd = rs.getDate("return_date");
        r.setBorrowDate(bd == null ? null : bd.toLocalDate());
        r.setDueDate(dd == null ? null : dd.toLocalDate());
        r.setReturnDate(rd == null ? null : rd.toLocalDate());
        r.setStatus(rs.getInt("status"));
        r.setRenewCount(rs.getInt("renew_count"));
        r.setFine(rs.getBigDecimal("fine"));
        return r;
    }

    @Override
    public int insert(BorrowRecord r) {
        String sql = "INSERT INTO t_borrow_record (user_id, book_id, borrow_date, due_date, "
                + "status, renew_count, fine) VALUES (?,?,?,?,?,?,?)";
        int id = insertReturnKey(sql, r.getUserId(), r.getBookId(), r.getBorrowDate(), r.getDueDate(),
                r.getStatus(), r.getRenewCount(), r.getFine());
        r.setRecordId(id);
        return id;
    }

    @Override
    public int update(BorrowRecord r) {
        String sql = "UPDATE t_borrow_record SET return_date=?, status=?, renew_count=?, "
                + "due_date=?, fine=? WHERE record_id=?";
        return execute(sql, r.getReturnDate(), r.getStatus(), r.getRenewCount(),
                r.getDueDate(), r.getFine(), r.getRecordId());
    }

    @Override
    public BorrowRecord lockForReturn(long recordId) {
        return queryOne("SELECT * FROM t_borrow_record WHERE record_id = ? FOR UPDATE", recordId);
    }

    @Override
    public int extendLoan(long recordId, LocalDate dueDate) {
        return execute("UPDATE t_borrow_record SET due_date=?, renew_count=1 "
                + "WHERE record_id=? AND status=0 AND renew_count=0", dueDate, recordId);
    }

    @Override
    public BorrowRecord findByRecordId(long recordId) {
        return queryOne(BASE_SELECT + " WHERE r.record_id = ?", recordId);
    }

    @Override
    public List<BorrowRecord> listByUser(int userId, boolean onlyActive) {
        String sql = BASE_SELECT + " WHERE r.user_id = ?"
                + (onlyActive ? " AND r.status IN (0,2)" : "")
                + " ORDER BY r.borrow_date DESC, r.record_id DESC";
        return query(sql, userId);
    }

    @Override
    public BorrowRecord findActiveByUserAndBook(int userId, int bookId) {
        return queryOne(BASE_SELECT + " WHERE r.user_id = ? AND r.book_id = ? AND r.status IN (0,2)",
                userId, bookId);
    }

    @Override
    public int countActiveByUser(int userId) {
        String sql = "SELECT COUNT(*) FROM t_borrow_record WHERE user_id = ? AND status IN (0,2)";
        return scalar(sql, userId);
    }

    @Override
    public List<BorrowRecord> listActive() {
        return query(BASE_SELECT + " WHERE r.status IN (0,2) ORDER BY r.due_date ASC");
    }

    @Override
    public List<BorrowRecord> listOverdue() {
        return query(BASE_SELECT + " WHERE r.status IN (0,2) AND r.due_date < ? ORDER BY r.due_date ASC",
                LocalDate.now());
    }

    @Override
    public int markOverdue() {
        // 先查出已过应还日仍是"借阅中"的记录，逐条置为逾期并写回罚金
        List<BorrowRecord> list = query(BASE_SELECT + " WHERE r.status = 0 AND r.due_date < ?",
                LocalDate.now());
        int updated = 0;
        String sql = "UPDATE t_borrow_record SET status = ?, fine = ? WHERE record_id = ? AND status=0";
        for (BorrowRecord r : list) {
            r.setStatus(BorrowStatus.OVERDUE.getCode());
            updated += execute(sql, r.getStatus(), r.calcFine(), r.getRecordId());
        }
        return updated;
    }

    @Override
    public List<Map<String, Object>> rankTop(int limit) {
        String sql = "SELECT b.book_id AS book_id, b.title AS title, COUNT(r.record_id) AS cnt "
                + "FROM t_borrow_record r JOIN t_book b ON b.book_id = r.book_id "
                + "GROUP BY b.book_id, b.title ORDER BY cnt DESC LIMIT ?";
        return rows(sql, limit);
    }

    @Override
    public List<Map<String, Object>> dailyCount(LocalDate from, LocalDate to) {
        String sql = "SELECT borrow_date AS d, COUNT(*) AS cnt FROM t_borrow_record "
                + "WHERE borrow_date >= ? AND borrow_date <= ? GROUP BY borrow_date";
        return rows(sql, from, to);
    }

    @Override
    public int countToday() {
        return scalar("SELECT COUNT(*) FROM t_borrow_record WHERE borrow_date = ?", LocalDate.now());
    }

    @Override
    public int countActiveByBook(int bookId) {
        return scalar("SELECT COUNT(*) FROM t_borrow_record WHERE book_id = ? AND status IN (0,2)", bookId);
    }

    @Override
    public int countByBook(int bookId) {
        return scalar("SELECT COUNT(*) FROM t_borrow_record WHERE book_id = ?", bookId);
    }

    /* ---------------- 私有工具 ---------------- */

    private int scalar(String sql, Object... params) {
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("统计失败", e);
        } finally {
            DBUtil.close(conn);
        }
    }

    private List<Map<String, Object>> rows(String sql, Object... params) {
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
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
            throw new DataAccessException("统计查询失败", e);
        } finally {
            DBUtil.close(conn);
        }
    }
}
