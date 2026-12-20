package com.hznu.library.service;

import com.hznu.library.dao.BorrowRecordDao;
import com.hznu.library.dao.MessageDao;
import com.hznu.library.dao.impl.BorrowRecordDaoImpl;
import com.hznu.library.dao.impl.MessageDaoImpl;
import com.hznu.library.entity.BorrowRecord;
import com.hznu.library.entity.Message;
import com.hznu.library.entity.MessageType;
import com.hznu.library.exception.BizException;

import java.math.BigDecimal;
import java.util.List;

/**
 * 消息业务：借阅/归还回执由借阅事务写入，逾期提醒由定时扫描生成。
 * 消息只属于单个用户，读取和置已读都必须带本人 userId。
 */
public class MessageService {

    private final MessageDao messageDao = new MessageDaoImpl();
    private final BorrowRecordDao recordDao = new BorrowRecordDaoImpl();

    public List<Message> listByUser(int userId, boolean onlyUnread) {
        return messageDao.listByUser(userId, onlyUnread);
    }

    public int countUnread(int userId) {
        return messageDao.countUnread(userId);
    }

    public void markRead(long messageId, int userId) {
        if (messageId <= 0 || messageDao.markRead(messageId, userId) == 0) {
            throw new BizException("消息不存在或无权操作");
        }
    }

    public int markAllRead(int userId) {
        return messageDao.markAllRead(userId);
    }

    /** 借书成功回执；在 BorrowService 的事务中调用，失败会随借书一起回滚。 */
    public void sendBorrowSuccess(BorrowRecord r) {
        if (r == null || r.getRecordId() <= 0) {
            return;
        }
        String content = "您已借阅《" + safe(r.getBookTitle()) + "》，借出日期 " + r.getBorrowDate()
                + "，应还日期 " + r.getDueDate() + "。请按时归还，逾期将按每日 0.2 元计收罚金。";
        messageDao.insertIfAbsent(new Message(r.getUserId(), MessageType.BORROW,
                "借阅成功", content, "BORROW:" + r.getRecordId(), r.getRecordId()));
    }

    /** 还书成功回执；罚金信息与归还事务保持一致。 */
    public void sendReturnSuccess(BorrowRecord r, BigDecimal fine) {
        if (r == null || r.getRecordId() <= 0) {
            return;
        }
        BigDecimal amount = fine == null ? BigDecimal.ZERO : fine;
        String content = "您已归还《" + safe(r.getBookTitle()) + "》，归还日期 " + r.getReturnDate()
                + "。" + (amount.compareTo(BigDecimal.ZERO) > 0
                ? "本次逾期产生罚金 " + amount.toPlainString() + " 元。"
                : "本次未产生罚金。");
        messageDao.insertIfAbsent(new Message(r.getUserId(), MessageType.RETURN,
                "归还成功", content, "RETURN:" + r.getRecordId(), r.getRecordId()));
    }

    /**
     * 为当前所有逾期未还记录生成提醒。bizKey 包含记录号和应还日期，
     * 因此重复扫描、多个客户端同时扫描都不会产生重复消息。
     */
    public int generateOverdueMessages() {
        int added = 0;
        for (BorrowRecord r : recordDao.listOverdue()) {
            String bizKey = "OVERDUE:" + r.getRecordId() + ":" + r.getDueDate();
            String content = "您借阅的《" + safe(r.getBookTitle()) + "》应于 " + r.getDueDate()
                    + " 归还，目前已经逾期，请尽快归还。逾期罚金按每日 0.2 元计算，单笔最高 20 元；"
                    + "实际天数与金额请以借阅中心实时计算为准。";
            Message message = new Message(r.getUserId(), MessageType.OVERDUE,
                    "图书逾期提醒", content, bizKey, r.getRecordId());
            added += messageDao.insertIfAbsent(message) > 0 ? 1 : 0;
        }
        return added;
    }

    private String safe(String value) {
        return value == null || value.isBlank() ? "未知图书" : value;
    }
}
