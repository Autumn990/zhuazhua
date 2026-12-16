package com.zhuazhua.common;

import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.zhuazhua.security.Anonymous;

import javax.servlet.RequestDispatcher;
import javax.servlet.http.HttpServletRequest;

/**
 * 统一 /error 输出为 Result 结构，避免容器默认错误体（timestamp/status/error/path）
 * 与业务接口响应格式不一致。
 */
@RestController
public class ApiErrorController implements ErrorController {

    @Anonymous
    @RequestMapping("/error")
    public ResponseEntity<Result<Void>> error(HttpServletRequest request) {
        Object attr = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = attr instanceof Integer ? (Integer) attr : 500;
        String msg;
        switch (status) {
            case 400:
                msg = "请求参数错误";
                break;
            case 401:
                msg = "未登录或登录已过期";
                break;
            case 403:
                msg = "无权访问";
                break;
            case 404:
                msg = "请求的资源不存在";
                break;
            case 405:
                msg = "不支持的请求方法";
                break;
            case 415:
                msg = "不支持的 Content-Type";
                break;
            default:
                msg = status >= 500 ? "服务器内部错误" : "请求错误";
        }
        return ResponseEntity.status(status)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Result.fail(status, msg));
    }
}
