package io.github.thekshy.acs.controller;

import io.github.thekshy.acs.agent.ChatService;
import io.github.thekshy.acs.model.ChatRequest;
import io.github.thekshy.acs.model.ChatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * 意图路由入口（推荐的用户入口）。
 *
 * <p>{@code POST /api/chat}：意图路由（规则版）→ 目标 agent → 同步返回。
 * {@code POST /api/chat/stream}：同链路的 SSE 流式版本。
 *
 * <p>身份与安全：身份从请求头解析（见 IdentityFilter），随 RunnableConfig 进入
 * agent 循环，工具执行时由安全拦截链做权限矩阵 + 参数注入 + 审计。
 */
@RestController
@RequestMapping("/api")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /** 意图路由 + 同步调用 */
    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request) {
        ChatResponse response = chatService.chat(request);
        log.info("[chat] routed={} latency={}ms", response.routedAgent(), response.latencyMs());
        return response;
    }

    /** 意图路由 + SSE 流式调用 */
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<Message> chatStream(@RequestBody ChatRequest request) {
        return chatService.chatStream(request);
    }
}
