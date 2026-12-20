-- ============================================================
-- 图书管理系统 · MySQL 8.0 建库建表脚本
-- 执行：mysql -u root -p < sql/schema-mysql.sql
-- ============================================================

CREATE DATABASE IF NOT EXISTS library_db
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE library_db;
SET NAMES utf8mb4;

DROP TABLE IF EXISTS t_message;
DROP TABLE IF EXISTS t_borrow_record;
DROP TABLE IF EXISTS t_book;
DROP TABLE IF EXISTS t_user;
DROP TABLE IF EXISTS t_category;

CREATE TABLE t_category (
  category_id INT PRIMARY KEY AUTO_INCREMENT,
  name        VARCHAR(30) NOT NULL UNIQUE,
  sort_no     INT DEFAULT 0
) ENGINE=InnoDB;

CREATE TABLE t_user (
  user_id     INT PRIMARY KEY AUTO_INCREMENT,
  username    VARCHAR(30)  NOT NULL,
  password    VARCHAR(64)  NOT NULL,
  salt        VARCHAR(16)  NOT NULL,
  real_name   VARCHAR(30),
  role        ENUM('ADMIN','READER') NOT NULL,
  reader_no   VARCHAR(20),
  borrow_days INT DEFAULT 30,
  phone       VARCHAR(20),
  max_borrow  INT NOT NULL DEFAULT 5,
  status      TINYINT NOT NULL DEFAULT 1,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_username (username),
  KEY idx_reader_no (reader_no)
) ENGINE=InnoDB;

CREATE TABLE t_book (
  book_id         INT PRIMARY KEY AUTO_INCREMENT,
  isbn            VARCHAR(20)  NOT NULL,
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
  cover MEDIUMBLOB,
  create_time     DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_isbn (isbn),
  KEY idx_title (title),
  KEY idx_category (category_id),
  CONSTRAINT fk_book_category FOREIGN KEY (category_id) REFERENCES t_category (category_id),
  CONSTRAINT ck_book_stock CHECK (available_count >= 0 AND available_count <= total_count)
) ENGINE=InnoDB;

CREATE TABLE t_borrow_record (
  record_id   BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id     INT NOT NULL,
  book_id     INT NOT NULL,
  borrow_date DATE NOT NULL,
  due_date    DATE NOT NULL,
  return_date DATE,
  status      TINYINT NOT NULL DEFAULT 0,
  renew_count INT NOT NULL DEFAULT 0,
  fine        DECIMAL(8,2) NOT NULL DEFAULT 0.00,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_status (user_id, status),
  KEY idx_book_status (book_id, status),
  KEY idx_due (status, due_date),
  CONSTRAINT fk_rec_user FOREIGN KEY (user_id) REFERENCES t_user (user_id) ON DELETE RESTRICT,
  CONSTRAINT fk_rec_book FOREIGN KEY (book_id) REFERENCES t_book (book_id) ON DELETE RESTRICT
) ENGINE=InnoDB;

CREATE TABLE t_message (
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
) ENGINE=InnoDB;
