package com.zhuazhua.module.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.module.user.dto.UserAddressForm;
import com.zhuazhua.module.user.entity.UserAddress;
import com.zhuazhua.module.user.mapper.UserAddressMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.List;

@Service
public class UserAddressService {
    private static final int MAX_ADDRESSES_PER_USER = 20;

    @Resource
    private UserAddressMapper addressMapper;

    public List<UserAddress> list(Long userId) {
        return addressMapper.selectList(new LambdaQueryWrapper<UserAddress>()
                .eq(UserAddress::getUserId, userId)
                .orderByDesc(UserAddress::getIsDefault)
                .orderByDesc(UserAddress::getUpdateTime)
                .orderByDesc(UserAddress::getId));
    }

    @Transactional(rollbackFor = Exception.class)
    public UserAddress create(Long userId, UserAddressForm form) {
        Long count = addressMapper.selectCount(new LambdaQueryWrapper<UserAddress>()
                .eq(UserAddress::getUserId, userId));
        if (count != null && count >= MAX_ADDRESSES_PER_USER) {
            throw new BizException("最多保存 " + MAX_ADDRESSES_PER_USER + " 个收货地址");
        }
        boolean makeDefault = (count == null || count == 0L) || Integer.valueOf(1).equals(form.getIsDefault());
        if (makeDefault) {
            clearDefaults(userId);
        }
        UserAddress addr = new UserAddress();
        addr.setUserId(userId);
        addr.setReceiver(form.getReceiver().trim());
        addr.setReceiverPhone(form.getReceiverPhone().trim());
        addr.setAddress(form.getAddress().trim());
        addr.setTag(normalizeTag(form.getTag()));
        addr.setIsDefault(makeDefault ? 1 : 0);
        addressMapper.insert(addr);
        return addressMapper.selectById(addr.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public UserAddress update(Long userId, Long id, UserAddressForm form) {
        UserAddress existing = requireOwned(userId, id);
        boolean makeDefault = Integer.valueOf(1).equals(form.getIsDefault());
        if (makeDefault) {
            clearDefaults(userId);
        }
        UserAddress upd = new UserAddress();
        upd.setId(existing.getId());
        upd.setReceiver(form.getReceiver().trim());
        upd.setReceiverPhone(form.getReceiverPhone().trim());
        upd.setAddress(form.getAddress().trim());
        upd.setTag(normalizeTag(form.getTag()));
        if (form.getIsDefault() != null) {
            upd.setIsDefault(makeDefault ? 1 : 0);
        }
        addressMapper.updateById(upd);
        return addressMapper.selectById(existing.getId());
    }

    @Transactional(rollbackFor = Exception.class)
    public void setDefault(Long userId, Long id) {
        requireOwned(userId, id);
        clearDefaults(userId);
        addressMapper.update(null, new LambdaUpdateWrapper<UserAddress>()
                .eq(UserAddress::getId, id)
                .eq(UserAddress::getUserId, userId)
                .set(UserAddress::getIsDefault, 1));
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, Long id) {
        UserAddress existing = requireOwned(userId, id);
        addressMapper.deleteById(id);
        if (Integer.valueOf(1).equals(existing.getIsDefault())) {
            UserAddress next = addressMapper.selectOne(new LambdaQueryWrapper<UserAddress>()
                    .eq(UserAddress::getUserId, userId)
                    .orderByDesc(UserAddress::getUpdateTime)
                    .orderByDesc(UserAddress::getId)
                    .last("LIMIT 1"));
            if (next != null) {
                addressMapper.update(null, new LambdaUpdateWrapper<UserAddress>()
                        .eq(UserAddress::getId, next.getId())
                        .eq(UserAddress::getUserId, userId)
                        .set(UserAddress::getIsDefault, 1));
            }
        }
    }

    private UserAddress requireOwned(Long userId, Long id) {
        UserAddress addr = addressMapper.selectById(id);
        if (addr == null || !userId.equals(addr.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "收货地址不存在");
        }
        return addr;
    }

    private void clearDefaults(Long userId) {
        addressMapper.update(null, new LambdaUpdateWrapper<UserAddress>()
                .eq(UserAddress::getUserId, userId)
                .eq(UserAddress::getIsDefault, 1)
                .set(UserAddress::getIsDefault, 0));
    }

    private static String normalizeTag(String tag) {
        if (tag == null) {
            return null;
        }
        String t = tag.trim();
        return t.isEmpty() ? null : t;
    }
}
