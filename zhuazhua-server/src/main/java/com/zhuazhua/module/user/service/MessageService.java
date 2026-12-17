package com.zhuazhua.module.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.PageResult;
import com.zhuazhua.module.user.entity.Message;
import com.zhuazhua.module.user.mapper.MessageMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import javax.annotation.Resource;

@Service
public class MessageService {
    @Resource
    private MessageMapper messageMapper;

    public void send(Long userId, String type, String title, String content, Long refId) {
        Message m = new Message();
        m.setUserId(userId);
        m.setType(type);
        m.setTitle(clip(title, 100));
        m.setContent(clip(content, 500));
        m.setRefId(refId);
        m.setIsRead(0);
        messageMapper.insert(m);
    }

    /** 防止通知标题/正文超出 message 表字段长度（title 100 / content 500）导致插入失败。 */
    private static String clip(String s, int max) {
        if (s == null || s.length() <= max) {
            return s;
        }
        return s.substring(0, max - 1) + "…";
    }

    public PageResult<Message> page(Long userId, String type, int page, int size) {
        return PageResult.of(messageMapper.selectPage(new Page<>(page, size), new LambdaQueryWrapper<Message>()
                .eq(Message::getUserId, userId).eq(StringUtils.hasText(type), Message::getType, type)
                .orderByDesc(Message::getCreateTime).orderByDesc(Message::getId)));
    }

    public long unreadCount(Long userId) {
        return messageMapper.selectCount(new LambdaQueryWrapper<Message>()
                .eq(Message::getUserId, userId).eq(Message::getIsRead, 0));
    }

    public void markRead(Long userId, Long id) {
        Message m = messageMapper.selectById(id);
        if (m == null || !userId.equals(m.getUserId())) {
            throw new BizException(ErrorCode.NOT_FOUND, "消息不存在");
        }
        messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getId, id).eq(Message::getUserId, userId).set(Message::getIsRead, 1));
    }

    public void readAll(Long userId) {
        messageMapper.update(null, new LambdaUpdateWrapper<Message>()
                .eq(Message::getUserId, userId).eq(Message::getIsRead, 0).set(Message::getIsRead, 1));
    }
}