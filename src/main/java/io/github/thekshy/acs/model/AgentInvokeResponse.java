package io.github.thekshy.acs.model;

/**
 * Agent 同步调用的返回。
 *
 * @param agentName 调用的 agent 名（echo，方便客户端确认路由结果）
 * @param output    LLM 最终输出文本
 * @param threadId  本次调用的会话 ID（入参未填时由服务端生成后回显）
 * @param latencyMs 服务端处理耗时（毫秒）
 */
public record AgentInvokeResponse(
        String agentName,
        String output,
        String threadId,
        long latencyMs
) {
}
