package com.hznu.library.dao;

import com.hznu.library.entity.Category;

import java.util.List;

/**
 * 分类查询（只读）。分类由管理员在数据库里维护，界面只负责下拉展示。
 */
public interface CategoryDao {

    List<Category> findAll();
}
