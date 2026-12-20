-- 嵌入式 H2 建表脚本（MySQL 兼容模式）
-- 与 sql/schema-mysql.sql 结构一致，仅把 ENUM 改为 VARCHAR、去掉 ENGINE

CREATE TABLE IF NOT EXISTS t_category (
  category_id INT AUTO_INCREMENT PRIMARY KEY,
  name        VARCHAR(30) NOT NULL UNIQUE,
  sort_no     INT DEFAULT 0
);

CREATE TABLE IF NOT EXISTS t_user (
  user_id     INT AUTO_INCREMENT PRIMARY KEY,
  username    VARCHAR(30) NOT NULL UNIQUE,
  password    VARCHAR(64) NOT NULL,
  salt        VARCHAR(16) NOT NULL,
  real_name   VARCHAR(30),
  role        VARCHAR(10) NOT NULL,
  reader_no   VARCHAR(20),
  borrow_days INT DEFAULT 30,
  phone       VARCHAR(20),
  max_borrow  INT NOT NULL DEFAULT 5,
  status      TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS t_book (
  book_id         INT AUTO_INCREMENT PRIMARY KEY,
  isbn            VARCHAR(20) NOT NULL UNIQUE,
  title           VARCHAR(100) NOT NULL,
  author          VARCHAR(50),
  publisher       VARCHAR(80),
  category_id     INT,
  price           DECIMAL(8,2) DEFAULT 0.00,
  total_count     INT NOT NULL DEFAULT 1,
  available_count INT NOT NULL DEFAULT 1,
  publish_date    DATE,
  synopsis VARCHAR(2000),
  call_number VARCHAR(64),
  shelf VARCHAR(100),
  book_language VARCHAR(32),
  page_count INT,
  cover BLOB,
  create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT ck_book_stock CHECK (available_count >= 0 AND available_count <= total_count)
);

CREATE INDEX IF NOT EXISTS idx_book_title ON t_book (title);
CREATE INDEX IF NOT EXISTS idx_book_category ON t_book (category_id);

CREATE TABLE IF NOT EXISTS t_borrow_record (
  record_id   BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     INT NOT NULL,
  book_id     INT NOT NULL,
  borrow_date DATE NOT NULL,
  due_date    DATE NOT NULL,
  return_date DATE,
  status      TINYINT NOT NULL DEFAULT 0,
  renew_count INT NOT NULL DEFAULT 0,
  fine        DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_rec_user FOREIGN KEY (user_id) REFERENCES t_user (user_id),
  CONSTRAINT fk_rec_book FOREIGN KEY (book_id) REFERENCES t_book (book_id)
);

CREATE INDEX IF NOT EXISTS idx_rec_user_status ON t_borrow_record (user_id, status);
CREATE INDEX IF NOT EXISTS idx_rec_book_status ON t_borrow_record (book_id, status);
CREATE INDEX IF NOT EXISTS idx_rec_due ON t_borrow_record (status, due_date);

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
