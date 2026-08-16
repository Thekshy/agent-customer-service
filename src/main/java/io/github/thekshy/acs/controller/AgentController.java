package io.github.thekshy.acs.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.thekshy.acs.agent.AgentRegistry;
import io.github.thekshy.acs.agent.AgentService;
import io.github.thekshy.acs.exception.PermissionDeniedException;
import io.github.thekshy.acs.exception.ToolNotFoundException;
import io.github.thekshy.acs.model.AgentInvokeRequest;
import io.github.thekshy.acs.model.AgentInvokeResponse;
import io.github.thekshy.acs.model.AgentSummary;
import io.github.thekshy.acs.model.ToolInvokeRequest;
import io.github.thekshy.acs.model.ToolSummary;
import io.github.thekshy.acs.security.Identity;
import io.github.thekshy.acs.security.IdentityContext;
import io.github.thekshy.acs.security.ToolSecurityGuard;
import io.github.thekshy.acs.store.AuditLogStore;
import io.github.thekshy.acs.tool.ToolPool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * 平台统一 API：agent 调用 / 检视 / 工具直调（admin）/ 审计（admin）。
 */
@RestController
@RequestMapping("/api")
public class AgentController {

    private static final Logger log = LoggerFactory.getLogger(AgentController.class);

    private final AgentService service;
    private final AgentRegistry registry;
    private final ObjectMapper objectMapper;
    private final Map<String, ToolCallback> toolIndex;
    private final ToolSecurityGuard securityGuard;
    private final AuditLogStore auditLog;

    public AgentController(AgentService service,
                           AgentRegistry registry,
                           ObjectMapper objectMapper,
                           ToolPool toolPool,
                           ToolSecurityGuard securityGuard,
                           AuditLogStore auditLog) {
        this.service = service;
        this.registry = registry;
        this.objectMapper = objectMapper;
        this.securityGuard = securityGuard;
        this.auditLog = auditLog;
        this.toolIndex = toolPool.byName();
    }

    // ========================================================================
    // Agent 调用（直调指定 agent；推荐走 /api/chat 意图路由入口）
    // ========================================================================

    /** 同步调用指定 agent */
    @PostMapping("/agents/{name}/invoke")
    public AgentInvokeResponse invoke(@PathVariable String name,
                                      @RequestBody AgentInvokeRequest req) {
        long t0 = System.nanoTime();
        String message = buildMessage(req);
        String out = service.invoke(name, message, req.threadId());
        long latencyMs = (System.nanoTime() - t0) / 1_000_000;
        log.info("[invoke] agent={} threadId={} latency={}ms output.len={}",
                name, req.threadId(), latencyMs, out.length());
        return new AgentInvokeResponse(name, out, req.threadId(), latencyMs);
    }

    /** SSE 流式调用指定 agent */
    @PostMapping(value = "/agents/{name}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<Message> stream(@PathVariable String name,
                                @RequestBody AgentInvokeRequest req) {
        String message = buildMessage(req);
        log.info("[stream] agent={} threadId={} message.len={}",
                name, req.threadId(), message.length());
        return service.stream(name, message, req.threadId());
    }

    // ========================================================================
    // 平台检视
    // ========================================================================

    /** 列出所有 agent 摘要 */
    @GetMapping("/agents")
    public List<AgentSummary> listAgents() {
        return registry.summaries();
    }

    /** 单个 agent 摘要（不存在 → 404） */
    @GetMapping("/agents/{name}")
    public AgentSummary getAgent(@PathVariable String name) {
        return registry.summaries().stream()
                .filter(s -> s.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new io.github.thekshy.acs.exception.AgentNotFoundException(name));
    }

    /** 列出工具池（名字 + 描述） */
    @GetMapping("/tools")
    public List<ToolSummary> listTools() {
        return toolIndex.values().stream()
                .map(cb -> new ToolSummary(
                        cb.getToolDefinition().name(),
                        cb.getToolDefinition().description()))
                .toList();
    }

    // ========================================================================
    // 工具直调（调试，仅 admin）+ 审计（仅 admin）
    // ========================================================================

    /**
     * 绕过 LLM 直调工具（调试用，仅 admin）。
     *
     * <p>安全语义与 Agent Loop 内完全一致：走同一个 {@link ToolSecurityGuard}
     * （权限矩阵 + 身份注入 + 审计），只是入口从"模型决策"换成"HTTP 直调"——
     * 同一套规则，两个入口。
     */
    @PostMapping("/tools/{name}/invoke")
    public String invokeTool(@PathVariable String name,
                             @RequestBody ToolInvokeRequest req) {
        requireAdmin("工具直调端点仅限 admin");
        ToolCallback cb = toolIndex.get(name);
        if (cb == null) {
            throw new ToolNotFoundException(name);
        }
        try {
            String argsJson = objectMapper.writeValueAsString(
                    req.arguments() != null ? req.arguments() : Map.of());
            Identity identity = IdentityContext.current();
            ToolSecurityGuard.GuardDecision decision = securityGuard.check(name, argsJson, identity);
            if (!decision.allowed()) {
                throw new PermissionDeniedException(decision.denial());
            }
            String result = cb.call(decision.sanitizedArgs());
            log.info("[tool.invoke] name={} caller={} result.len={}", name, identity, result.length());
            return result;
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("参数序列化失败: " + e.getMessage(), e);
        }
    }

    /** 工具调用审计日志（仅 admin）——安全纵深的可观测层 */
    @GetMapping("/audit")
    public List<AuditLogStore.AuditEntry> audit(@RequestParam(defaultValue = "50") int limit) {
        requireAdmin("审计端点仅限 admin");
        return auditLog.recent(Math.min(Math.max(limit, 1), 200));
    }

    // ========================================================================
    // 内部
    // ========================================================================

    private void requireAdmin(String message) {
        if (!Identity.ROLE_ADMIN.equals(IdentityContext.current().role())) {
            throw new PermissionDeniedException(message);
        }
    }

    /** 把 inputs 拼到 message 末尾的 JSON 块，LLM 按提示词约定从块内抽取字段 */
    private String buildMessage(AgentInvokeRequest req) {
        if (req == null || req.message() == null) {
            return "";
        }
        if (req.inputs() == null || req.inputs().isEmpty()) {
            return req.message();
        }
        try {
            return req.message() + "\n\n[结构化输入]\n" + objectMapper.writeValueAsString(req.inputs());
        } catch (JsonProcessingException e) {
            log.warn("inputs 序列化失败，退回纯文本消息", e);
            return req.message();
        }
    }
}
