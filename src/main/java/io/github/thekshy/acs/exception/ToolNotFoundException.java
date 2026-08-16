package io.github.thekshy.acs.exception;

/**
 * Tool 不存在（没有该名字的 {@code @Tool} Bean）→ HTTP 404。
 *
 * <p>注意：启动期 YAML 引用不存在的 tool 走 {@code AgentRegistry} 的
 * {@code IllegalStateException}（fail-fast），不是这个异常。
 */
public class ToolNotFoundException extends RuntimeException {

    private final String toolName;

    public ToolNotFoundException(String toolName) {
        super("Tool not found: '" + toolName + "'");
        this.toolName = toolName;
    }

    public String getToolName() {
        return toolName;
    }
}
