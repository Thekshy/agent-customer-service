package io.github.thekshy.acs.model;

/**
 * Tool 摘要（用于 {@code GET /api/tools}）。
 *
 * @param name        Tool 名
 * @param description Tool 描述（@Tool 注解）
 */
public record ToolSummary(
        String name,
        String description
) {
}
