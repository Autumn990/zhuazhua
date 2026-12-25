package com.zhuazhua.common;

import com.zhuazhua.module.shelter.entity.AuditLog;
import com.zhuazhua.module.shelter.mapper.AuditLogMapper;
import com.zhuazhua.security.LoginUser;
import com.zhuazhua.security.UserHolder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** 结构化敏感操作审计日志服务（写入专用 AUDIT logger 并尽力持久化到 audit_log 表）。 */
@Service
public class AuditLogService {
    private static final Logger AUDIT = LoggerFactory.getLogger("AUDIT");
    private static final Logger LOG = LoggerFactory.getLogger(AuditLogService.class);

    @Autowired(required = false)
    private AuditLogMapper auditLogMapper;

    public void record(String action, String target, String detail) {
        LoginUser u = UserHolder.get();
        Long operatorId = u == null ? null : u.getUserId();
        String role = u == null ? "ANON" : u.getRole();
        Long shelterId = u == null ? null : u.getShelterId();
        String traceId = MDC.get(TraceIdFilter.MDC_KEY);
        LocalDateTime now = LocalDateTime.now();
        AUDIT.info("time={} traceId={} operatorId={} role={} shelterId={} action={} target={} detail={}",
                now, traceId, operatorId, role, shelterId, action, target, detail);
        if (auditLogMapper != null) {
            try {
                AuditLog entry = new AuditLog();
                entry.setTraceId(truncate(traceId, 64));
                entry.setOperatorId(operatorId);
                entry.setRole(truncate(role, 32));
                entry.setShelterId(shelterId);
                entry.setAction(truncate(action, 64));
                entry.setTarget(truncate(target, 128));
                entry.setDetail(truncate(detail, 500));
                entry.setCreateTime(now);
                auditLogMapper.insert(entry);
            } catch (Exception e) {
                LOG.warn("persist audit_log failed: action={} target={}", action, target, e);
            }
        }
    }

    private static String truncate(String s, int maxLen) {
        if (s == null || s.length() <= maxLen) {
            return s;
        }
        return s.substring(0, maxLen);
    }
}
