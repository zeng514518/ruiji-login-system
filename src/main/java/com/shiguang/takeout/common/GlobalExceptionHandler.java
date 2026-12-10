package com.shiguang.takeout.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理
 *
 * 四种异常在这里被「翻译」成统一的 Result：
 *   1. BusinessException        —— 业务规则不满足（密码错、验证码错、账号禁用）
 *   2. 参数校验异常              —— @Valid 不通过：字段为空 → 400，格式错 → 4001
 *   3. DuplicateKeyException    —— 数据库唯一索引冲突（并发注册同一手机号）
 *   4. Exception                —— 兜底系统异常
 *
 * 状态码约定：对 200 / 错 4001 / 空 400。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常：按异常自带的 code 返回（默认 4001，空值 400） */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusiness(BusinessException e) {
        log.warn("业务异常: {}", e.getMessage());
        return Result.error(e.getCode(), e.getMessage());
    }

    /**
     * 参数校验失败。
     * 先取第一条校验消息，再看是哪类注解触发的：
     *   @NotBlank / @NotEmpty / @NotNull（必填没填）→ 400 空
     *   @Pattern / @Size 等（填了但格式不对）      → 4001 错
     */
    @ExceptionHandler({MethodArgumentNotValidException.class, BindException.class})
    public Result<Void> handleValid(Exception e) {
        String msg = "参数校验失败";
        FieldError fieldError = null;
        if (e instanceof MethodArgumentNotValidException ex) {
            fieldError = ex.getBindingResult().getFieldError();
        } else if (e instanceof BindException ex) {
            fieldError = ex.getFieldError();
        }
        if (fieldError != null) {
            msg = fieldError.getDefaultMessage();
        }
        int code = isEmptyViolation(fieldError) ? Result.CODE_EMPTY : Result.CODE_ERROR;
        return Result.error(code, msg);
    }

    /** 判断是不是「必填为空」类注解触发的校验失败 */
    private boolean isEmptyViolation(FieldError fieldError) {
        if (fieldError == null || fieldError.getCodes() == null) {
            return false;
        }
        for (String c : fieldError.getCodes()) {
            // codes 形如 NotBlank.adminLoginDTO.username / Pattern.userLoginDTO.phone
            if (c.contains("NotBlank") || c.contains("NotEmpty") || c.contains("NotNull")) {
                return true;
            }
        }
        return false;
    }

    /** 唯一索引冲突：并发注册同一手机号时，第二条 insert 会走到这里 */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicate(DuplicateKeyException e) {
        log.warn("唯一约束冲突: {}", e.getMessage());
        return Result.error("该手机号已注册，请直接登录");
    }

    /** 兜底：任何没预料到的异常 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("系统异常", e);
        return Result.error("服务器开小差了：" + e.getMessage());
    }
}
