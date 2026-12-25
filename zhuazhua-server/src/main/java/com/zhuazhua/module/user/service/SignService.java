package com.zhuazhua.module.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.module.user.dto.SignVO;
import com.zhuazhua.module.user.entity.SignIn;
import com.zhuazhua.module.user.entity.User;
import com.zhuazhua.module.user.mapper.SignInMapper;
import com.zhuazhua.module.user.mapper.UserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SignService {
    @Resource
    private SignInMapper signMapper;
    @Resource
    private UserMapper userMapper;

    private SignIn find(Long uid, LocalDate d) {
        return signMapper.selectOne(new LambdaQueryWrapper<SignIn>().eq(SignIn::getUserId, uid).eq(SignIn::getSignDate, d));
    }

    /** 每日签到：(user_id, sign_date) 唯一键保证并发下只能签一次；连续天数+积分奖励递增(最多 +5)。 */
    @Transactional(rollbackFor = Exception.class)
    public SignVO sign(Long uid) {
        LocalDate today = LocalDate.now();
        SignIn y = find(uid, today.minusDays(1));
        int cont = y == null ? 1 : y.getContinuousDays() + 1;
        int gain = 5 + Math.min(cont - 1, 5);
        SignIn s = new SignIn();
        s.setUserId(uid);
        s.setSignDate(today);
        s.setContinuousDays(cont);
        s.setPointsGain(gain);
        try {
            signMapper.insert(s);
        } catch (DuplicateKeyException e) {
            throw new BizException("今日已签到");
        }
        userMapper.update(null, new LambdaUpdateWrapper<User>().eq(User::getId, uid).setSql("points = points + " + gain));
        return info(uid, gain);
    }

    public SignVO info(Long uid) {
        return info(uid, 0);
    }

    private SignVO info(Long uid, int gain) {
        LocalDate today = LocalDate.now();
        SignIn t = find(uid, today);
        SignIn last = t != null ? t : find(uid, today.minusDays(1));
        List<Integer> days = signMapper.selectList(new LambdaQueryWrapper<SignIn>().eq(SignIn::getUserId, uid)
                        .ge(SignIn::getSignDate, today.withDayOfMonth(1)).le(SignIn::getSignDate, today))
                .stream().map(x -> x.getSignDate().getDayOfMonth()).collect(Collectors.toList());
        User u = userMapper.selectById(uid);
        int points = u == null || u.getPoints() == null ? 0 : u.getPoints();
        return new SignVO(t != null, last == null ? 0 : last.getContinuousDays(), t != null && gain == 0 ? t.getPointsGain() : gain, points, days);
    }
}
