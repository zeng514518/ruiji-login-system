package com.shiguang.takeout.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应结果
 *
 * 约定三个状态码，全项目通用：
 *   code = 200   成功（对）
 *   code = 4001  失败（错）—— 业务错误、登录失效都归这一类
 *   code = 400   空 —— 必填项没填、参数为空
 *
 * 为什么要统一？前端只需要判断 code，不用为每个接口写一套错误处理。
 */
@Data
public class Result<T> implements Serializable {

    /** 成功 */
    public static final int CODE_SUCCESS = 200;
    /** 失败（业务错误 / 登录失效） */
    public static final int CODE_ERROR = 4001;
    /** 参数为空 */
    public static final int CODE_EMPTY = 400;

    private Integer code;
    private String msg;
    private T data;

    public static <T> Result<T> success() {
        Result<T> r = new Result<>();
        r.code = CODE_SUCCESS;
        r.msg = "操作成功";
        return r;
    }

    public static <T> Result<T> success(T data) {
        Result<T> r = new Result<>();
        r.code = CODE_SUCCESS;
        r.msg = "操作成功";
        r.data = data;
        return r;
    }

    public static <T> Result<T> success(String msg, T data) {
        Result<T> r = new Result<>();
        r.code = CODE_SUCCESS;
        r.msg = msg;
        r.data = data;
        return r;
    }

    /** 失败：默认 4001 */
    public static <T> Result<T> error(String msg) {
        Result<T> r = new Result<>();
        r.code = CODE_ERROR;
        r.msg = msg;
        return r;
    }

    /** 失败：可指定状态码（400 / 4001） */
    public static <T> Result<T> error(Integer code, String msg) {
        Result<T> r = new Result<>();
        r.code = code;
        r.msg = msg;
        return r;
    }

    /** 参数为空：400 */
    public static <T> Result<T> empty(String msg) {
        Result<T> r = new Result<>();
        r.code = CODE_EMPTY;
        r.msg = msg;
        return r;
    }
}
