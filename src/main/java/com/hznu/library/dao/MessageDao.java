package com.hznu.library.dao;

import com.hznu.library.entity.Message;

import java.util.List;

/**
 * 站内消息数据访问。
 */
public interface MessageDao extends BaseDao<Message> {

    /** 某个用户的消息列表，onlyUnread 为 true 时只返回未读 */
    List<Message> listByUser(int userId, boolean onlyUnread);

    int countUnread(int userId);

    /** 只允许消息接收者本人把消息置为已读 */
    int markRead(long messageId, int userId);

    int markAllRead(int userId);

    Message findByBizKey(String bizKey);

    /** 幂等插入：bizKey 已存在时返回 0，不抛异常 */
    int insertIfAbsent(Message message);
}
