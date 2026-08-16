package io.github.thekshy.acs.agent;

import io.github.thekshy.acs.model.ChatRequest;
import io.github.thekshy.acs.model.ChatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 对话编排：意图路由 → agent 调用，并提供<b>会话粘性</b>。
 *
 * <p>会话粘性（意图漂移的保守策略，简化版）：同一 threadId 的后续消息，
 * 若新意图置信度未达阈值，则沿用上一轮路由的 agent——避免"用户还在聊售后，
 * 一句模糊的追问被甩到售前"的错配；置信度明确达标才切换。
 * 生产版本是"loop 内漂移探测（关键词切换 + 工具连续失败信号）"，本项目取其入口段。
 */
@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private static final int MAX_SESSIONS = 1000;

    private final IntentRouter intentRouter;
    private final AgentService agentService;
    private final Map<String, String> lastRoutedAgent = new LinkedHashMap<>();

    public ChatService(IntentRouter intentRouter, AgentService agentService) {
        this.intentRouter = intentRouter;
        this.agentService = agentService;
    }

    /** 路由 + 同步调用（threadId 为空时生成新会话 ID 并回显，客户端续传即可多轮） */
    public ChatResponse chat(ChatRequest request) {
        long t0 = System.nanoTime();
        String threadId = resolveThreadId(request);
        String agent = resolveAgent(request, threadId);
        String output = agentService.invoke(agent, request.message(), threadId);
        long latencyMs = (System.nanoTime() - t0) / 1_000_000;
        return new ChatResponse(agent, routedConfidence(request), agent, output, threadId, latencyMs);
    }

    /** 路由 + SSE 流式调用 */
    public Flux<Message> chatStream(ChatRequest request) {
        String threadId = resolveThreadId(request);
        String agent = resolveAgent(request, threadId);
        return agentService.stream(agent, request.message(), threadId);
    }

    private String resolveThreadId(ChatRequest request) {
        return (request.threadId() == null || request.threadId().isBlank())
                ? UUID.randomUUID().toString()
                : request.threadId();
    }

    private String resolveAgent(ChatRequest request, String threadId) {
        IntentRouter.RouteResult result = intentRouter.route(request.message());
        String agent = result.agent();
        if (!result.aboveThreshold()) {
            String sticky = lastRoutedAgent.get(threadId);
            if (sticky != null) {
                log.info("[chat] 置信度 {} 未达阈值，threadId={} 沿用上轮 agent={}",
                        String.format("%.2f", result.confidence()), threadId, sticky);
                return sticky;
            }
        }
        remember(threadId, agent);
        log.info("[chat] 路由 threadId={} → agent={} (confidence={})",
                threadId, agent, String.format("%.2f", result.confidence()));
        return agent;
    }

    private double routedConfidence(ChatRequest request) {
        return intentRouter.route(request.message()).confidence();
    }

    private synchronized void remember(String threadId, String agent) {
        if (lastRoutedAgent.size() >= MAX_SESSIONS && !lastRoutedAgent.containsKey(threadId)) {
            var oldest = lastRoutedAgent.keySet().iterator().next();
            lastRoutedAgent.remove(oldest);
        }
        lastRoutedAgent.put(threadId, agent);
    }
}
