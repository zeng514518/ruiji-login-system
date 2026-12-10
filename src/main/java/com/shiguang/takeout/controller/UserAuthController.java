package com.shiguang.takeout.controller;

import com.shiguang.takeout.common.BaseContext;
import com.shiguang.takeout.common.Result;
import com.shiguang.takeout.dto.UserLoginDTO;
import com.shiguang.takeout.entity.User;
import com.shiguang.takeout.service.UserAuthService;
import com.shiguang.takeout.vo.UserLoginVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户端认证接口（手机号 + 验证码，首次登录自动注册）
 */
@RestController
@RequestMapping("/user")
@RequiredArgsConstructor
public class UserAuthController {

    private final UserAuthService userAuthService;

    /** 演示模式：接口回显验证码；生产环境必须设为 false，改为短信下发 */
    @Value("${takeout.demo-expose-code:true}")
    private boolean exposeCode;

    /**
     * 发送验证码
     *
     * 验证码由服务端随机生成，5 分钟内有效。
     * 演示环境把它回显给前端，方便课堂上跑通登录流程。
     */
    @PostMapping("/sendCode")
    public Result<Map<String, String>> sendCode(@RequestParam String phone) {
        String code = userAuthService.sendCode(phone);
        String msg = "验证码已发送，5 分钟内有效";
        if (exposeCode) {
            msg = "验证码已发送（演示验证码：" + code + "），5 分钟内有效";
        }
        Map<String, String> data = exposeCode ? Map.of("code", code) : Map.of();
        return Result.success(msg, data);
    }

    /**
     * 登录 / 注册
     *
     * 一个接口两件事：
     *   老用户 → 登录成功
     *   新用户 → 自动注册后登录成功（isNewUser = true）
     */
    @PostMapping("/login")
    public Result<UserLoginVO> login(@RequestBody @Valid UserLoginDTO dto) {
        UserLoginVO vo = userAuthService.login(dto);
        return Result.success(vo.getIsNewUser() ? "欢迎新用户，已自动注册" : "登录成功", vo);
    }

    /**
     * 查当前登录用户
     *
     * 这个接口不在 excludePathPatterns 里，所以必须带令牌才能访问。
     * 它是验证「拦截器 + ThreadLocal」是否生效最简单的方式。
     */
    @GetMapping("/info")
    public Result<User> info() {
        return Result.success(userAuthService.getById(BaseContext.getCurrentId()));
    }
}
