package io.github.thekshy.acs.agent;

import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import com.alibaba.cloud.ai.graph.agent.interceptor.Interceptor;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import io.github.thekshy.acs.config.AgentDefinition;
import io.github.thekshy.acs.config.AgentDefinitionsProperties;
import io.github.thekshy.acs.config.PromptCatalogProperties;
import io.github.thekshy.acs.exception.AgentNotFoundException;
import io.github.thekshy.acs.model.AgentSummary;
import io.github.thekshy.acs.security.SecurityToolInterceptor;
import io.github.thekshy.acs.tool.ToolPool;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 启动期核心装配点：YAML → ReactAgent。
 *
 * <p>职责：
 * <ol>
 *   <li>启动时一次性构建 {@code Map<String, ReactAgent>}（构建一次、全程复用）</li>
 *   <li>校验 YAML 引用：缺 systemPromptRef / 缺 tool / 重名 tool 立即启动失败（fail-fast，
 *       部署期问题在部署期暴露，好修）</li>
 *   <li>每个 agent 独立 {@link MemorySaver}（会话隔离）+ ModelCallLimitHook（防死循环）</li>
 *   <li>每个 agent 挂 {@link SecurityToolInterceptor}（工具执行拦截链的安全环节）</li>
 * </ol>
 *
 * <p>"配置驱动的 agent 平台"的实现关键：加新 agent 不改 Java，
 * {@code application.yml} 加一段即可。
 */
@Component
public class AgentRegistry {

    private static final Logger log = LoggerFactory.getLogger(AgentRegistry.class);

    private final Map<String, ReactAgent> agents;
    private final List<AgentDefinition> definitions;
    private final PromptCatalogProperties prompts;

    public AgentRegistry(ChatModel chatModel,
                         ToolPool toolPool,
                         AgentDefinitionsProperties defs,
                         PromptCatalogProperties prompts,
                         SecurityToolInterceptor securityInterceptor) {
        this.definitions = defs.getAgents();
        this.prompts = prompts;
        Map<String, ToolCallback> toolIndex = toolPool.callbacks().stream()
                .collect(Collectors.toMap(
                        cb -> cb.getToolDefinition().name(),
                        cb -> cb,
                        (a, b) -> {
                            throw new IllegalStateException(
                                    "Duplicate tool name: " + a.getToolDefinition().name());
                        }
                ));
        this.agents = build(chatModel, toolIndex, securityInterceptor);
        log.info("客服平台启动完成：装配 {} 个 agent（{}），工具池 {} 个",
                agents.size(), agents.keySet(), toolIndex.keySet());
    }

    private Map<String, ReactAgent> build(ChatModel chatModel,
                                          Map<String, ToolCallback> toolIndex,
                                          SecurityToolInterceptor securityInterceptor) {
        Map<String, ReactAgent> map = new HashMap<>();
        for (AgentDefinition def : definitions) {
            // ① 提示词解析：fail-fast
            String prompt = prompts.getPrompts().get(def.getSystemPromptRef());
            if (prompt == null) {
                throw new IllegalStateException(
                        "Agent '" + def.getName() + "' 引用了未定义的 systemPromptRef='"
                                + def.getSystemPromptRef() + "', 可用的 ref: "
                                + prompts.getPrompts().keySet());
            }

            // ② 工具解析：fail-fast（未声明 tools 视为空集）
            List<String> toolNames = def.getTools() == null ? List.of() : def.getTools();
            List<ToolCallback> resolved = toolNames.stream()
                    .map(n -> Optional.ofNullable(toolIndex.get(n))
                            .orElseThrow(() -> new IllegalStateException(
                                    "Agent '" + def.getName() + "' 引用了未注册的工具 '" + n
                                            + "', 可用工具: " + toolIndex.keySet())))
                    .toList();

            // ③ 装配：模型 + 提示词 + 工具子集 + 短期记忆 + 防死循环 + 安全拦截链
            int maxCalls = def.getMaxModelCalls() != null ? def.getMaxModelCalls() : 10;
            ReactAgent agent = ReactAgent.builder()
                    .name(def.getName())
                    .description(def.getDescription())
                    .model(chatModel)
                    .systemPrompt(prompt)
                    .tools(resolved)
                    .saver(new MemorySaver())
                    .hooks(List.of(
                            ModelCallLimitHook.builder()
                                    .runLimit(maxCalls)
                                    .build()))
                    .interceptors(List.<Interceptor>of(securityInterceptor))
                    .build();
            map.put(def.getName(), agent);
            log.info("  - agent '{}' 装配完成：{} 个 tools, maxCalls={}, 安全拦截链已挂载",
                    def.getName(), resolved.size(), maxCalls);
        }
        return Map.copyOf(map);
    }

    /** 按名取 agent（不存在 → AgentNotFoundException → 404） */
    public ReactAgent get(String name) {
        ReactAgent a = agents.get(name);
        if (a == null) {
            throw new AgentNotFoundException(name);
        }
        return a;
    }

    /** 所有 agent 摘要（用于 {@code GET /api/agents}） */
    public List<AgentSummary> summaries() {
        return definitions.stream()
                .map(d -> new AgentSummary(d.getName(), d.getDescription(), d.getTools()))
                .toList();
    }
}
