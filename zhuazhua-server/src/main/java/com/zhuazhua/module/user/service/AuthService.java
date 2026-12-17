package com.zhuazhua.module.user.service;

import cn.hutool.captcha.CaptchaUtil;
import cn.hutool.captcha.LineCaptcha;
import cn.hutool.core.util.RandomUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.module.user.dto.LoginForm;
import com.zhuazhua.module.user.dto.LoginVO;
import com.zhuazhua.module.user.dto.PasswordLoginForm;
import com.zhuazhua.module.user.dto.RegisterForm;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.SessionKeys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class AuthService {
    @Resource
    private StringRedisTemplate redis;
    @Resource
    private UserMapper userMapper;
    /** 非空时为开发 Mock 验证码（固定值）。 */
    @Value("${zhuazhua.sms.mock-code:}")
    private String mockCode;
    @Value("${zhuazhua.sms.cooldown-seconds:60}")
    private long cooldownSeconds;
    @Value("${zhuazhua.sms.daily-limit:10}")
    private long dailyLimit;

    public void sendCode(String phone) {
        if (cooldownSeconds > 0) {
            String cdKey = "login:code:cd:" + phone;
            Boolean ok = redis.opsForValue().setIfAbsent(cdKey, "1", java.time.Duration.ofSeconds(cooldownSeconds));
            if (!Boolean.TRUE.equals(ok)) {
                throw new BizException("验证码发送过于频繁，请 " + cooldownSeconds + " 秒后再试");
            }
            String dayKey = "login:code:day:" + java.time.LocalDate.now() + ":" + phone;
            Long cnt = redis.opsForValue().increment(dayKey);
            if (cnt != null && cnt == 1) {
                redis.expire(dayKey, java.time.Duration.ofDays(1));
            }
            if (cnt != null && cnt > dailyLimit) {
                throw new BizException("今日验证码发送次数已达上限");
            }
        }
        String code = mockCode.isEmpty() ? RandomUtil.randomNumbers(6) : mockCode;
        redis.opsForValue().set(SessionKeys.CODE_PREFIX + phone, code, SessionKeys.CODE_TTL);
        log.info("[Mock SMS] phone={} code={}", phone, code);
    }

    public LoginVO login(LoginForm form) {
        String key = SessionKeys.CODE_PREFIX + form.getPhone();
        String cached = redis.opsForValue().get(key);
        if (cached == null || !cached.equals(form.getCode())) {
            throw new BizException("验证码错误或已过期");
        }
        redis.delete(key);
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>().eq(User::getPhone, form.getPhone()));
        if (user == null) {
            user = new User();
            user.setPhone(form.getPhone());
            user.setNickname("爪友" + form.getPhone().substring(7));
            user.setRole(LoginUser.ROLE_USER);
            user.setPoints(0);
            user.setStatus(1);
            userMapper.insert(user);
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(com.zhuazhua.common.ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        String token = createSession(user);
        return new LoginVO(token, user.getId(), user.getNickname(), user.getRole(), user.getShelterId());
    }

    /** 生成图形验证码，答案写入 Redis（5 分钟有效，一次性校验）。 */
    public Map<String, String> generateCaptcha() {
        LineCaptcha captcha = CaptchaUtil.createLineCaptcha(120, 42, 4, 24);
        String id = UUID.randomUUID().toString().replace("-", "");
        redis.opsForValue().set("login:captcha:" + id, captcha.getCode().toLowerCase(), java.time.Duration.ofMinutes(5));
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
            throw new BizException("该用户名已被注册");
        }
        User user = new User();
        user.setUsername(form.getUsername());
        user.setPasswordHash(BCrypt.hashpw(form.getPassword()));
        user.setNickname(form.getNickname() != null && !form.getNickname().isBlank() ? form.getNickname().trim() : form.getUsername());
        user.setRole(LoginUser.ROLE_USER);
        user.setPoints(0);
        user.setStatus(1);
        userMapper.insert(user);
        String token = createSession(user);
        return new LoginVO(token, user.getId(), user.getNickname(), user.getRole(), user.getShelterId());
    }

    /** 用户名（或演示手机号）+ 密码登录。 */
    public LoginVO loginByPassword(PasswordLoginForm form) {
        User user = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, form.getUsername())
                .or().eq(User::getPhone, form.getUsername()));
        if (user == null) {
            throw new BizException("用户名或密码错误");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(com.zhuazhua.common.ErrorCode.FORBIDDEN, "账号已被禁用");
        }
        String hash = user.getPasswordHash();
        if (hash == null || hash.isEmpty()) {
            // 演示历史账号首次密码登录：支持默认密码 123456 并自动补写 BCrypt 哈希
            if (!"123456".equals(form.getPassword())) {
                throw new BizException("用户名或密码错误");
            }
            User upd = new User();
            upd.setId(user.getId());
            upd.setPasswordHash(BCrypt.hashpw(form.getPassword()));
            userMapper.updateById(upd);
        } else if (!BCrypt.checkpw(form.getPassword(), hash)) {
            throw new BizException("用户名或密码错误");
        }
        String token = createSession(user);
        return new LoginVO(token, user.getId(), user.getNickname(), user.getRole(), user.getShelterId());
    }

    private String createSession(User user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        Map<String, String> hash = new HashMap<>();
        hash.put("userId", String.valueOf(user.getId()));
        hash.put("role", user.getRole());
        hash.put("shelterId", user.getShelterId() == null ? "" : String.valueOf(user.getShelterId()));
        hash.put("nickname", user.getNickname());
        String tk = SessionKeys.TOKEN_PREFIX + token;
        redis.opsForHash().putAll(tk, hash);
        redis.expire(tk, SessionKeys.TOKEN_TTL);
        return token;
    }

    public void logout(String token) {
        if (token != null) {
            redis.delete(SessionKeys.TOKEN_PREFIX + token);
        }
    }
}