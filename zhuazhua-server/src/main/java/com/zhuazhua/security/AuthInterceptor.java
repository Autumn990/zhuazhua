package com.zhuazhua.security;

import cn.hutool.json.JSONUtil;
import com.zhuazhua.common.ErrorCode;
import com.zhuazhua.common.Result;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;

/** 拦截器 2：登录校验 + 角色鉴权 + 救助站数据边界注入。 */
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws IOException {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }
        HandlerMethod hm = (HandlerMethod) handler;
        if (hasAnnotation(hm, Anonymous.class)) {
            return true;
        }
        LoginUser user = UserHolder.get();
        if (user == null) {
            return reject(resp, 401, ErrorCode.UNAUTHORIZED);
        }
        boolean adminPath = isAdminRequest(req, hm);
        RequireRole rr = findRequireRole(hm);
        String[] roles = rr != null ? rr.value()
                : adminPath ? new String[]{LoginUser.ROLE_SHELTER_ADMIN} : null;
        if (roles != null && Arrays.stream(roles).noneMatch(r -> r.equals(user.getRole()))) {
            return reject(resp, 403, ErrorCode.FORBIDDEN);
        }
        if (adminPath) {
            if (LoginUser.ROLE_PLATFORM_ADMIN.equals(user.getRole())) {
                // 平台超管：仅在 @RequireRole 显式放行的接口内跨站操作（不设置 shelterScope）
                UserHolder.setShelterScope(null);
            } else {
                if (!LoginUser.ROLE_SHELTER_ADMIN.equals(user.getRole()) || user.getShelterId() == null) {
                    return reject(resp, 403, ErrorCode.FORBIDDEN);
                }
                // 数据隔离：救助站管理端所有查询以会话 shelterId 为边界
                UserHolder.setShelterScope(user.getShelterId());
            }
        }
        return true;
    }

    private static boolean isAdminRequest(HttpServletRequest req, HandlerMethod hm) {
        Object best = req.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (best instanceof String && isAdminPath((String) best)) {
            return true;
        }
        if (ServletRequestPathUtils.hasParsedRequestPath(req)) {
            String within = ServletRequestPathUtils.getParsedRequestPath(req).pathWithinApplication().value();
            if (isAdminPath(within)) {
                return true;
            }
        }
        RequestMapping rm = AnnotatedElementUtils.findMergedAnnotation(hm.getBeanType(), RequestMapping.class);
        if (rm != null && Arrays.stream(rm.path()).anyMatch(AuthInterceptor::isAdminPath)) {
            return true;
        }
        String uri = req.getRequestURI();
        if (uri != null) {
            String normalized = uri.replaceAll(";[^/]*", "").replaceAll("/+", "/");
            if (isAdminPath(normalized)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAdminPath(String path) {
        return path != null && (path.equals("/admin") || path.startsWith("/admin/"));
    }

    private static <A extends java.lang.annotation.Annotation> boolean hasAnnotation(HandlerMethod hm, Class<A> c) {
        return AnnotatedElementUtils.hasAnnotation(hm.getMethod(), c)
                || AnnotatedElementUtils.hasAnnotation(hm.getBeanType(), c);
    }

    private static RequireRole findRequireRole(HandlerMethod hm) {
        RequireRole r = AnnotatedElementUtils.findMergedAnnotation(hm.getMethod(), RequireRole.class);
        return r != null ? r : AnnotatedElementUtils.findMergedAnnotation(hm.getBeanType(), RequireRole.class);
    }

    private boolean reject(HttpServletResponse resp, int status, ErrorCode ec) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write(JSONUtil.toJsonStr(Result.fail(ec)));
        return false;
    }
}
