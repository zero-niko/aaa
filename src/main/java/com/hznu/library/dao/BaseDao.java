package com.hznu.library.dao;

import java.util.List;

/**
 * 通用数据访问契约。五个方法覆盖单表增删改查，
 * 泛型 T 让各子接口拿到具体实体类型，无需强转。
 */
public interface BaseDao<T> {

    int insert(T entity);

    int update(T entity);

    int deleteById(int id);

    T findById(int id);

    List<T> findAll();
}
