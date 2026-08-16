package io.github.thekshy.acs.model;

/**
 * {@code POST /api/chat} 返回：路由信息 + agent 输出。
 *
 * @param intent      识别出的意图标签（如 after-sales）
 * @param confidence  路由置信度 [0,1]，低于阈值的落兜底 agent
 * @param routedAgent 实际路由到的 agent 名
 * @param output      LLM 最终输出
 * @param threadId    会话 ID
 * @param latencyMs   总耗时（含路由）
 */
public record ChatResponse(
        String intent,
        double confidence,
        String routedAgent,
        String output,
        String threadId,
        long latencyMs
) {
}
