package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录失败次数限制：连续 5 次失败，冻结 1 小时。
 *
 * 说明：
 *   1. key 由「端 + 账号」组成，管理端用户端互不干扰，例如 admin:admin、user:13800138000。
 *   2. 登录成功时调用 clear() 清零，避免历史失败次数拖累正常用户。
 *   3. 冻结时间到自动重置，不需要定时任务。
 *   4. 这里用内存 Map 便于教学演示；生产环境应换成 Redis，重启才不会丢失状态。
 */
@Component
public class LoginAttemptService {

    /** 允许的连续失败次数 */
    public static final int MAX_FAILED_ATTEMPTS = 5;
    /** 冻结时长：1 小时（毫秒） */
    public static final long LOCK_DURATION_MS = 60L * 60 * 1000;

    @Value("${takeout.max-login-attempts:5}")
    private int maxAttempts;

    @Value("${takeout.lock-duration-minutes:60}")
    private long lockMinutes;

    private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

    /**
     * 登录前检查：已冻结就直接拒绝，冻结到期则清空记录重新计数。
     */
    public void checkLocked(String key) {
        Attempt attempt = attempts.get(key);
        if (attempt == null || attempt.lockedUntil == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now < attempt.lockedUntil) {
            long minutes = (attempt.lockedUntil - now) / 60000 + 1;
            throw new BusinessException("账号已冻结，请在 " + minutes + " 分钟后重试（连续 " + maxAttempts + " 次登录失败）");
        }
        attempts.remove(key);
    }

    /**
     * 记录一次失败。达到 5 次时自动进入冻结状态。
     */
    public void recordFailure(String key) {
        attempts.compute(key, (k, old) -> {
            Attempt current = (old == null) ? new Attempt() : old;
            long now = System.currentTimeMillis();
            if (current.lockedUntil != null && now >= current.lockedUntil) {
                current.lockedUntil = null;
                current.failedCount = 0;
            }
            if (current.lockedUntil == null) {
                current.failedCount++;
                if (current.failedCount >= maxAttempts) {
                    current.lockedUntil = now + lockMinutes * 60 * 1000;
                }
            }
            return current;
        });
    }

    /** 登录成功后清零 */
    public void clear(String key) {
        attempts.remove(key);
    }

    public boolean isLocked(String key) {
        Attempt attempt = attempts.get(key);
        return attempt != null && attempt.lockedUntil != null && System.currentTimeMillis() < attempt.lockedUntil;
    }

    /** 供接口/截图查看当前状态：剩余机会或剩余冻结秒数 */
    public Map<String, Object> status(String key) {
        Map<String, Object> result = new HashMap<>();
        Attempt attempt = attempts.get(key);
        if (attempt == null) {
            result.put("locked", false);
            result.put("failedCount", 0);
            result.put("remaining", maxAttempts);
            return result;
        }
        if (attempt.lockedUntil != null && System.currentTimeMillis() < attempt.lockedUntil) {
            result.put("locked", true);
            result.put("failedCount", attempt.failedCount);
            result.put("remainingSeconds", (attempt.lockedUntil - System.currentTimeMillis()) / 1000);
        } else {
            result.put("locked", false);
            result.put("failedCount", attempt.failedCount);
            result.put("remaining", Math.max(0, maxAttempts - attempt.failedCount));
        }
        return result;
    }

    /** 管理端 key */
    public static String adminKey(String username) {
        return "admin:" + username.trim().toLowerCase();
    }

    /** 用户端 key */
    public static String userKey(String phone) {
        return "user:" + phone;
    }

    private static class Attempt {
        private int failedCount;
        private Long lockedUntil;
    }
}
