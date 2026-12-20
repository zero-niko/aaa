-- ============================================================
-- 已有 MySQL 8.0 数据库增量升级：增加站内消息表
-- 执行：mysql -u root -p library_db < sql/upgrade-message-mysql.sql
-- 只新增表，不修改已有图书、读者和借阅记录。
-- ============================================================
USE library_db;
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS t_message (
  message_id        BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id           INT NOT NULL,
  message_type      VARCHAR(20) NOT NULL,
  title             VARCHAR(120) NOT NULL,
  content           VARCHAR(600) NOT NULL,
  biz_key           VARCHAR(128),
  is_read           TINYINT NOT NULL DEFAULT 0,
  related_record_id BIGINT,
  create_time       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_message_biz_key (biz_key),
  KEY idx_message_user_read (user_id, is_read, create_time),
  CONSTRAINT fk_message_user FOREIGN KEY (user_id) REFERENCES t_user (user_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
