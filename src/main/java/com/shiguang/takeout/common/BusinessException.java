package com.shiguang.takeout.common;

/**
 * 业务异常
 *
 * 用法：service 层发现业务规则不满足时，直接 throw new BusinessException("验证码不正确")。
 * 不用写 try-catch —— 由 GlobalExceptionHandler 统一捕获并转成 Result。
 *
 * 状态码：
 *   new BusinessException(msg)          —— 失败 4001
 *   new BusinessException(400, msg)     —— 参数为空 400
 *
 * 好处：业务代码只关心「什么时候该拦」，不关心「怎么返回给前端」。
 */
public class BusinessException extends RuntimeException {

    /** 默认失败码 4001 */
    private final Integer code;

    public BusinessException(String message) {
        this(Result.CODE_ERROR, message);
    }

    public BusinessException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public Integer getCode() {
        return code;
    }

    /** 快捷构造：参数为空 */
    public static BusinessException empty(String message) {
        return new BusinessException(Result.CODE_EMPTY, message);
    }
}
