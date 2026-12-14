package com.hznu.library.exception;

/**
 * 业务异常：由业务规则判定失败时抛出，消息可直接展示给用户。
 * 继承 RuntimeException，避免业务层方法签名被 try-catch 污染。
 */
public class BizException extends RuntimeException {

    public BizException(String message) {
        super(message);
    }

    public BizException(String message, Throwable cause) {
        super(message, cause);
    }
}
