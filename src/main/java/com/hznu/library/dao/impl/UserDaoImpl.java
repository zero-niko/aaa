package com.hznu.library.dao.impl;

import com.hznu.library.dao.UserDao;
import com.hznu.library.entity.Admin;
import com.hznu.library.entity.Reader;
import com.hznu.library.entity.User;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户 DAO。按 role 列构造不同子类，
 * 这样上层拿到的就是 Admin 或 Reader，多态才有意义。
 */
public class UserDaoImpl extends AbstractDao<User> implements UserDao {

    @Override
    protected String tableName() {
        return "t_user";
    }

    @Override
    protected String idColumn() {
        return "user_id";
    }

    @Override
    protected User mapRow(ResultSet rs) throws SQLException {
        String role = rs.getString("role");
        User u;
        if ("ADMIN".equals(role)) {
            u = new Admin();
            u.setMaxBorrow(0);
        } else {
            Reader r = new Reader();
            r.setReaderNo(rs.getString("reader_no"));
            r.setBorrowDays(rs.getInt("borrow_days"));
            u = r;
        }
        u.setUserId(rs.getInt("user_id"));
        u.setUsername(rs.getString("username"));
        u.setPassword(rs.getString("password"));
        u.setSalt(rs.getString("salt"));
        u.setRealName(rs.getString("real_name"));
        u.setPhone(rs.getString("phone"));
        u.setMaxBorrow(rs.getInt("max_borrow"));
        u.setStatus(rs.getInt("status"));
        return u;
    }

    @Override
    public User lockForBorrow(int userId) {
        return queryOne("SELECT * FROM t_user WHERE user_id = ? FOR UPDATE", userId);
    }

    @Override
    public User findByUsername(String username) {
        return queryOne("SELECT * FROM t_user WHERE LOWER(username) = LOWER(?)", username);
    }

    @Override
    public List<User> search(String keyword, String role, Integer status) {
        StringBuilder sql = new StringBuilder("SELECT * FROM t_user WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (LOWER(real_name) LIKE LOWER(?) OR LOWER(username) LIKE LOWER(?) "
                    + "OR LOWER(reader_no) LIKE LOWER(?))");
            String p = "%" + keyword.trim() + "%";
            params.add(p);
            params.add(p);
            params.add(p);
        }
        if (role != null && !role.isBlank()) {
            sql.append(" AND role = ?");
            params.add(role);
        }
        if (status != null) {
            sql.append(" AND status = ?");
            params.add(status);
        }
        sql.append(" ORDER BY role DESC, user_id");
        return query(sql.toString(), params.toArray());
    }

    @Override
    public int insert(User u) {
        String sql = "INSERT INTO t_user (username, password, salt, real_name, role, reader_no, "
                + "borrow_days, phone, max_borrow, status) VALUES (?,?,?,?,?,?,?,?,?,?)";
        int id = insertReturnKey(sql, u.getUsername(), u.getPassword(), u.getSalt(), u.getRealName(),
                u.getRole(), u instanceof Reader r ? r.getReaderNo() : null,
                u instanceof Reader r2 ? r2.getBorrowDays() : 0,
                u.getPhone(), u.getMaxBorrow(), u.getStatus());
        u.setUserId(id);
        return id;
    }

    /** 通用更新走 updateProfile，避免误改密码列 */
    @Override
    public int update(User u) {
        return updateProfile(u);
    }

    @Override
    public int updateProfile(User u) {
        String sql = "UPDATE t_user SET real_name=?, phone=?, max_borrow=?, status=?, "
                + "reader_no=?, borrow_days=? WHERE user_id=?";
        return execute(sql, u.getRealName(), u.getPhone(), u.getMaxBorrow(), u.getStatus(),
                u instanceof Reader r ? r.getReaderNo() : null,
                u instanceof Reader r2 ? r2.getBorrowDays() : 0,
                u.getUserId());
    }

    @Override
    public int updateStatus(int userId, int status) {
        return execute("UPDATE t_user SET status = ? WHERE user_id = ?", status, userId);
    }

    @Override
    public int updatePassword(int userId, String passwordHash, String salt, String oldSalt) {
        return execute("UPDATE t_user SET password = ?, salt = ? WHERE user_id = ? AND salt = ? AND status = 1",
                passwordHash, salt, userId, oldSalt);
    }

    @Override
    public boolean existsReaderNo(String readerNo, Integer excludeId) {
        if (readerNo == null || readerNo.isBlank()) {
            return false;
        }
        String sql = "SELECT COUNT(*) FROM t_user WHERE reader_no = ?"
                + (excludeId == null ? "" : " AND user_id <> ?");
        Object[] params = excludeId == null ? new Object[]{readerNo} : new Object[]{readerNo, excludeId};
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("校验读者编号失败", e);
        } finally {
            DBUtil.close(conn);
        }
    }
}
