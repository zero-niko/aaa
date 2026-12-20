-- 为已有嵌入式数据库增加消息表；保留原有图书、读者和借阅记录。
CREATE TABLE IF NOT EXISTS t_message (
  message_id        BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id           INT NOT NULL,
  message_type      VARCHAR(20) NOT NULL,
  title             VARCHAR(120) NOT NULL,
  content           VARCHAR(600) NOT NULL,
  biz_key           VARCHAR(128),
  is_read           TINYINT NOT NULL DEFAULT 0,
  related_record_id BIGINT,
  create_time       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_message_user FOREIGN KEY (user_id) REFERENCES t_user (user_id),
  CONSTRAINT uk_message_biz_key UNIQUE (biz_key)
);

CREATE INDEX IF NOT EXISTS idx_message_user_read ON t_message (user_id, is_read, create_time);
