package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.dto.UserLoginDTO;
import com.shiguang.takeout.entity.User;
import com.shiguang.takeout.mapper.UserMapper;
import com.shiguang.takeout.vo.UserLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 用户端登录：手机号 + 随机短信验证码
 *
 * 注册和登录被合并成同一个方法：
 * 手机号 + 验证码已经能证明手机号归属，验证通过后不必再填一遍表单。
 *
 * 本版增强：
 *   1. 验证码由 SecureRandom 生成 6 位随机数字，不再是固定的 123456；
 *   2. 验证码 5 分钟有效，验证成功后立即作废；
 *   3. 同一手机号连续 5 次验证码错误，冻结 1 小时。
 *
 * 演示环境把验证码返回给前端，方便课堂跑通；生产环境必须改为短信下发并关闭回显。
 */
@Service
@RequiredArgsConstructor
public class UserAuthService {

    private final UserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final LoginAttemptService loginAttemptService;

    /** 验证码有效期（分钟） */
    @Value("${takeout.code-ttl-minutes:5}")
    private long codeTtlMinutes;

    private final SecureRandom random = new SecureRandom();

    /** key = 手机号，value = 验证码 + 过期时间。生产环境应换成 Redis */
    private final Map<String, CodeEntry> codeStore = new ConcurrentHashMap<>();

    /**
     * 发送验证码：校验手机号 → 判断冻结 → 生成随机 6 位数 → 存起来并设过期时间。
     */
    public String sendCode(String phone) {
        if (phone == null || !org.springframework.util.StringUtils.hasText(phone)) {
            throw BusinessException.empty("请输入手机号");
        }
        if (!phone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException("手机号格式不正确");
        }
        String key = LoginAttemptService.userKey(phone);
        loginAttemptService.checkLocked(key);

        String code = String.format("%06d", random.nextInt(1_000_000));
        codeStore.put(phone, new CodeEntry(code, System.currentTimeMillis() + codeTtlMinutes * 60 * 1000));
        // 真实项目这里调用短信服务商；演示环境把验证码打印到控制台，便于核对
        System.out.println("[演示短信] " + phone + " 的验证码是：" + code + "（" + codeTtlMinutes + " 分钟内有效）");
        return code;
    }

    /**
     * 登录 / 注册
     */
    public UserLoginVO login(UserLoginDTO dto) {
        String phone = dto.getPhone();
        String key = LoginAttemptService.userKey(phone);
        loginAttemptService.checkLocked(key);

        // ① 校验验证码：先判断存在与过期，再比对内容
        CodeEntry entry = codeStore.get(phone);
        if (entry == null || System.currentTimeMillis() > entry.expireAt) {
            codeStore.remove(phone);
            fail(key, "验证码已过期，请重新获取");
        }
        if (!entry.code.equals(dto.getCode())) {
            fail(key, "验证码不正确");
        }

        // 验证码一次性使用，成功后立刻作废
        codeStore.remove(phone);

        // ② 按手机号查人
        User user = userMapper.getByPhone(phone);
        boolean isNew = false;

        // ③ 查不到 —— 这就是新用户，就地完成注册
        if (user == null) {
            user = new User();
            user.setPhone(phone);
            user.setName("食光用户" + phone.substring(7));
            userMapper.insert(user);
            isNew = true;
        }

        // ④ 登录成功，清零失败次数并签发用户端令牌
        loginAttemptService.clear(key);
        String token = jwtUtil.createUserToken(user.getId());
        return new UserLoginVO(token, user.getId(), user.getPhone(), user.getName(), isNew);
    }

    /** 记一次失败；若刚好触发冻结，给出更明确的提示 */
    private void fail(String key, String message) {
        loginAttemptService.recordFailure(key);
        if (loginAttemptService.isLocked(key)) {
            throw new BusinessException("连续 5 次验证码错误，该手机号已冻结 1 小时");
        }
        Object remaining = loginAttemptService.status(key).get("remaining");
        throw new BusinessException(message + "（您还可尝试 " + remaining + " 次）");
    }

    public User getById(Long id) {
        return userMapper.getById(id);
    }

    private static class CodeEntry {
        private final String code;
        private final long expireAt;

        private CodeEntry(String code, long expireAt) {
            this.code = code;
            this.expireAt = expireAt;
        }
    }
}
