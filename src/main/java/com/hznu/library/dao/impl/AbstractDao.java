package com.hznu.library.dao.impl;

import com.hznu.library.dao.BaseDao;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.util.DBUtil;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 通用模板：把参数绑定、结果集遍历、资源关闭这些易错样板代码收在一处，
 * 子类只需回答"我操作哪张表""一行记录怎么变成对象"。
 *
 * 通用逻辑上收、特有查询下沉——这是数据访问层的基本取舍。
 */
public abstract class AbstractDao<T> implements BaseDao<T> {

    protected abstract String tableName();

    protected abstract String idColumn();

    protected abstract T mapRow(ResultSet rs) throws SQLException;

    @Override
    public T findById(int id) {
        String sql = "SELECT * FROM " + tableName() + " WHERE " + idColumn() + " = ?";
        return queryOne(sql, id);
    }

    @Override
    public List<T> findAll() {
        return query("SELECT * FROM " + tableName() + " ORDER BY " + idColumn());
    }

    @Override
    public int deleteById(int id) {
        return execute("DELETE FROM " + tableName() + " WHERE " + idColumn() + " = ?", id);
    }

    /* ---------------- 通用执行方法 ---------------- */

    protected List<T> query(String sql, Object... params) {
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
                return list;
            }
        } catch (SQLException e) {
            throw new DataAccessException("查询失败：" + sql, e);
        } finally {
            DBUtil.close(conn);
        }
    }

    protected T queryOne(String sql, Object... params) {
        List<T> list = query(sql, params);
        return list.isEmpty() ? null : list.get(0);
    }

    protected int execute(String sql, Object... params) {
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("执行失败：" + sql, e);
        } finally {
            DBUtil.close(conn);
        }
    }

    /** 插入并回填自增主键 */
    protected int insertReturnKey(String sql, Object... params) {
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("插入失败：" + sql, e);
        } finally {
            DBUtil.close(conn);
        }
    }

    /** 参数绑定：把 Java 类型转成 JDBC 认的类型，不认识的统一按 toString */
    protected void bind(PreparedStatement ps, Object... params) throws SQLException {
        if (params == null) {
            return;
        }
        for (int i = 0; i < params.length; i++) {
            Object v = params[i];
            int idx = i + 1;
            if (v == null) {
                ps.setObject(idx, null);
            } else if (v instanceof byte[] bytes) {
                ps.setBytes(idx, bytes);
            } else if (v instanceof LocalDate d) {
                ps.setDate(idx, java.sql.Date.valueOf(d));
            } else if (v instanceof BigDecimal bd) {
                ps.setBigDecimal(idx, bd);
            } else if (v instanceof Integer || v instanceof Long || v instanceof Boolean) {
                ps.setObject(idx, v);
            } else {
                ps.setString(idx, v.toString());
            }
        }
    }

    /** 读取可能不存在的列（联表查询时部分语句没有该列） */
    protected String optString(ResultSet rs, String column) {
        try {
            return rs.getString(column);
        } catch (SQLException e) {
            return null;
        }
    }

    protected Integer optInt(ResultSet rs, String column) {
        try {
            int v = rs.getInt(column);
            return rs.wasNull() ? null : v;
        } catch (SQLException e) {
            return null;
        }
    }
}
