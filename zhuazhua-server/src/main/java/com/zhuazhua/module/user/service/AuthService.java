package com.zhuazhua.module.user.service;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.AuditLogService;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.module.user.dto.ChangePasswordForm;
import com.zhuazhua.module.user.dto.LoginForm;
import com.zhuazhua.module.user.dto.LoginVO;
import com.zhuazhua.module.user.dto.PasswordLoginForm;
import com.zhuazhua.module.user.dto.RegisterForm;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.SessionKeys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.Duration;
import java.util.*;

@Slf4j
@Service
public class AuthService {
    @Resource
    private StringRedisTemplate redis;
    @Resource
    private UserMapper userMapper;
    @Autowired(required = false)
    private AuditLogService auditLogService;
    /** 非空时为开发 Mock 验证码（固定值）。 */
    @Value("${zhuazhua.sms.mock-code:}")
    private String mockCode;
    @Value("${zhuazhua.auth.allow-legacy-default-password:false}")
    private boolean allowLegacyDefaultPassword;
    @Value("${zhuazhua.sms.cooldown-seconds:60}")
    private long cooldownSeconds;
    @Value("${zhuazhua.sms.daily-limit:10}")
    private long dailyLimit;
    @Value("${zhuazhua.auth.max-fail-attempts:5}")
    private int maxFailAttempts = 5;
    @Value("${zhuazhua.auth.lock-minutes:15}")
    private long lockMinutes = 15;

    public void sendCode(String phone) {
        if (mockCode.isEmpty()) {
            throw new BizException(ErrorCode.SERVER_ERROR, "短信服务暂不可用");
        }
        if (cooldownSeconds > 0) {
            String cdKey = "login:code:cd:" + phone;
            Boolean ok = redis.opsForValue().setIfAbsent(cdKey, "1", Duration.ofSeconds(cooldownSeconds));
            if (!Boolean.TRUE.equals(ok)) {
                throw new BizException("验证码发送过于频繁，请 " + cooldownSeconds + " 秒后再试");
            }
            String dayKey = "login:code:day:" + java.time.LocalDate.now() + ":" + phone;
            Long cnt = redis.opsForValue().increment(dayKey);
            if (cnt != null && cnt == 1) {
                redis.expire(dayKey, Duration.ofDays(1));
            }
            if (cnt != null && cnt > dailyLimit) {
                throw new BizException("今日验证码发送次数已达上限");
            }
        }
        redis.opsForValue().set(SessionKeys.CODE_PREFIX + phone, mockCode, SessionKeys.CODE_TTL);
        log.info("[Mock SMS] phone={} code={}", phone, mockCode);
    }

    public LoginVO login(LoginForm form) {
        assertNotLocked(form.getPhone());
        String key = SessionKeys.CODE_PREFIX + form.getPhone();
        String cached = redis.opsForValue().get(key);
        if (cached == null || !cached.equals(form.getCode())) {
            recordFail(form.getPhone());
            throw new BizException("验证码错误或已过期");
        }
        redis.delete(key);
        clearFail(form.getPhone());
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, form.getPhone()));
        if (user == null) {
            user = new User();
            user.setPhone(form.getPhone());
            user.setNickname("爪友" + form.getPhone().substring(7));
            user.setRole(LoginUser.ROLE_USER);
            user.setPoints(0);
            user.setStatus(1);
            try {
                userMapper.insert(user);
            } catch (DuplicateKeyException e) {
                user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, form.getPhone()));
                if (user == null) {
                    throw new BizException(ErrorCode.CONFLICT, "登录冲突，请重试");
                }
            }
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        String token = createSession(user);
        return new LoginVO(token, user.getId(), user.getNickname(), user.getRole(), user.getShelterId());
    }

    /** 生成图形验证码，答案写入 Redis（5 分钟有效，一次性校验）。 */
    public Map<String, String> generateCaptcha() {
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(120, 42, 4, 24);
        String id = UUID.randomUUID().toString().replace("-", "");
        redis.opsForValue().set("login:captcha:" + id, captcha.getCode().toLowerCase(), Duration.ofMinutes(5));
        Map<String, String> out = new HashMap<>();
        out.put("captchaId", id);
        out.put("imageBase64", captcha.getImageBase64Data());
        return out;
    }

    /** 用户名 + 密码注册（含二次密码确认 + 图形验证码校验 + BCrypt 加密）。 */
    public LoginVO register(RegisterForm form) {
        String capKey = "login:captcha:" + form.getCaptchaId();
        String expected = redis.opsForValue().get(capKey);
        redis.delete(capKey);
        if (expected == null || !expected.equalsIgnoreCase(form.getCaptchaCode().trim())) {
            throw new BizException("图片验证码错误或已过期");
        }
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            throw new BizException("两次输入的密码不一致");
        }
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<User>().eq(User::getUsername, form.getUsername()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.CONFLICT, "该用户名已被注册");
        }
        User user = new User();
        user.setUsername(form.getUsername());
        user.setPasswordHash(BCrypt.hashpw(form.getPassword()));
        user.setNickname(form.getNickname() != null && !form.getNickname().isBlank() ? form.getNickname().trim() : form.getUsername());
        user.setRole(LoginUser.ROLE_USER);
        user.setPoints(0);
        user.setStatus(1);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.CONFLICT, "该用户名已被注册");
        }
        String token = createSession(user);
        return new LoginVO(token, user.getId(), user.getNickname(), user.getRole(), user.getShelterId());
    }

    /** 用户名（或演示手机号）+ 密码登录，含失败次数锁定防暴力破解。 */
    public LoginVO loginByPassword(PasswordLoginForm form) {
        String principal = form.getUsername() == null ? "" : form.getUsername().trim();
        assertNotLocked(principal);
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, principal)
                .or().eq(User::getPhone, principal));
        if (user == null) {
            recordFail(principal);
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        String hash = user.getPasswordHash();
        if (hash == null || hash.isEmpty()) {
            if (!allowLegacyDefaultPassword) {
                recordFail(principal);
                throw new BizException("用户名或密码错误");
            }
            // 演示历史账号首次密码登录：支持默认密码 123456 并自动补写 BCrypt 哈希
            if (!"123456".equals(form.getPassword())) {
                recordFail(principal);
                throw new BizException("用户名或密码错误");
            }
            User upd = new User();
            upd.setId(user.getId());
            upd.setPasswordHash(BCrypt.hashpw(form.getPassword()));
            userMapper.updateById(upd);
        } else if (!BCrypt.checkpw(form.getPassword(), hash)) {
            recordFail(principal);
            throw new BizException("用户名或密码错误");
        }
        clearFail(principal);
        String token = createSession(user);
        return new LoginVO(token, user.getId(), user.getNickname(), user.getRole(), user.getShelterId());
    }

    private void assertNotLocked(String principal) {
        if (redis == null || maxFailAttempts <= 0 || principal.isEmpty()) {
            return;
        }
        String cntStr = redis.opsForValue().get(SessionKeys.LOGIN_FAIL_PREFIX + principal);
        if (cntStr != null) {
            try {
                if (Integer.parseInt(cntStr) >= maxFailAttempts) {
                    throw new BizException(ErrorCode.FORBIDDEN, "登录失败次数过多，请 " + lockMinutes + " 分钟后再试");
                }
            } catch (NumberFormatException ignore) {
            }
        }
    }

    private void recordFail(String principal) {
        if (redis == null || maxFailAttempts <= 0 || principal.isEmpty()) {
            return;
        }
        String key = SessionKeys.LOGIN_FAIL_PREFIX + principal;
        Long cnt = redis.opsForValue().increment(key);
        if (cnt != null && cnt == 1L) {
            redis.expire(key, Duration.ofMinutes(lockMinutes));
        }
    }

    private void clearFail(String principal) {
        if (redis == null || principal.isEmpty()) {
            return;
        }
        redis.delete(SessionKeys.LOGIN_FAIL_PREFIX + principal);
    }

    private String createSession(User user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        Map<String, String> hash = new HashMap<>();
        hash.put("userId", String.valueOf(user.getId()));
        hash.put("role", user.getRole());
        hash.put("shelterId", user.getShelterId() == null ? "" : String.valueOf(user.getShelterId()));
        hash.put("nickname", user.getNickname() == null ? "" : user.getNickname());
        String tk = SessionKeys.TOKEN_PREFIX + token;
        redis.opsForHash().putAll(tk, hash);
        redis.expire(tk, SessionKeys.TOKEN_TTL);
        String idxKey = SessionKeys.USER_TOKENS_PREFIX + user.getId();
        redis.opsForSet().add(idxKey, token);
        redis.expire(idxKey, SessionKeys.TOKEN_TTL.plusMinutes(5));
        return token;
    }

    /** 已登录用户自主修改密码（不依赖短信），成功后吊销全部活跃会话并写审计日志。 */
    public void changePassword(Long userId, ChangePasswordForm form) {
        if (userId == null || form == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "参数无效");
        }
        if (!form.getNewPassword().equals(form.getConfirmPassword())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "两次输入的新密码不一致");
        }
        if (form.getOldPassword().equals(form.getNewPassword())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "新密码不能与原密码相同");
        }
        User user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "用户不存在");
        }
        String hash = user.getPasswordHash();
        if (hash == null || hash.isEmpty()) {
            if (!allowLegacyDefaultPassword) {
                throw new BizException(ErrorCode.BAD_REQUEST, "当前账号尚未设置密码");
            }
            if (!"123456".equals(form.getOldPassword())) {
                throw new BizException(ErrorCode.BAD_REQUEST, "原密码错误");
            }
        } else if (!BCrypt.checkpw(form.getOldPassword(), hash)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "原密码错误");
        }
        User upd = new User();
        upd.setId(userId);
        upd.setPasswordHash(BCrypt.hashpw(form.getNewPassword()));
        userMapper.updateById(upd);
        revokeUserSessions(userId);
        if (auditLogService != null) {
            auditLogService.record("CHANGE_PASSWORD", "user:" + userId, "self password change");
        }
    }

    /** 吊销指定用户的所有活跃会话（封禁/改密/风控踢下线）。 */
    public void revokeUserSessions(Long userId) {
        if (redis == null || userId == null) {
            return;
        }
        String idxKey = SessionKeys.USER_TOKENS_PREFIX + userId;
        Set<String> tokens = redis.opsForSet().members(idxKey);
        if (tokens != null && !tokens.isEmpty()) {
            List<String> keys = new ArrayList<>(tokens.size() + 1);
            for (String t : tokens) {
                keys.add(SessionKeys.TOKEN_PREFIX + t);
            }
            keys.add(idxKey);
            redis.delete(keys);
        } else {
            redis.delete(idxKey);
        }
    }

    public void logout(String token) {
        if (token == null || token.isEmpty()) {
            return;
        }
        String tk = SessionKeys.TOKEN_PREFIX + token;
        Object uid = redis.opsForHash().get(tk, "userId");
        redis.delete(tk);
        if (uid != null) {
            redis.opsForSet().remove(SessionKeys.USER_TOKENS_PREFIX + uid, token);
        }
    }
}
