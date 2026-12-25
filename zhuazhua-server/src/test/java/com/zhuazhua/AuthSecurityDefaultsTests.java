package com.zhuazhua;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.UserMapper;
import com.zhuazhua.module.user.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AuthSecurityDefaultsTests {
    @Test
    void smsMockDisabledByDefaultFailsClosedBeforeIssuingCode() {
        AuthService service = new AuthService();
        ReflectionTestUtils.setField(service, "mockCode", "");

        BizException error = assertThrows(BizException.class, () -> service.sendCode("13800000000"));

        assertEquals(500, error.getCode());
    }

    @Test
    void legacyDefaultPasswordDisabledByDefaultForUnhashedAccount() {
        AuthService service = new AuthService();
        UserMapper mapper = mock(UserMapper.class);
        User user = new User();
        user.setUsername("legacy-account");
        user.setStatus(1);
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(user);
        ReflectionTestUtils.setField(service, "userMapper", mapper);
        ReflectionTestUtils.setField(service, "allowLegacyDefaultPassword", false);

        BizException error = assertThrows(BizException.class, () -> service.loginByPassword(
                form("legacy-account", "123456")));

        assertEquals("用户名或密码错误", error.getMessage());
        verify(mapper, never()).updateById(any(User.class));
    }

    private static com.zhuazhua.module.user.dto.PasswordLoginForm form(String username, String password) {
        com.zhuazhua.module.user.dto.PasswordLoginForm form = new com.zhuazhua.module.user.dto.PasswordLoginForm();
        form.setUsername(username);
        form.setPassword(password);
        return form;
    }
}
