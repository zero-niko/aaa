package com.hznu.library.dao;

import com.hznu.library.entity.Book;
import com.hznu.library.service.BookQuery;

import java.util.List;
import java.util.Map;

/**
 * 图书数据访问。通用 CRUD 来自 BaseDao，这里只声明图书特有的查询与库存操作。
 */
public interface BookDao extends BaseDao<Book> {

    /** 条件查询（关键词走通配符转换，排序字段走白名单） */
    List<Book> search(BookQuery query);

    /** 与 search 同条件的总数，用于分页 */
    int count(BookQuery query);

    /** ISBN 是否已被占用，excludeId 用于编辑时排除自己 */
    boolean existsIsbn(String isbn, Integer excludeId);

    /**
     * 原子扣减库存：UPDATE ... WHERE available_count > 0。
     * 返回受影响行数，0 表示库存不足或图书不存在。
     */
    int decreaseStock(int bookId);

    /** 归还时增加库存 */
    int increaseStock(int bookId);

    /** 库存预警：可借数为 0 的图书 */
    List<Book> lowStock();

    /** 分类 → 借阅次数 */
    List<Map<String, Object>> categoryStatistics();

    /** 馆藏总册数（各书 total_count 之和） */
    int totalCopies();
}
