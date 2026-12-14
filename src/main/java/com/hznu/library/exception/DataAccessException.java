package com.hznu.library.exception;

/**
 * 数据访问异常：在 DAO 层把受检的 SQLException 转译成运行时异常，
 * 保证 SQLException 不会冒到业务层与界面层。
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    public DataAccessException(String message) {
        super(message);
    }
}
