package io.github.thekshy.acs.model;

import java.time.Instant;
import java.util.List;

/**
 * 统一错误信封：所有异常经 {@code GlobalExceptionHandler} 映射为此结构，
 * 前端只写一个错误处理函数即可。
 *
 * @param timestamp 错误发生时间
 * @param status    HTTP 状态码
 * @param error     错误类型短码
 * @param message   详细消息
 * @param path      出错的请求路径
 * @param details   附加明细（可空）
 */
public record ApiError(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<String> details
) {

    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(Instant.now(), status, error, message, path, List.of());
    }
}
