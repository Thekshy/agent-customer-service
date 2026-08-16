package io.github.thekshy.acs.model;

import java.util.List;

/**
 * Agent 摘要（用于 {@code GET /api/agents}）。
 *
 * @param name        Agent 名
 * @param description Agent 描述
 * @param toolNames   该 Agent 启用的 tool 名字列表
 */
public record AgentSummary(
        String name,
        String description,
        List<String> toolNames
) {
}
