package io.github.thekshy.acs.model;

import java.util.Map;

/**
 * Agent 调用的统一入参。
 *
 * <p>"自由文本 + 可选结构化输入"：{@link #message} 是 LLM 直接看到的用户消息；
 * {@link #inputs} 由 controller 序列化为 JSON 块追加到 message 末尾。
 *
 * <p>不强制 per-agent 强类型 DTO——这是"加新 agent 零代码"约定的代价与取舍，
 * 入参 schema 由各 agent 系统提示词 + @Tool 注解声明。
 *
 * @param message  用户消息（必填）
 * @param threadId 会话 ID（短期记忆隔离），可空——缺省生成 UUID
 * @param inputs   结构化输入（可空），拼到 message 末尾的 JSON 块
 */
public record AgentInvokeRequest(
        String message,
        String threadId,
        Map<String, Object> inputs
) {
}
