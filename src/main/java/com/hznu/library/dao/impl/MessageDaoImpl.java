package com.hznu.library.dao.impl;

import com.hznu.library.dao.MessageDao;
import com.hznu.library.entity.Message;
import com.hznu.library.exception.DataAccessException;
import com.hznu.library.util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 消息 DAO。消息表只有按用户查询和置已读两种访问方式。
 * biz_key 上有唯一约束，扫描任务并发执行时由数据库兜底去重。
 */
public class MessageDaoImpl extends AbstractDao<Message> implements MessageDao {

    @Override
    protected String tableName() {
        return "t_message";
    }

    @Override
    protected String idColumn() {
        return "message_id";
    }

    @Override
    protected Message mapRow(ResultSet rs) throws SQLException {
        Message m = new Message();
        m.setMessageId(rs.getLong("message_id"));
        m.setUserId(rs.getInt("user_id"));
        m.setType(rs.getString("message_type"));
        m.setTitle(rs.getString("title"));
        m.setContent(rs.getString("content"));
        m.setBizKey(rs.getString("biz_key"));
        m.setRead(rs.getInt("is_read") == 1);
        long recordId = rs.getLong("related_record_id");
        if (!rs.wasNull()) {
            m.setRelatedRecordId(recordId);
        }
        Timestamp created = rs.getTimestamp("create_time");
        if (created != null) {
            m.setCreateTime(created.toLocalDateTime());
        }
        return m;
    }

    @Override
    public int insert(Message m) {
        String sql = "INSERT INTO t_message (user_id, message_type, title, content, biz_key, "
                + "is_read, related_record_id) VALUES (?,?,?,?,?,?,?)";
        int id = insertReturnKey(sql, m.getUserId(), m.getType(), m.getTitle(), m.getContent(),
                m.getBizKey(), m.isRead() ? 1 : 0, m.getRelatedRecordId());
        m.setMessageId(id);
        return id;
    }

    @Override
    public int update(Message m) {
        String sql = "UPDATE t_message SET message_type=?, title=?, content=?, is_read=?, "
                + "related_record_id=? WHERE message_id=?";
        return execute(sql, m.getType(), m.getTitle(), m.getContent(), m.isRead() ? 1 : 0,
                m.getRelatedRecordId(), m.getMessageId());
    }

    @Override
    public List<Message> listByUser(int userId, boolean onlyUnread) {
        String sql = "SELECT * FROM t_message WHERE user_id = ?"
                + (onlyUnread ? " AND is_read = 0" : "")
                + " ORDER BY create_time DESC, message_id DESC";
        return query(sql, userId);
    }

    @Override
    public int countUnread(int userId) {
        return scalar("SELECT COUNT(*) FROM t_message WHERE user_id = ? AND is_read = 0", userId);
    }

    @Override
    public int markRead(long messageId, int userId) {
        return execute("UPDATE t_message SET is_read = 1 WHERE message_id = ? AND user_id = ?",
                messageId, userId);
    }

    @Override
    public int markAllRead(int userId) {
        return execute("UPDATE t_message SET is_read = 1 WHERE user_id = ? AND is_read = 0", userId);
    }

    @Override
    public Message findByBizKey(String bizKey) {
        if (bizKey == null || bizKey.isBlank()) {
            return null;
        }
        return queryOne("SELECT * FROM t_message WHERE biz_key = ?", bizKey);
    }

    @Override
    public int insertIfAbsent(Message m) {
        if (m.getBizKey() != null && !m.getBizKey().isBlank()
                && findByBizKey(m.getBizKey()) != null) {
            return 0;
        }
        try {
            return insert(m) > 0 ? 1 : 0;
        } catch (DataAccessException e) {
            if (isDuplicateKey(e)) {
                return 0;
            }
            throw e;
        }
    }

    private boolean isDuplicateKey(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SQLException sql) {
                if ("23505".equals(sql.getSQLState()) || sql.getErrorCode() == 1062) {
                    return true;
                }
            }
        }
        return false;
    }

    private int scalar(String sql, Object... params) {
        Connection conn = DBUtil.getConnection();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("统计消息失败", e);
        } finally {
            DBUtil.close(conn);
        }
    }
}
