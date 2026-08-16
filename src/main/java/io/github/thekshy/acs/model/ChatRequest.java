package io.github.thekshy.acs.model;

/**
 * {@code POST /api/chat} 入参：意图路由入口。
 *
 * @param message  用户消息
 * @param threadId 会话 ID（同一会话的多轮消息路由到同一 agent 时由客户端回传），可空
 */
public record ChatRequest(
        String message,
        String threadId
) {
}
