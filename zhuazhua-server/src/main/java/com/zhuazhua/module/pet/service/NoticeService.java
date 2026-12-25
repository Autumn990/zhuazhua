package com.zhuazhua.module.pet.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.zhuazhua.cache.CacheClient;
import com.zhuazhua.common.BizException;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.module.pet.entity.AdoptionNotice;
import com.zhuazhua.module.pet.mapper.AdoptionNoticeMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Service
public class NoticeService {
    public static final String CACHE_PREFIX = "cache:notice:";

    @Resource
    private CacheClient cacheClient;
    @Resource
    private AdoptionNoticeMapper noticeMapper;
    @Resource
    private TransactionTemplate tx;

    /** 当前生效(已发布)的最新版领养须知。 */
    public AdoptionNotice getPublished(Long shelterId) {
        AdoptionNotice n = cacheClient.queryWithMutex(CACHE_PREFIX, shelterId, AdoptionNotice.class,
                this::loadPublished, 1, TimeUnit.HOURS);
        if (n == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "该救助站暂未发布领养须知");
        }
        return n;
    }

    private AdoptionNotice loadPublished(Long shelterId) {
        return noticeMapper.selectOne(new LambdaQueryWrapper<AdoptionNotice>()
                .eq(AdoptionNotice::getShelterId, shelterId)
                .eq(AdoptionNotice::getStatus, 1)
                .orderByDesc(AdoptionNotice::getVersionNo).last("limit 1"));
    }

    /** 发布新版：事务内下线旧版并插入新版，并发冲突返回 409，提交后主动删缓存。 */
    public AdoptionNotice publish(Long shelterId, String content) {
        if (content != null && content.length() > 10000) {
            throw new BizException(ErrorCode.BAD_REQUEST, "领养须知内容最多 10000 字");
        }
        AdoptionNotice created;
        try {
            created = tx.execute(status -> {
                AdoptionNotice last = noticeMapper.selectOne(new LambdaQueryWrapper<AdoptionNotice>()
                        .eq(AdoptionNotice::getShelterId, shelterId)
                        .orderByDesc(AdoptionNotice::getVersionNo).last("limit 1"));
                noticeMapper.update(null, new LambdaUpdateWrapper<AdoptionNotice>()
                        .eq(AdoptionNotice::getShelterId, shelterId).eq(AdoptionNotice::getStatus, 1)
                        .set(AdoptionNotice::getStatus, 2));
                AdoptionNotice n = new AdoptionNotice();
                n.setShelterId(shelterId);
                n.setVersionNo(last == null ? 1 : last.getVersionNo() + 1);
                n.setContent(content);
                n.setStatus(1);
                n.setPublishTime(LocalDateTime.now());
                noticeMapper.insert(n);
                return n;
            });
        } catch (DuplicateKeyException e) {
            throw new BizException(ErrorCode.CONFLICT, "版本发布冲突，请稍后重试");
        }
        cacheClient.delete(CACHE_PREFIX + shelterId);
        return created;
    }
}
