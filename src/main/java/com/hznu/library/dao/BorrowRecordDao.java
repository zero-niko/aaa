package com.hznu.library.dao;

import com.hznu.library.entity.BorrowRecord;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 借阅记录数据访问。
 */
public interface BorrowRecordDao extends BaseDao<BorrowRecord> {

    /** 归还前在事务内锁定该条借阅，避免两个客户端同时回加库存。 */
    BorrowRecord lockForReturn(long recordId);

    int extendLoan(long recordId, java.time.LocalDate dueDate);

    BorrowRecord findByRecordId(long recordId);

    /** 某人的借阅记录，onlyActive 为 true 时只返回借阅中与逾期 */
    List<BorrowRecord> listByUser(int userId, boolean onlyActive);

    /** 该用户是否已借同一本书未还 */
    BorrowRecord findActiveByUserAndBook(int userId, int bookId);

    /** 该用户当前占用的借阅名额（借阅中 + 逾期） */
    int countActiveByUser(int userId);

    /** 全部在借记录，供借阅办理页展示 */
    List<BorrowRecord> listActive();

    /** 逾期清单 */
    List<BorrowRecord> listOverdue();

    /** 把已过应还日期但仍是借阅中的记录批量置为逾期，返回更新条数 */
    int markOverdue();

    /** 图书借阅排行 */
    List<Map<String, Object>> rankTop(int limit);

    /** 指定日期区间的每日借阅量 */
    List<Map<String, Object>> dailyCount(LocalDate from, LocalDate to);

    /** 今日借出册数 */
    int countToday();

    /** 未归还记录数（删除图书前校验用） */
    int countActiveByBook(int bookId);

    /** 该书全部借阅记录数（含历史），用于判断能否物理删除 */
    int countByBook(int bookId);
}
