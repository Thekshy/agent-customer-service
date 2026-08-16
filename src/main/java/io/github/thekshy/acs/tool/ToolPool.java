package io.github.thekshy.acs.tool;

import org.springframework.ai.tool.ToolCallback;

import java.util.List;

/**
 * 共享工具池：所有 {@link PlatformTool} 实现构建出的 ToolCallback 集合。
 *
 * <p>用专用类型（而非直接注入 {@code List<ToolCallback>}）避免与框架可能注册的
 * 其他 ToolCallback Bean 在集合注入时混淆——池的边界是显式的。
 */
public record ToolPool(List<ToolCallback> callbacks) {

    /** 按工具名索引（重名在构建时由 Registry fail-fast 拦截） */
    public java.util.Map<String, ToolCallback> byName() {
        return callbacks.stream().collect(java.util.stream.Collectors.toMap(
                cb -> cb.getToolDefinition().name(),
                cb -> cb,
                (a, b) -> a));
    }
}
