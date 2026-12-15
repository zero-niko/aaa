package com.hznu.library.service;

import com.hznu.library.dao.BookDao;
import com.hznu.library.dao.BorrowRecordDao;
import com.hznu.library.dao.CategoryDao;
import com.hznu.library.dao.impl.BookDaoImpl;
import com.hznu.library.dao.impl.BorrowRecordDaoImpl;
import com.hznu.library.dao.impl.CategoryDaoImpl;
import com.hznu.library.entity.Book;
import com.hznu.library.entity.Category;
import com.hznu.library.exception.BizException;
import com.hznu.library.util.DBUtil;

import java.util.List;

/**
 * 图书业务：增删改查与库存维护。
 */
public class BookService {

    private final BookDao bookDao = new BookDaoImpl();
    private final BorrowRecordDao recordDao = new BorrowRecordDaoImpl();
    private final CategoryDao categoryDao = new CategoryDaoImpl();

    public List<Book> search(BookQuery query) {
        return bookDao.search(query);
    }

    /** 只有唯一的匹配结果或准确的 ISBN 才能直接借出。 */
    public Book resolveForLoan(String input) {
        if (input == null || input.isBlank()) return null;
        String code = input.strip();
        List<Book> matches = search(new BookQuery(code).setPageSize(2));
        if (matches.isEmpty()) return null;
        if (matches.size() == 1) return matches.get(0);
        for (Book book : matches) {
            if (code.equalsIgnoreCase(book.getIsbn())) return book;
        }
        throw new BizException("匹配到多本图书，请输入完整 ISBN 或更具体的书名");
    }

    public int count(BookQuery query) {
        return bookDao.count(query);
    }

    public Book findById(int bookId) {
        return bookDao.findById(bookId);
    }

    public List<Category> categories() {
        return categoryDao.findAll();
    }

    public int totalCopies() {
        return bookDao.totalCopies();
    }

    public List<Book> lowStock() {
        return bookDao.lowStock();
    }

    /** 分类 → 借阅次数，供统计页展示 */
    public List<java.util.Map<String, Object>> categoryStatistics() {
        return bookDao.categoryStatistics();
    }

    /** 新增：ISBN 唯一 + 入库册数不能小于 0 */
    public void addBook(Book book) {
        validate(book);
        if (bookDao.existsIsbn(book.getIsbn(), null)) {
            throw new BizException("ISBN 已存在：" + book.getIsbn());
        }
        if (book.getTotalCount() <= 0) {
            throw new BizException("入库册数必须大于 0");
        }
        book.setAvailableCount(book.getTotalCount());
        bookDao.insert(book);
    }

    /**
     * 修改：册数变化时同步可借数。
     * 例如原有 3 册借出 2 册（可借 1），改成 5 册后可借应变为 3。
     */
    public void updateBook(Book book) {
        validate(book);
        Book old = bookDao.findById(book.getBookId());
        if (old == null) {
            throw new BizException("图书不存在，可能已被删除");
        }
        if (bookDao.existsIsbn(book.getIsbn(), book.getBookId())) {
            throw new BizException("ISBN 已被其他图书占用：" + book.getIsbn());
        }
        int borrowed = old.getTotalCount() - old.getAvailableCount();
        int newTotal = book.getTotalCount();
        if (newTotal < borrowed) {
            throw new BizException("已有 " + borrowed + " 册在借，总册数不能小于该值");
        }
        book.setAvailableCount(newTotal - borrowed);
        if (bookDao.update(book) != 1) {
            throw new BizException("馆藏状态已变更，请刷新后重试");
        }
    }

    /** 删除：有借阅历史则拒绝，外键 RESTRICT 兜底 */
    public void deleteBook(int bookId) {
        DBUtil.begin();
        try {
            Book book = bookDao.findById(bookId);
            if (book == null) {
                throw new BizException("图书不存在");
            }
            if (recordDao.countActiveByBook(bookId) > 0) {
                throw new BizException("《" + book.getTitle() + "》仍有未归还记录，无法删除");
            }
            if (recordDao.countByBook(bookId) > 0) {
                throw new BizException("《" + book.getTitle() + "》已有借阅历史，建议保留而非删除");
            }
            bookDao.deleteById(bookId);
            DBUtil.commit();
        } catch (RuntimeException e) {
            DBUtil.rollback();
            throw e;
        } finally {
            DBUtil.end();
        }
    }

    private static void checkLength(String value, int max, String label) {
        if (value != null && value.length() > max) throw new BizException(label + "不能超过 " + max + " 字");
    }

    private void validate(Book book) {
        if (book == null) {
            throw new BizException("图书信息不能为空");
        }
        if (book.getTitle() == null || book.getTitle().isBlank()) {
            throw new BizException("书名不能为空");
        }
        if (book.getIsbn() == null || book.getIsbn().isBlank()) {
            throw new BizException("ISBN 不能为空");
        }
        if (book.getIsbn().length() > 20) {
            throw new BizException("ISBN 不能超过 20 位");
        }
        checkLength(book.getSynopsis(), 2000, "内容简介");
        checkLength(book.getCallNumber(), 64, "索书号");
        checkLength(book.getShelf(), 100, "馆藏位置");
        checkLength(book.getLanguage(), 32, "语种");
        if (book.getPages() != null && book.getPages() < 1) {
            throw new BizException("页数应为正整数");
        }
        if (book.getTitle().length() > 100) {
            throw new BizException("书名不能超过 100 字");
        }
    }
}
