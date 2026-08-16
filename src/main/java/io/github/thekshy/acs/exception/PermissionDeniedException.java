package io.github.thekshy.acs.exception;

/**
 * 权限不足（HTTP 层直接拒绝：工具直调非 admin、审计接口非 admin）→ HTTP 403。
 *
 * <p>与工具拦截链内的"软拒绝"区分：HTTP 层的拒绝直接 403 给客户端；
 * Agent Loop 内工具执行的拒绝以工具结果文本喂回模型，让对话优雅降级。
 */
public class PermissionDeniedException extends RuntimeException {

    public PermissionDeniedException(String message) {
        super(message);
    }
}
