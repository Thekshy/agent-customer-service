package io.github.thekshy.acs.agent;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import io.github.thekshy.acs.security.Identity;
import io.github.thekshy.acs.security.IdentityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.UUID;

/**
 * Agent 调用服务层：同步 + SSE 流式双路径。
 *
 * <p>身份传递链路的第一段在这里发生：<b>HTTP 请求线程上</b>把
 * {@code IdentityContext} 里的身份写入 {@code RunnableConfig.metadata}。
 * 之后无论框架把工具执行调度到哪个线程，拦截链都能从 config 取回身份——
 * 不依赖 ThreadLocal 跨线程传播。
 *
 * <p>缺省 threadId 生成 UUID（等价新会话）；同一 threadId 多次调用共享短期记忆
 * （{@code MemorySaver} 按 threadId 隔离）。
 */
@Service
public class AgentService {

    private static final Logger log = LoggerFactory.getLogger(AgentService.class);

    private final AgentRegistry registry;

    public AgentService(AgentRegistry registry) {
        this.registry = registry;
    }

    /** 同步调用：agent.call → 最终文本（GraphRunnerException 包装为运行时异常，由全局异常处理接住） */
    public String invoke(String agentName, String userMessage, String threadId) {
        ReactAgent agent = registry.get(agentName);
        RunnableConfig cfg = buildConfig(threadId);
        log.debug("[invoke] agent={} threadId={} message.len={}",
                agentName, cfg.threadId().orElse("-"), userMessage.length());
        try {
            AssistantMessage msg = agent.call(userMessage, cfg);
            return msg.getText();
        } catch (GraphRunnerException e) {
            throw new IllegalStateException("agent 执行失败: " + e.getMessage(), e);
        }
    }

    /** SSE 流式调用：agent.streamMessages → Flux&lt;Message&gt; */
    public Flux<Message> stream(String agentName, String userMessage, String threadId) {
        ReactAgent agent = registry.get(agentName);
        RunnableConfig cfg = buildConfig(threadId);
        log.debug("[stream] agent={} threadId={} message.len={}",
                agentName, cfg.threadId().orElse("-"), userMessage.length());
        try {
            return agent.streamMessages(userMessage, cfg);
        } catch (GraphRunnerException e) {
            throw new IllegalStateException("agent 流式执行失败: " + e.getMessage(), e);
        }
    }

    /** threadId + 当前请求身份 → RunnableConfig（身份随 config 走完全链路） */
    private RunnableConfig buildConfig(String threadId) {
        String tid = (threadId == null || threadId.isBlank())
                ? UUID.randomUUID().toString()
                : threadId;
        RunnableConfig.Builder builder = RunnableConfig.builder().threadId(tid);
        Identity identity = IdentityContext.current();
        builder.addMetadata(Identity.METADATA_KEY, identity);
        return builder.build();
    }
}
