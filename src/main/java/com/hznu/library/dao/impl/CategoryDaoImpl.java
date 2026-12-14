package com.hznu.library.dao.impl;

import com.hznu.library.dao.CategoryDao;
import com.hznu.library.entity.Category;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * 分类查询实现。
 */
public class CategoryDaoImpl implements CategoryDao {

    @Override
    public List<Category> findAll() {
        String sql = "SELECT category_id, name, sort_no FROM t_category ORDER BY sort_no, category_id";
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Category> list = new ArrayList<>();
            while (rs.next()) {
                Category c = new Category(rs.getInt("category_id"), rs.getString("name"));
                c.setSortNo(rs.getInt("sort_no"));
                list.add(c);
            }
            return list;
        } catch (SQLException e) {
            throw new DataAccessException("查询分类失败", e);
        } finally {
            DBUtil.close(conn);
        }
    }
}
