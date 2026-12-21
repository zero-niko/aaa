package com.hznu.library.service;

import com.hznu.library.dao.BookDao;
import com.hznu.library.dao.BorrowRecordDao;
import com.hznu.library.dao.UserDao;
import com.hznu.library.dao.impl.BookDaoImpl;
import com.hznu.library.dao.impl.BorrowRecordDaoImpl;
import com.hznu.library.dao.impl.UserDaoImpl;
import com.hznu.library.entity.Book;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.BorrowStatus;
import com.hznu.library.entity.Reader;
import com.hznu.library.entity.User;
import com.hznu.library.exception.BizException;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.util.DBUtil;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 借阅业务。借书与还书是系统里仅有的跨两张表的写操作，
 * 事务边界全部落在这一层。
 */
public class BorrowService {

    private final BorrowRecordDao recordDao = new BorrowRecordDaoImpl();
    private final BookDao bookDao = new BookDaoImpl();
    private final UserDao userDao = new UserDaoImpl();
    private final MessageService messageService = new MessageService();

    /**
     * 借书。顺序很关键：先校验 → 扣库存 → 写记录 → 提交。
     * 先锁定读者行，再校验额度与重复借阅，避免两个客户端同时通过校验。
     */
    public BorrowRecord borrow(int userId, int bookId) {
        DBUtil.begin();
        try {
            User user = userDao.lockForBorrow(userId);
            if (user == null) {
                throw new BizException("读者不存在");
            }
            if (!(user instanceof Reader)) {
                throw new BizException("只有读者账号可以借阅图书");
            }
            int borrowing = recordDao.countActiveByUser(userId);
            if (!user.canBorrow(borrowing)) {
                throw new BizException("已达借阅上限（" + user.getMaxBorrow() + " 册）或账号已停用");
            }
            if (recordDao.findActiveByUserAndBook(userId, bookId) != null) {
                throw new BizException("该书尚未归还，不能重复借阅");
            }
            // 判断与扣减合成一条语句，由数据库行锁保证不会超借
            int affected = bookDao.decreaseStock(bookId);
            if (affected == 0) {
                throw new BizException("图书已全部借出");
            }
            Book book = bookDao.findById(bookId);
            int days = user.getBorrowDays() > 0 ? user.getBorrowDays() : 30;
            LocalDate today = LocalDate.now();
            BorrowRecord record = new BorrowRecord(userId, bookId, today, today.plusDays(days));
            recordDao.insert(record);
            record.setBookTitle(book == null ? "" : book.getTitle());
            record.setReaderName(user.getRealName());
            // 借阅回执和借阅记录放在同一个事务里，消息写入失败不会留下半条借阅
            messageService.sendBorrowSuccess(record);
            DBUtil.commit();
            return record;
        } catch (RuntimeException e) {
            DBUtil.rollback();
            if (e instanceof BizException) {
                throw e;
            }
            throw new DataAccessException("借书失败：" + e.getMessage(), e);
        } finally {
            DBUtil.end();
        }
    }

    /** 还书：置归还、算罚金、回加库存，同一事务内完成 */
    public BigDecimal returnBook(long recordId, int operatorId) {
        DBUtil.begin();
        try {
            User operator = userDao.findById(operatorId);
            if (operator == null || !operator.isEnabled()) {
                throw new BizException("操作账号不存在或已停用");
            }
            BorrowRecord record = recordDao.lockForReturn(recordId);
            if (record == null || (!"ADMIN".equals(operator.getRole()) && record.getUserId() != operatorId)) {
                throw new BizException("借阅记录不存在或无权归还");
            }
            if (!record.isActive()) {
                throw new BizException("该记录已归还，无需重复操作");
            }
            record.setReturnDate(LocalDate.now());
            record.setStatus(BorrowStatus.RETURNED.getCode());
            BigDecimal fine = record.calcFine();
            record.setFine(fine);
            recordDao.update(record);
            int affected = bookDao.increaseStock(record.getBookId());
            if (affected == 0) {
                throw new BizException("库存异常：可借数已达总册数，请联系管理员核对");
            }
            BorrowRecord detailed = recordDao.findByRecordId(recordId);
            messageService.sendReturnSuccess(detailed == null ? record : detailed, fine);
            DBUtil.commit();
            return fine;
        } catch (RuntimeException e) {
            DBUtil.rollback();
            if (e instanceof BizException) {
                throw e;
            }
            throw new DataAccessException("还书失败：" + e.getMessage(), e);
        } finally {
            DBUtil.end();
        }
    }

    /** 续借：未逾期且未续借过，应还日期顺延 15 天 */
    public LocalDate renew(long recordId) {
        BorrowRecord record = recordDao.findByRecordId(recordId);
        if (record == null) {
            throw new BizException("借阅记录不存在");
        }
        if (!record.isActive()) {
            throw new BizException("该记录已归还，无需续借");
        }
        if (record.isOverdue()) {
            throw new BizException("已逾期，不能续借，请先归还");
        }
        if (record.getRenewCount() >= 1) {
            throw new BizException("每册只能续借一次");
        }
        LocalDate due = record.getDueDate().plusDays(15);
        if (recordDao.extendLoan(recordId, due) != 1) {
            throw new BizException("借阅状态已变更，请刷新后重试");
        }
        return due;
    }

    public List<BorrowRecord> listActive() {
        return recordDao.listActive();
    }

    public List<BorrowRecord> listByUser(int userId, boolean onlyActive) {
        return recordDao.listByUser(userId, onlyActive);
    }

    public List<BorrowRecord> listOverdue() {
        return recordDao.listOverdue();
    }

    public int countActive() {
        return recordDao.listActive().size();
    }

    public int countToday() {
        return recordDao.countToday();
    }

    /** 程序启动时扫描逾期并写回罚金，返回更新条数 */
    public int markOverdue() {
        DBUtil.begin();
        try {
            int n = recordDao.markOverdue();
            DBUtil.commit();
            return n;
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.end();
        }
    }

    /** 近 7 日借阅量，返回长度 7 的数组，index 0 为 6 天前 */
    public int[] last7Days() {
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(6);
        List<Map<String, Object>> rows = recordDao.dailyCount(from, today);
        int[] counts = new int[7];
        for (Map<String, Object> row : rows) {
            Object d = row.get("d");
            Object c = row.get("cnt");
            LocalDate date = toLocalDate(d);
            if (date != null && c instanceof Number n) {
                int idx = (int) java.time.temporal.ChronoUnit.DAYS.between(from, date);
                if (idx >= 0 && idx < 7) {
                    counts[idx] = n.intValue();
                }
            }
        }
        return counts;
    }

    public List<Map<String, Object>> rank(int limit) {
        return recordDao.rankTop(limit);
    }

    /** 读者编号或姓名 → User，供借阅办理页输入后定位读者 */
    public User findReader(String cardOrName) {
        User u = userDao.findByUsername(cardOrName);
        if (u != null) {
            return u;
        }
        List<User> list = userDao.search(cardOrName, "READER", 1);
        return list.isEmpty() ? null : list.get(0);
    }

    /** 借阅上限提示用：某读者还能借几册 */
    public int remainingQuota(User user) {
        if (user == null) {
            return 0;
        }
        int borrowing = recordDao.countActiveByUser(user.getUserId());
        return Math.max(0, user.getMaxBorrow() - borrowing);
    }

    private LocalDate toLocalDate(Object o) {
        if (o instanceof LocalDate d) {
            return d;
        }
        if (o instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (o instanceof String s && !s.isBlank()) {
            return LocalDate.parse(s.substring(0, 10));
        }
        return null;
    }

    /** 借书时给界面用：按卡号定位读者后判断是否满足条件 */
    public void checkBorrowable(User user, int bookId) {
        if (user == null) {
            throw new BizException("请先选择读者");
        }
        if (user instanceof Reader r && !r.isEnabled()) {
            throw new BizException("该读者账号已停用");
        }
        int borrowing = recordDao.countActiveByUser(user.getUserId());
        if (!user.canBorrow(borrowing)) {
            throw new BizException("已达借阅上限（" + user.getMaxBorrow() + " 册）");
        }
        if (recordDao.findActiveByUserAndBook(user.getUserId(), bookId) != null) {
            throw new BizException("该读者尚未归还此书");
        }
    }
}
