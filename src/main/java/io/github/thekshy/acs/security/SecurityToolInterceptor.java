package io.github.thekshy.acs.security;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallHandler;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallRequest;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolCallResponse;
import com.alibaba.cloud.ai.graph.agent.interceptor.ToolInterceptor;
import org.springframework.stereotype.Component;

/**
 * 工具执行拦截链的安全环节（框架原生 {@code ToolInterceptor} 扩展点）。
 *
 * <p>身份传递链路（两段式，不依赖工具执行线程）：
 * <ol>
 *   <li>HTTP 线程：{@code AgentService} 把 Identity 写入 {@code RunnableConfig.metadata}</li>
 *   <li>框架：{@code AgentToolNode} 构造拦截请求时把 {@code config.metadata()} 复制进
 *       {@code request.context()}，同时把 config 放进 {@code executionContext}</li>
 *   <li>本拦截器：从 request 取回 Identity → {@link ToolSecurityGuard} 裁决 →
 *       放行则用注入后的参数重建请求，拒绝则把话术作为工具结果返回</li>
 * </ol>
 *
 * <p>拦截链的顺序语义：安全校验必须发生在真实工具执行（handler.call）之前，
 * 这与生产系统"网关鉴权 → 权限矩阵 → 参数注入 → 审计"的纵深顺序一致。
 */
@Component
public class SecurityToolInterceptor extends ToolInterceptor {

    private final ToolSecurityGuard guard;

    public SecurityToolInterceptor(ToolSecurityGuard guard) {
        this.guard = guard;
    }

    @Override
    public String getName() {
        return "security";
    }

    @Override
    public ToolCallResponse interceptToolCall(ToolCallRequest request, ToolCallHandler handler) {
        Identity identity = resolveIdentity(request);
        ToolSecurityGuard.GuardDecision decision =
                guard.check(request.getToolName(), request.getArguments(), identity);

        if (!decision.allowed()) {
            // 软拒绝：作为工具结果喂回模型，Agent 能据此向用户解释并继续对话，而不是整个会话崩掉
            return ToolCallResponse.of(request.getToolCallId(), request.getToolName(), decision.denial());
        }

        ToolCallRequest sanitized = ToolCallRequest.builder()
                .toolName(request.getToolName())
                .toolCallId(request.getToolCallId())
                .arguments(decision.sanitizedArgs())
                .context(request.getContext())
                .executionContext(request.getExecutionContext().orElse(null))
                .build();
        return handler.call(sanitized);
    }

    private Identity resolveIdentity(ToolCallRequest request) {
        // 主通道：AgentToolNode 把 RunnableConfig.metadata 复制进了 request.context()
        Object candidate = request.getContext() == null ? null : request.getContext().get(Identity.METADATA_KEY);
        if (candidate instanceof Identity identity) {
            return identity;
        }
        // 备用通道：executionContext 里的完整 config
        var executionContext = request.getExecutionContext();
        if (executionContext != null && executionContext.isPresent()) {
            RunnableConfig config = executionContext.get().config();
            if (config != null) {
                var metadata = config.metadata();
                if (metadata.isPresent()
                        && metadata.get().get(Identity.METADATA_KEY) instanceof Identity identity) {
                    return identity;
                }
            }
        }
        return Identity.anonymous();
    }
}
