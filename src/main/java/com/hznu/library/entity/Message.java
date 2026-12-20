package com.hznu.library.entity;

import java.time.LocalDateTime;

/**
 * 站内消息。消息面向单个用户，借阅、归还和逾期扫描都会写入这里。
 * bizKey 是业务幂等键，防止多个客户端同时扫描时重复提醒同一条借阅。
 */
public class Message {

    private long messageId;
    private int userId;
    private String type = MessageType.SYSTEM.getCode();
    private String title;
    private String content;
    private String bizKey;
    private boolean read;
    private Long relatedRecordId;
    private LocalDateTime createTime;

    public Message() {
    }

    public Message(int userId, MessageType type, String title, String content,
                   String bizKey, Long relatedRecordId) {
        this.userId = userId;
        this.type = type == null ? MessageType.SYSTEM.getCode() : type.getCode();
        this.title = title;
        this.content = content;
        this.bizKey = bizKey;
        this.relatedRecordId = relatedRecordId;
    }

    public MessageType getMessageType() {
        return MessageType.of(type);
    }

    public String getTypeLabel() {
        return getMessageType().getLabel();
    }

    public long getMessageId() {
        return messageId;
    }

    public void setMessageId(long messageId) {
        this.messageId = messageId;
    }

    public int getUserId() {
        return userId;
    }

    public void setUserId(int userId) {
        this.userId = userId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getBizKey() {
        return bizKey;
    }

    public void setBizKey(String bizKey) {
        this.bizKey = bizKey;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }

    public Long getRelatedRecordId() {
        return relatedRecordId;
    }

    public void setRelatedRecordId(Long relatedRecordId) {
        this.relatedRecordId = relatedRecordId;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}
